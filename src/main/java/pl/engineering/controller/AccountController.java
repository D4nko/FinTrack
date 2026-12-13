package pl.engineering.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import pl.engineering.dto.AccountDto;
import pl.engineering.service.AccountService;

import java.security.Principal;

import static org.springframework.http.MediaType.APPLICATION_JSON_VALUE;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/accounts")
public class AccountController {
    private final AccountService accountService;

    @PostMapping(consumes = APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public AccountDto createAccount(Principal principal) {
        return accountService.createAccount(principal.getName());
    }

    @GetMapping
    public Page<AccountDto> getAccounts(Principal principal, Pageable pageable) {
        return accountService.getAccounts(principal.getName(), pageable);
    }

    @GetMapping("/{accountNumber}")
    public AccountDto getAccount(@PathVariable String accountNumber, Principal principal) {
        return accountService.getAccount(accountNumber, principal.getName());
    }
}
