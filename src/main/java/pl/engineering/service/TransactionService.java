package pl.engineering.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import pl.engineering.dto.TransactionDto;
import pl.engineering.dto.TransferQuote;
import pl.engineering.exeptions.AccountNotFoundExeption;
import pl.engineering.exeptions.InsufficientBalanceException;
import pl.engineering.exeptions.IdempotencyConflictException;
import pl.engineering.exeptions.ExchangeRateChangedException;
import pl.engineering.model.Account;
import pl.engineering.model.Transaction;
import pl.engineering.repository.AccountRepository;
import pl.engineering.repository.TransactionRepository;
import pl.engineering.repository.filter.TransactionSpecification;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
public class TransactionService {
    private static final Pattern IDEMPOTENCY_KEY = Pattern.compile("[A-Za-z0-9._:-]{1,100}");
    private final AccountRepository accountRepository;
    private final TransactionRepository transactionRepository;
    private final TransferPricing pricing;

    @Transactional(readOnly = true)
    public TransferQuote quote(String senderNumber, String recipientNumber, BigDecimal amount, String ownerEmail) {
        BigDecimal normalized = MoneyAmount.normalizeTransfer(amount);
        AccountIds ids = resolveAccounts(senderNumber, recipientNumber, ownerEmail);
        Account sender = accountRepository.findById(ids.sender()).orElseThrow(
                () -> new AccountNotFoundExeption("Sender account not found"));
        Account recipient = accountRepository.findById(ids.recipient()).orElseThrow(
                () -> new AccountNotFoundExeption("Account not found"));
        return pricing.quote(normalized, sender.getCurrency(), recipient.getCurrency());
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public TransferResult transferFunds(String senderNumber, String recipientNumber, BigDecimal amount,
            String key, String ownerEmail) {
        return executeTransfer(senderNumber, recipientNumber, amount, key, ownerEmail, null);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public TransferResult transferFunds(String senderNumber, String recipientNumber, BigDecimal amount,
            String key, String ownerEmail, String rateTableNumber) {
        return executeTransfer(senderNumber, recipientNumber, amount, key, ownerEmail, rateTableNumber);
    }

    private TransferResult executeTransfer(String senderNumber, String recipientNumber, BigDecimal amount,
            String key, String ownerEmail, String rateTableNumber) {
        String keyHash = hashKey(key);
        amount = MoneyAmount.normalizeTransfer(amount);

        // Read only IDs before locking, so no stale balances enter the persistence context.
        AccountIds ids = resolveAccounts(senderNumber, recipientNumber, ownerEmail);
        int senderId = ids.sender();
        int recipientId = ids.recipient();

        // The same lock order is used even for transfers in opposite directions.
        Account first = lock(Math.min(senderId, recipientId));
        Account second = lock(Math.max(senderId, recipientId));
        Account sender = first.getId() == senderId ? first : second;
        Account recipient = first.getId() == recipientId ? first : second;

        // Sender is already locked: a concurrent retry sees the committed transfer
        // before it rechecks the balance or makes any changes.
        if (keyHash != null) {
            var existing = transactionRepository.findBySender_IdAndIdempotencyKeyHash(senderId, keyHash);
            if (existing.isPresent()) {
                Transaction transaction = existing.get();
                if (transaction.getRecipient().getId() != recipientId || transaction.getAmount().compareTo(amount) != 0) {
                    throw new IdempotencyConflictException("Idempotency-Key already used for a different transfer");
                }
                return new TransferResult(toDto(transaction), true);
            }
        }

        // Pricing reads only an immutable database snapshot, not the NBP network.
        TransferQuote quote = pricing.quote(amount, sender.getCurrency(), recipient.getCurrency());
        if (quote.rateTableNumber() != null && !quote.rateTableNumber().equals(rateTableNumber)) {
            throw new ExchangeRateChangedException();
        }
        if (sender.getBalance().compareTo(amount) < 0) {
            throw new InsufficientBalanceException("Insufficient balance");
        }
        BigDecimal newRecipientBalance = recipient.getBalance().add(quote.targetAmount());
        if (newRecipientBalance.compareTo(MoneyAmount.MAX) > 0) {
            throw new IllegalArgumentException("Recipient balance would exceed the allowed limit");
        }

        sender.setBalance(sender.getBalance().subtract(amount));
        recipient.setBalance(newRecipientBalance);
        Transaction transaction = new Transaction(quote, sender, recipient, sender.getUser());
        transaction.setIdempotencyKeyHash(keyHash);
        return new TransferResult(toDto(transactionRepository.save(transaction)), false);
    }

    @Transactional(readOnly = true)
    public Page<TransactionDto> getTransactionHistory(BigDecimal amountFrom, BigDecimal amountTo,
            LocalDate dateFrom, LocalDate dateTo, String ownerEmail, Pageable pageable) {
        Specification<Transaction> spec = TransactionSpecification.amountBetween(amountFrom, amountTo)
                .and(TransactionSpecification.dateBetween(dateFrom, dateTo))
                .and(TransactionSpecification.forUserEmail(ownerEmail));
        return transactionRepository.findAll(spec, pageable).map(TransactionService::toDto);
    }

    public record TransferResult(TransactionDto transaction, boolean replayed) {}

    private static String hashKey(String key) {
        if (key == null) return null;
        if (!IDEMPOTENCY_KEY.matcher(key).matches()) {
            throw new IllegalArgumentException("Idempotency-Key must have 1–100 ASCII letters, digits or . _ : -");
        }
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(key.getBytes(StandardCharsets.US_ASCII)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available", e);
        }
    }

    private AccountIds resolveAccounts(String senderNumber, String recipientNumber, String ownerEmail) {
        if (senderNumber == null || senderNumber.isBlank() || recipientNumber == null || recipientNumber.isBlank()) {
            throw new IllegalArgumentException("Both account numbers are required");
        }
        int sender = accountRepository.findOwnedAccountId(senderNumber.strip(), ownerEmail)
                .orElseThrow(() -> new AccountNotFoundExeption("Sender account not found"));
        int recipient = accountRepository.findIdByAccountNumber(recipientNumber.strip())
                .orElseThrow(() -> new AccountNotFoundExeption("Account not found"));
        if (sender == recipient) throw new IllegalArgumentException("Sender and recipient accounts must be different");
        return new AccountIds(sender, recipient);
    }

    private record AccountIds(int sender, int recipient) {}

    private Account lock(int id) {
        return accountRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new AccountNotFoundExeption("Account not found"));
    }

    private static TransactionDto toDto(Transaction tx) {
        BigDecimal rate = tx.getSourcePlnRate() == null ? null
                : tx.getSourcePlnRate().divide(tx.getTargetPlnRate(), 12, RoundingMode.HALF_EVEN);
        return new TransactionDto(tx.getId(), tx.getAmount(), tx.getTransactionDate(),
                tx.getSender().getAccountNumber(), tx.getRecipient().getAccountNumber(),
                tx.getTargetAmount(), tx.getSourceCurrency(), tx.getTargetCurrency(),
                rate, tx.getRateTableNumber(), tx.getRateDate());
    }
}
