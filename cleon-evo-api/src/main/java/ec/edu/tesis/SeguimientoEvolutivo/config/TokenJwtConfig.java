package ec.edu.tesis.SeguimientoEvolutivo.config;

import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import javax.crypto.SecretKey;
import java.util.Base64;

@Component
public class TokenJwtConfig {

    private final SecretKey secretKey;

    public TokenJwtConfig(@Value("${JWT_SECRET}") String secretBase64) {
        this.secretKey = Keys.hmacShaKeyFor(Base64.getDecoder().decode(secretBase64));
    }

    public SecretKey getSecretKey() {
        return secretKey;
    }
}