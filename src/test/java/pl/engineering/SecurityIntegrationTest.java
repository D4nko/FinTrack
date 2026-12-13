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

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import pl.engineering.service.JwtTokenService;

import java.time.Instant;
import java.util.List;
import java.util.Map;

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
    @Autowired ObjectMapper json;
    @Autowired JwtEncoder encoder;

    @Test
    void requiresCredentialsAndHidesOtherUsersAccounts() throws Exception {
        mvc.perform(get("/api/v1/accounts")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("email", "sender@fintrack.test", "password", "wrong"))))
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

    @Test
    void rejectsExpiredTokenAndWrongAudience() throws Exception {
        Instant now = Instant.now();
        mvc.perform(get("/api/v1/accounts").header("Authorization", signed("fintrack-api", now.minusSeconds(120))))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/accounts").header("Authorization", signed("another-service", now.plusSeconds(600))))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/accounts").header("Authorization", "Bearer invalid.token.value"))
                .andExpect(status().isUnauthorized());
    }

    private String signed(String audience, Instant expiresAt) {
        JwtClaimsSet claims = JwtClaimsSet.builder().issuer(JwtTokenService.ISSUER)
                .subject("sender@fintrack.test").audience(List.of(audience))
                .issuedAt(Instant.now().minusSeconds(600)).expiresAt(expiresAt).build();
        return "Bearer " + encoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
    }

    private String auth(String email, String password) throws Exception {
        var result = mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("email", email, "password", password))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresIn").value(900)).andReturn();
        return "Bearer " + json.readTree(result.getResponse().getContentAsString()).get("accessToken").asText();
    }
}
