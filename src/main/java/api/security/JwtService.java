// CAMADA: Segurança
// RESPONSABILIDADE: gera e valida tokens JWT (HS256) com a chave vinda da configuração.
// SITUAÇÃO: implementada.
package api.security;

import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.Optional;
import javax.crypto.SecretKey;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Service;

@Service
public class JwtService {
    private final SecretKey chave;
    private final long expiracaoSegundos;

    public JwtService(JwtProperties properties) {
        String secret = properties.secret();
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException(
                    "Defina a variável de ambiente JWT_SECRET com no mínimo 32 caracteres");
        }
        this.chave = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.expiracaoSegundos = properties.expirationSeconds() > 0 ? properties.expirationSeconds() : 3600;
    }

    public String gerarToken(String username) {
        Date agora = new Date();
        return Jwts.builder()
                .subject(username)
                .issuedAt(agora)
                .expiration(new Date(agora.getTime() + expiracaoSegundos * 1000))
                .signWith(chave)
                .compact();
    }

    public long getExpiracaoSegundos() {
        return expiracaoSegundos;
    }

    /** Retorna o username se o token for válido (assinatura e validade); vazio caso contrário. */
    public Optional<String> extrairUsername(String token) {
        try {
            return Optional.ofNullable(Jwts.parser().verifyWith(chave).build()
                    .parseSignedClaims(token).getPayload().getSubject());
        } catch (JwtException | IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
