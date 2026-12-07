package com.billetterie.auth.security;

import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class JwtKeyProvider {

    private final RSAPublicKey publicKey;
    private final RSAPrivateKey privateKey;
    private final String keyId;

    public JwtKeyProvider(
            @Value("${jwt.public-key-b64:}") String publicKeyBase64,
            @Value("${jwt.private-key-b64:}") String privateKeyBase64) {
        KeyPair pair = loadOrGenerate(publicKeyBase64, privateKeyBase64);
        this.publicKey = (RSAPublicKey) pair.getPublic();
        this.privateKey = (RSAPrivateKey) pair.getPrivate();
        this.keyId = calculateKeyId(publicKey.getEncoded());
    }

    public RSAPublicKey getPublicKey() {
        return publicKey;
    }

    public RSAPrivateKey getPrivateKey() {
        return privateKey;
    }

    public String getKeyId() {
        return keyId;
    }

    private KeyPair loadOrGenerate(String publicKeyBase64, String privateKeyBase64) {
        if (publicKeyBase64.isBlank() && privateKeyBase64.isBlank()) {
            try {
                KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
                generator.initialize(2048);
                return generator.generateKeyPair();
            } catch (Exception exception) {
                throw new IllegalStateException("Impossible de générer la clé JWT RSA", exception);
            }
        }
        if (publicKeyBase64.isBlank() || privateKeyBase64.isBlank()) {
            throw new IllegalStateException("Les clés JWT publique et privée doivent être configurées ensemble");
        }

        try {
            KeyFactory factory = KeyFactory.getInstance("RSA");
            RSAPublicKey publicKey = (RSAPublicKey) factory.generatePublic(
                    new X509EncodedKeySpec(Base64.getDecoder().decode(publicKeyBase64)));
            RSAPrivateKey privateKey = (RSAPrivateKey) factory.generatePrivate(
                    new PKCS8EncodedKeySpec(Base64.getDecoder().decode(privateKeyBase64)));
            if (!publicKey.getModulus().equals(privateKey.getModulus())) {
                throw new IllegalStateException("Les clés JWT configurées ne correspondent pas");
            }
            return new KeyPair(publicKey, privateKey);
        } catch (IllegalStateException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new IllegalStateException("Les clés JWT RSA configurées sont invalides", exception);
        }
    }

    private String calculateKeyId(byte[] encodedPublicKey) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(encodedPublicKey);
            return Base64.getUrlEncoder().withoutPadding().encodeToString(digest).substring(0, 16);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 n'est pas disponible", exception);
        }
    }
}
