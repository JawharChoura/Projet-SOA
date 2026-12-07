package com.billetterie.auth.security;

import com.billetterie.auth.model.AuthUser;
import io.jsonwebtoken.Jwts;
import java.time.Clock;
import java.time.Instant;
import java.util.Date;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class JwtTokenService {

    private final JwtKeyProvider keyProvider;
    private final Clock clock;
    private final String issuer;
    private final long expirationMillis;

    public JwtTokenService(
            JwtKeyProvider keyProvider,
            @Value("${jwt.issuer:http://auth-service:8081}") String issuer,
            @Value("${jwt.expiration-ms:86400000}") long expirationMillis) {
        if (expirationMillis <= 0) {
            throw new IllegalArgumentException("jwt.expiration-ms doit être supérieur à zéro");
        }
        this.keyProvider = keyProvider;
        this.issuer = issuer;
        this.expirationMillis = expirationMillis;
        this.clock = Clock.systemUTC();
    }

    public String issue(AuthUser user) {
        Instant issuedAt = clock.instant();
        Instant expiresAt = issuedAt.plusMillis(expirationMillis);
        var token = Jwts.builder()
                .header()
                    .keyId(keyProvider.getKeyId())
                    .and()
                .issuer(issuer)
                .subject(user.getId().toString())
                .issuedAt(Date.from(issuedAt))
                .expiration(Date.from(expiresAt))
                .claim("email", user.getEmail())
                .claim("roles", user.getRoles().stream().map(Enum::name).sorted().toList())
                .claim("nom", user.getLastName())
                .claim("prenom", user.getFirstName())
                .claim("telephone", user.getTelephone());
        if (user.getPartnerCode() != null) {
            token.claim("partnerCode", user.getPartnerCode());
        }
        return token.signWith(keyProvider.getPrivateKey(), Jwts.SIG.RS256).compact();
    }

    public long getExpirationSeconds() {
        return expirationMillis / 1000;
    }
}
