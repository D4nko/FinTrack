package pl.engineering.service;

import lombok.RequiredArgsConstructor;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.stereotype.Service;
import pl.engineering.dto.TokenDto;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class JwtTokenService {
    public static final String ISSUER = "fintrack";
    public static final String AUDIENCE = "fintrack-api";
    private static final Duration LIFETIME = Duration.ofMinutes(15);
    private final JwtEncoder encoder;

    public TokenDto issue(String userEmail) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(ISSUER).audience(List.of(AUDIENCE)).subject(userEmail)
                .issuedAt(now).expiresAt(now.plus(LIFETIME)).id(UUID.randomUUID().toString()).build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).type("JWT").build();
        return new TokenDto(encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue(),
                "Bearer", LIFETIME.toSeconds());
    }
}
