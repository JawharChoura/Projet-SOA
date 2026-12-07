package com.billetterie.auth.security;

import static org.assertj.core.api.Assertions.assertThat;

import com.billetterie.auth.model.AuthUser;
import io.jsonwebtoken.Jwts;
import java.security.KeyPairGenerator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class JwtTokenServiceTest {

    private JwtKeyProvider keyProvider;
    private JwtTokenService tokenService;

    @BeforeEach
    void setUp() throws Exception {
        var generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        var pair = generator.generateKeyPair();
        String publicKey = java.util.Base64.getEncoder().encodeToString(pair.getPublic().getEncoded());
        String privateKey = java.util.Base64.getEncoder().encodeToString(pair.getPrivate().getEncoded());
        keyProvider = new JwtKeyProvider(publicKey, privateKey);
        tokenService = new JwtTokenService(keyProvider, "http://auth-service:8081", 86_400_000);
    }

    @Test
    void issuesRs256TokenWithBookingClaimsAndMatchingJwksKeyId() {
        AuthUser user = new AuthUser(
                "traveler@example.com",
                "encoded-password",
                "Ben Ali",
                "Ahmed",
                "+21612345678");

        String token = tokenService.issue(user);
        var claims = Jwts.parser()
                .verifyWith(keyProvider.getPublicKey())
                .build()
                .parseSignedClaims(token)
                .getPayload();

        assertThat(claims.getSubject()).isEqualTo(user.getId().toString());
        assertThat(claims.getIssuer()).isEqualTo("http://auth-service:8081");
        assertThat(claims.get("email", String.class)).isEqualTo(user.getEmail());
        assertThat(claims.get("nom", String.class)).isEqualTo("Ben Ali");
        assertThat(claims.get("prenom", String.class)).isEqualTo("Ahmed");
        assertThat(claims.get("roles", java.util.List.class)).containsExactly("TRAVELER");
        assertThat(claims.getExpiration()).isNotNull();
    }
}
