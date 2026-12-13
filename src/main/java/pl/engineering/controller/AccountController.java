package pl.engineering.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import pl.engineering.dto.AccountDto;
import pl.engineering.dto.LedgerEntryDto;
import pl.engineering.dto.requset.CreateAccountRequest;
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
    public AccountDto createAccount(Principal principal, @RequestBody(required = false) CreateAccountRequest request) {
        return accountService.createAccount(principal.getName(), request == null ? null : request.currency());
    }

    @GetMapping
    public Page<AccountDto> getAccounts(Principal principal, Pageable pageable) {
        return accountService.getAccounts(principal.getName(), pageable);
    }

    @GetMapping("/{accountNumber}/ledger")
    public Page<LedgerEntryDto> getLedger(@PathVariable String accountNumber, Principal principal,
            @PageableDefault(sort = "id", direction = Sort.Direction.DESC) Pageable pageable) {
        return accountService.getLedger(accountNumber, principal.getName(), pageable);
    }

    @GetMapping("/{accountNumber}")
    public AccountDto getAccount(@PathVariable String accountNumber, Principal principal) {
        return accountService.getAccount(accountNumber, principal.getName());
    }
}
