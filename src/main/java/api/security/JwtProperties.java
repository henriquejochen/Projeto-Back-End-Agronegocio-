// CAMADA: Segurança
// RESPONSABILIDADE: lê a configuração externa do JWT (chave e validade); nada é fixo no código.
// SITUAÇÃO: implementada.
package api.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "security.jwt")
public record JwtProperties(String secret, long expirationSeconds) {
}
