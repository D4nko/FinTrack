package pl.engineering.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.engineering.dto.AccountDto;
import pl.engineering.dto.LedgerEntryDto;
import pl.engineering.exeptions.AccountNotFoundExeption;
import pl.engineering.model.Account;
import pl.engineering.model.AccountCurrency;
import pl.engineering.repository.AccountRepository;
import pl.engineering.repository.LedgerEntryRepository;
import pl.engineering.repository.UserRepository;

import java.math.BigDecimal;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AccountService {
    private final AccountRepository accountRepository;
    private final UserRepository users;
    private final LedgerEntryRepository ledgerEntries;

    @Transactional
    public AccountDto createAccount(String email) {
        return createAccount(email, AccountCurrency.PLN);
    }

    @Transactional
    public AccountDto createAccount(String email, AccountCurrency currency) {
        var user = users.findByEmail(email).orElseThrow();
        return AccountDto.from(accountRepository.save(new Account(
                "FT-" + UUID.randomUUID(), new BigDecimal("0.00"), user, currency == null ? AccountCurrency.PLN : currency)));
    }

    @Transactional(readOnly = true)
    public Page<AccountDto> getAccounts(String email, Pageable pageable) {
        return accountRepository.findAllByUser_Email(email, pageable).map(AccountDto::from);
    }

    @Transactional(readOnly = true)
    public Page<LedgerEntryDto> getLedger(String accountNumber, String email, Pageable pageable) {
        int id = accountRepository.findOwnedAccountId(accountNumber, email)
                .orElseThrow(() -> new AccountNotFoundExeption("Account not found"));
        return ledgerEntries.findAllByAccount_Id(id, pageable).map(LedgerEntryDto::from);
    }

    @Transactional(readOnly = true)
    public AccountDto getAccount(String accountNumber, String email) {
        return accountRepository.findByAccountNumberAndUser_Email(accountNumber, email)
                .map(AccountDto::from)
                .orElseThrow(() -> new AccountNotFoundExeption("Account not found"));
    }
}
