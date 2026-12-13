package pl.engineering.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import pl.engineering.dto.TransactionDto;
import pl.engineering.dto.TransferQuote;
import pl.engineering.dto.requset.CreateTransactionRequest;
import pl.engineering.dto.requset.TransactionsRequest;
import pl.engineering.service.TransactionService;

import java.security.Principal;

import static org.springframework.http.MediaType.APPLICATION_JSON_VALUE;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/transactions")
public class TransactionController {
    private final TransactionService transactionService;

    @PostMapping(consumes = APPLICATION_JSON_VALUE)
    public ResponseEntity<TransactionDto> createTransaction(@RequestBody CreateTransactionRequest request,
            @RequestHeader(value = "Idempotency-Key", required = false) String key, Principal principal) {
        var result = transactionService.transferFunds(request.getSenderAccountNumber(),
                request.getRecipientAccountNumber(), request.getAmount(), key, principal.getName(), request.getRateTableNumber());
        return ResponseEntity.status(result.replayed() ? HttpStatus.OK : HttpStatus.CREATED)
                .body(result.transaction());
    }

    @PostMapping(value = "/quote", consumes = APPLICATION_JSON_VALUE)
    public TransferQuote quote(@RequestBody CreateTransactionRequest request, Principal principal) {
        return transactionService.quote(request.getSenderAccountNumber(), request.getRecipientAccountNumber(),
                request.getAmount(), principal.getName());
    }

    @GetMapping("/history")
    public Page<TransactionDto> getTransactionHistory(@ModelAttribute TransactionsRequest request,
            @PageableDefault(size = 10, sort = {"id"}, direction = org.springframework.data.domain.Sort.Direction.DESC)
            Pageable pageable, Principal principal) {
        return transactionService.getTransactionHistory(request.getMinAmount(), request.getMaxAmount(),
                request.getFromDate(), request.getToDate(), principal.getName(), pageable);
    }
}
