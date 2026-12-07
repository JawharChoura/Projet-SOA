package com.billetterie.auth.api;

import com.billetterie.auth.security.JwtKeyProvider;
import java.math.BigInteger;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class JwksController {

    private final JwtKeyProvider keyProvider;

    public JwksController(JwtKeyProvider keyProvider) {
        this.keyProvider = keyProvider;
    }

    @GetMapping("/.well-known/jwks.json")
    public Map<String, Object> getJwks() {
        var publicKey = keyProvider.getPublicKey();
        Map<String, String> key = Map.of(
                "kty", "RSA",
                "use", "sig",
                "kid", keyProvider.getKeyId(),
                "alg", "RS256",
                "n", encodeUnsigned(publicKey.getModulus()),
                "e", encodeUnsigned(publicKey.getPublicExponent()));
        return Map.of("keys", List.of(key));
    }

    private String encodeUnsigned(BigInteger value) {
        byte[] bytes = value.toByteArray();
        if (bytes.length > 1 && bytes[0] == 0) {
            bytes = java.util.Arrays.copyOfRange(bytes, 1, bytes.length);
        }
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
