package pl.engineering;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import pl.engineering.repository.UserRepository;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("demo")
@AutoConfigureMockMvc
class SecurityIntegrationTest {
    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        PostgresIntegrationDatabase.configure(registry, "fintrack_security");
    }

    @Autowired MockMvc mvc;
    @Autowired UserRepository users;

    @Test
    void requiresCredentialsAndHidesOtherUsersAccounts() throws Exception {
        mvc.perform(get("/api/v1/accounts")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/accounts").header("Authorization", auth("sender@fintrack.test", "wrong")))
                .andExpect(status().isUnauthorized());
        String sender = auth("sender@fintrack.test", "FinTrackDemo123!");
        mvc.perform(get("/api/v1/accounts").header("Authorization", sender))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].accountNumber").value("DEMO-001"));
        mvc.perform(get("/api/v1/accounts/DEMO-002").header("Authorization", sender))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/v1/transactions").header("Authorization", sender)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"senderAccountNumber":"DEMO-002","recipientAccountNumber":"DEMO-001","amount":50}
                                """))
                .andExpect(status().isNotFound());
    }

    @Test
    void registeredUserCanOpenOwnAccountWithoutAccessToOtherHistories() throws Exception {
        String email = "student@fintrack.test";
        String password = "Thesis-Password-123";
        String registration = """
                {"email":"student@fintrack.test","password":"Thesis-Password-123","name":"Demo","surname":"Student"}
                """;
        mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON).content(registration))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.password").doesNotExist()).andExpect(jsonPath("$.passwordHash").doesNotExist());
        assertThat(users.findByEmail(email).orElseThrow().getPasswordHash()).startsWith("$2a$").isNotEqualTo(password);
        mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON).content(registration))
                .andExpect(status().isConflict());

        String student = auth(email, password);
        mvc.perform(post("/api/v1/accounts").header("Authorization", student)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.balance").value(0));

        mvc.perform(post("/api/v1/transactions")
                        .header("Authorization", auth("sender@fintrack.test", "FinTrackDemo123!"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"senderAccountNumber":"DEMO-001","recipientAccountNumber":"DEMO-002","amount":25}
                                """))
                .andExpect(status().isCreated());
        mvc.perform(get("/api/v1/transactions/history").header("Authorization", student).param("userId", "1"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(0));
    }

    private static String auth(String email, String password) {
        return "Basic " + Base64.getEncoder().encodeToString((email + ":" + password)
                .getBytes(StandardCharsets.UTF_8));
    }
}
