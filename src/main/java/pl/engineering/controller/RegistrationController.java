package pl.engineering.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.server.ResponseStatusException;
import pl.engineering.dto.TokenDto;
import pl.engineering.dto.requset.LoginRequest;
import pl.engineering.service.JwtTokenService;

import java.nio.charset.StandardCharsets;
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
    private final AuthenticationManager authentication;
    private final JwtTokenService tokens;

    @PostMapping(value = "/login", consumes = APPLICATION_JSON_VALUE)
    public ResponseEntity<TokenDto> login(@RequestBody LoginRequest request) {
        if (request.email() == null || request.email().length() > 254 || request.password() == null
                || request.password().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid credentials");
        }
        try {
            var identity = authentication.authenticate(
                    UsernamePasswordAuthenticationToken.unauthenticated(request.email(), request.password()));
            return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(tokens.issue(identity.getName()));
        } catch (AuthenticationException ex) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid credentials");
        }
    }

    @PostMapping(value = "/register", consumes = APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public RegisteredUserDto register(@RequestBody RegisterUserRequest request) {
        return userService.register(request);
    }
}
