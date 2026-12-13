package pl.engineering.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pl.engineering.dto.UserTransactionCountDto;
import pl.engineering.service.UserService;

import java.security.Principal;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/users")
public class UserController {
    private final UserService userService;

    @GetMapping("/transactions")
    public UserTransactionCountDto getOwnSentTransferCount(Principal principal) {
        return userService.getOwnSentTransferCount(principal.getName());
    }
}
