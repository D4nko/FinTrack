package pl.engineering.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.engineering.dto.AccountDto;
import pl.engineering.exeptions.AccountNotFoundExeption;
import pl.engineering.repository.AccountRepository;

@Service
@RequiredArgsConstructor
public class AccountService {
    private final AccountRepository accountRepository;

    @Transactional(readOnly = true)
    public AccountDto getAccount(String accountNumber) {
        return accountRepository.findByAccountNumber(accountNumber)
                .map(AccountDto::from)
                .orElseThrow(() -> new AccountNotFoundExeption("Account not found"));
    }
}
