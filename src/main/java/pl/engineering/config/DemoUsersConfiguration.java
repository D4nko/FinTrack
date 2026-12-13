package pl.engineering.config;

import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import pl.engineering.repository.UserRepository;

import java.util.List;

@Configuration
@Profile("demo")
public class DemoUsersConfiguration {
    @Bean
    ApplicationRunner demoPasswords(UserRepository users, PasswordEncoder passwords) {
        return args -> {
            for (String email : List.of("sender@fintrack.test", "recipient@fintrack.test")) {
                var demo = users.findByEmail(email).orElseThrow();
                if (demo.getPasswordHash() == null) {
                    demo.setPasswordHash(passwords.encode("FinTrackDemo123!"));
                    users.save(demo);
                }
            }
        };
    }
}
