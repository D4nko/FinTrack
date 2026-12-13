package pl.engineering.service;

import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.engineering.dto.RegisteredUserDto;
import pl.engineering.dto.UserTransactionCountDto;
import pl.engineering.dto.requset.RegisterUserRequest;
import pl.engineering.exeptions.EmailAlreadyRegisteredException;
import pl.engineering.model.User;
import pl.engineering.repository.TransactionRepository;
import pl.engineering.repository.UserRepository;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
public class UserService {
    private static final Pattern EMAIL = Pattern.compile("[a-z0-9._%+-]+@[a-z0-9.-]+\\.[a-z]{2,}");
    private final UserRepository userRepository;
    private final TransactionRepository transactions;
    private final PasswordEncoder passwords;

    @Transactional
    public RegisteredUserDto register(RegisterUserRequest request) {
        String email = request.email() == null ? "" : request.email().strip().toLowerCase(Locale.ROOT);
        if (email.length() > 254 || !EMAIL.matcher(email).matches()) {
            throw new IllegalArgumentException("A valid email is required");
        }
        String password = request.password();
        if (password == null || password.length() < 12
                || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalArgumentException("Password must have at least 12 characters and at most 72 UTF-8 bytes");
        }

        User user = new User(requiredName(request.name()), requiredName(request.surname()), null);
        user.setEmail(email);
        user.setPasswordHash(passwords.encode(password));
        try {
            user = userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException e) {
            throw new EmailAlreadyRegisteredException();
        }
        return new RegisteredUserDto(user.getId(), user.getEmail(), user.getName(), user.getSurname());
    }

    @Transactional(readOnly = true)
    public UserTransactionCountDto getOwnSentTransferCount(String email) {
        User user = userRepository.findByEmail(email).orElseThrow();
        return new UserTransactionCountDto(user.getId(), transactions.countByUser_Email(email));
    }

    private static String requiredName(String value) {
        if (value == null || value.isBlank() || value.strip().length() > 100) {
            throw new IllegalArgumentException("Name and surname are required (up to 100 characters)");
        }
        return value.strip();
    }
}
