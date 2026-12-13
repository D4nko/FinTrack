package pl.engineering.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.engineering.dto.TransactionDto;
import pl.engineering.exeptions.AccountNotFoundExeption;
import pl.engineering.exeptions.InsufficientBalanceException;
import pl.engineering.model.Account;
import pl.engineering.model.Transaction;
import pl.engineering.repository.AccountRepository;
import pl.engineering.repository.TransactionRepository;
import pl.engineering.repository.filter.TransactionSpecification;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;

@Service
@RequiredArgsConstructor
public class TransactionService {
    private static final BigDecimal MAX_BALANCE = new BigDecimal("99999999999999999.99");
    private final AccountRepository accountRepository;
    private final TransactionRepository transactionRepository;

    @Transactional
    public TransactionDto transferFunds(String senderNumber, String recipientNumber, BigDecimal amount) {
        if (senderNumber == null || senderNumber.isBlank() || recipientNumber == null || recipientNumber.isBlank()) {
            throw new IllegalArgumentException("Both account numbers are required");
        }
        if (amount == null || amount.signum() <= 0 || amount.compareTo(MAX_BALANCE) > 0) {
            throw new IllegalArgumentException("Amount must be positive and fit DECIMAL(19,2)");
        }
        try {
            amount = amount.setScale(2, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException e) {
            throw new IllegalArgumentException("Amount must be an exact number of cents");
        }

        // Read only IDs before locking, so no stale balances enter the persistence context.
        int senderId = accountId(senderNumber.strip());
        int recipientId = accountId(recipientNumber.strip());
        if (senderId == recipientId) {
            throw new IllegalArgumentException("Sender and recipient accounts must be different");
        }

        // The same lock order is used even for transfers in opposite directions.
        Account first = lock(Math.min(senderId, recipientId));
        Account second = lock(Math.max(senderId, recipientId));
        Account sender = first.getId() == senderId ? first : second;
        Account recipient = first.getId() == recipientId ? first : second;

        if (sender.getBalance().compareTo(amount) < 0) {
            throw new InsufficientBalanceException("Insufficient balance");
        }
        BigDecimal newRecipientBalance = recipient.getBalance().add(amount);
        if (newRecipientBalance.compareTo(MAX_BALANCE) > 0) {
            throw new IllegalArgumentException("Recipient balance would exceed the allowed limit");
        }

        sender.setBalance(sender.getBalance().subtract(amount));
        recipient.setBalance(newRecipientBalance);
        return toDto(transactionRepository.save(new Transaction(amount, sender, recipient, sender.getUser())));
    }

    @Transactional(readOnly = true)
    public Page<TransactionDto> getTransactionHistory(BigDecimal amountFrom, BigDecimal amountTo,
            LocalDate dateFrom, LocalDate dateTo, Integer userId, Pageable pageable) {
        Specification<Transaction> spec = TransactionSpecification.amountBetween(amountFrom, amountTo)
                .and(TransactionSpecification.dateBetween(dateFrom, dateTo))
                .and(TransactionSpecification.forUserId(userId));
        return transactionRepository.findAll(spec, pageable).map(TransactionService::toDto);
    }

    private int accountId(String number) {
        return accountRepository.findIdByAccountNumber(number)
                .orElseThrow(() -> new AccountNotFoundExeption("Account not found"));
    }

    private Account lock(int id) {
        return accountRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new AccountNotFoundExeption("Account not found"));
    }

    private static TransactionDto toDto(Transaction tx) {
        return new TransactionDto(tx.getId(), tx.getAmount(), tx.getTransactionDate(),
                tx.getSender().getAccountNumber(), tx.getRecipient().getAccountNumber());
    }
}
