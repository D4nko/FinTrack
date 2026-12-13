package pl.engineering.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import pl.engineering.dto.RegisteredUserDto;
import pl.engineering.dto.requset.RegisterUserRequest;
import pl.engineering.service.UserService;

import static org.springframework.http.MediaType.APPLICATION_JSON_VALUE;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/auth")
public class RegistrationController {
    private final UserService userService;

    @PostMapping(value = "/register", consumes = APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public RegisteredUserDto register(@RequestBody RegisterUserRequest request) {
        return userService.register(request);
    }
}
