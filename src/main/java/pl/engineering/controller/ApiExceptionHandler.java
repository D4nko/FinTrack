package pl.engineering.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import pl.engineering.exeptions.AccountNotFoundExeption;
import pl.engineering.exeptions.InsufficientBalanceException;
import pl.engineering.exeptions.IdempotencyConflictException;
import pl.engineering.exeptions.EmailAlreadyRegisteredException;
import pl.engineering.exeptions.ExchangeRateChangedException;
import pl.engineering.exeptions.ExchangeRateUnavailableException;

@RestControllerAdvice
public class ApiExceptionHandler {
    @ExceptionHandler(HttpMessageNotReadableException.class)
    ProblemDetail invalidJson() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Invalid JSON request");
    }

    @ExceptionHandler(ExchangeRateUnavailableException.class)
    ProblemDetail noExchangeRate(ExchangeRateUnavailableException exception) {
        var problem = ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE, exception.getMessage());
        problem.setProperty("code", "EXCHANGE_RATE_UNAVAILABLE");
        return problem;
    }

    @ExceptionHandler(IllegalArgumentException.class)
    ProblemDetail invalidRequest(IllegalArgumentException exception) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, exception.getMessage());
    }

    @ExceptionHandler(AccountNotFoundExeption.class)
    ProblemDetail accountNotFound(AccountNotFoundExeption exception) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, exception.getMessage());
    }

    @ExceptionHandler(ExchangeRateChangedException.class)
    ProblemDetail exchangeRateChanged(ExchangeRateChangedException exception) {
        var problem = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, exception.getMessage());
        problem.setProperty("code", "EXCHANGE_RATE_CHANGED");
        return problem;
    }

    @ExceptionHandler({InsufficientBalanceException.class, IdempotencyConflictException.class,
            EmailAlreadyRegisteredException.class})
    ProblemDetail transferConflict(RuntimeException exception) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, exception.getMessage());
    }
}
