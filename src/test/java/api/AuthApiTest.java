// CAMADA: Teste de integração
// RESPONSABILIDADE: verifica a autenticação JWT da carta C4 (Guardião) em PostgreSQL isolado.
// SITUAÇÃO: implementada.
package api;

import java.util.Date;
import java.util.Map;
import javax.crypto.SecretKey;
import com.fasterxml.jackson.databind.JsonNode;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers
class AuthApiTest {
    private static final String SEGREDO = "chave-jwt-somente-para-testes-0123456789";
    private static final String USUARIO = "admin-teste";
    private static final String SENHA = "senha-teste-123";

    @Container
    static final PostgreSQLContainer<?> banco = new PostgreSQLContainer<>("postgres:16-alpine");

    @DynamicPropertySource
    static void configurar(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", banco::getJdbcUrl);
        registry.add("spring.datasource.username", banco::getUsername);
        registry.add("spring.datasource.password", banco::getPassword);
        registry.add("security.jwt.secret", () -> SEGREDO);
        registry.add("security.bootstrap.username", () -> USUARIO);
        registry.add("security.bootstrap.password", () -> SENHA);
    }

    @Autowired TestRestTemplate http;
    @Autowired JdbcTemplate jdbc;
    @Autowired PasswordEncoder passwordEncoder;

    private ResponseEntity<JsonNode> enviar(HttpMethod method, String path, Object body, String bearer) {
        var headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        if (bearer != null) {
            headers.set("Authorization", bearer);
        }
        return http.exchange(path, method, new HttpEntity<>(body, headers), JsonNode.class);
    }

    private String login() {
        var r = enviar(HttpMethod.POST, "/auth/login", Map.of("username", USUARIO, "password", SENHA), null);
        assertThat(r.getStatusCode().value()).isEqualTo(200);
        return r.getBody().path("token").asText();
    }

    private static final Map<String, Object> TALHAO = Map.of("nome", "T", "areaHectares", 1, "irrigado", true);

    @Test
    void loginValidoRetornaTokenJwt() {
        var r = enviar(HttpMethod.POST, "/auth/login", Map.of("username", USUARIO, "password", SENHA), null);
        assertThat(r.getStatusCode().value()).isEqualTo(200);
        assertThat(r.getBody().path("tipo").asText()).isEqualTo("Bearer");
        assertThat(r.getBody().path("token").asText().split("\\.")).hasSize(3);
        assertThat(r.getBody().path("expiraEmSegundos").asLong()).isPositive();
    }

    @Test
    void loginInvalidoRetorna401ECamposVaziosRetornam400() {
        var senhaErrada = enviar(HttpMethod.POST, "/auth/login", Map.of("username", USUARIO, "password", "errada"), null);
        assertThat(senhaErrada.getStatusCode().value()).isEqualTo(401);
        assertThat(senhaErrada.getBody().path("status").asInt()).isEqualTo(401);
        var inexistente = enviar(HttpMethod.POST, "/auth/login", Map.of("username", "ninguem", "password", "x"), null);
        assertThat(inexistente.getStatusCode().value()).isEqualTo(401);
        assertThat(inexistente.getBody().path("mensagem").asText()).isEqualTo(senhaErrada.getBody().path("mensagem").asText());
        var vazio = enviar(HttpMethod.POST, "/auth/login", Map.of("username", " ", "password", ""), null);
        assertThat(vazio.getStatusCode().value()).isEqualTo(400);
        assertThat(vazio.getBody().path("campos").size()).isEqualTo(2);
    }

    @Test
    void senhaEhArmazenadaComHashBcrypt() {
        String hash = jdbc.queryForObject("select senha_hash from usuarios where username = ?", String.class, USUARIO);
        assertThat(hash).isNotEqualTo(SENHA).startsWith("$2");
        assertThat(passwordEncoder.matches(SENHA, hash)).isTrue();
    }

    @Test
    void rotasDeEscritaSemTokenRetornam401SemPersistir() {
        Integer antes = jdbc.queryForObject("select count(*) from talhoes", Integer.class);
        assertThat(enviar(HttpMethod.POST, "/talhoes", TALHAO, null).getStatusCode().value()).isEqualTo(401);
        assertThat(enviar(HttpMethod.POST, "/culturas", Map.of("nome", "C", "cicloDias", 10, "exigeIrrigacao", false), null)
                .getStatusCode().value()).isEqualTo(401);
        assertThat(enviar(HttpMethod.POST, "/plantios", Map.of(), null).getStatusCode().value()).isEqualTo(401);
        assertThat(enviar(HttpMethod.PUT, "/plantios/1/colher", Map.of("dataColheita", "2020-01-01"), null)
                .getStatusCode().value()).isEqualTo(401);
        var delete = enviar(HttpMethod.DELETE, "/plantios/1", null, null);
        assertThat(delete.getStatusCode().value()).isEqualTo(401);
        assertThat(delete.getBody().path("status").asInt()).isEqualTo(401);
        assertThat(jdbc.queryForObject("select count(*) from talhoes", Integer.class)).isEqualTo(antes);
    }

    @Test
    void tokensInvalidosRetornam401() {
        SecretKey outraChave = Keys.hmacShaKeyFor("outra-chave-totalmente-diferente-9876543210".getBytes());
        String assinadoPorOutra = Jwts.builder().subject(USUARIO).signWith(outraChave).compact();
        SecretKey chave = Keys.hmacShaKeyFor(SEGREDO.getBytes());
        String expirado = Jwts.builder().subject(USUARIO)
                .issuedAt(new Date(System.currentTimeMillis() - 7_200_000))
                .expiration(new Date(System.currentTimeMillis() - 3_600_000)).signWith(chave).compact();
        String valido = login();
        assertThat(enviar(HttpMethod.POST, "/talhoes", TALHAO, "Bearer abc.def.ghi").getStatusCode().value()).isEqualTo(401);
        assertThat(enviar(HttpMethod.POST, "/talhoes", TALHAO, "Bearer " + assinadoPorOutra).getStatusCode().value()).isEqualTo(401);
        assertThat(enviar(HttpMethod.POST, "/talhoes", TALHAO, "Bearer " + expirado).getStatusCode().value()).isEqualTo(401);
        assertThat(enviar(HttpMethod.POST, "/talhoes", TALHAO, valido).getStatusCode().value()).isEqualTo(401);
    }

    @Test
    void tokenValidoPermiteRotasProtegidas() {
        var r = enviar(HttpMethod.POST, "/talhoes", TALHAO, "Bearer " + login());
        assertThat(r.getStatusCode().value()).isEqualTo(201);
    }

    @Test
    void rotasGetEOpenApiContinuamPublicas() {
        assertThat(http.getForEntity("/talhoes", JsonNode.class).getStatusCode().value()).isEqualTo(200);
        assertThat(http.getForEntity("/culturas", JsonNode.class).getStatusCode().value()).isEqualTo(200);
        assertThat(http.getForEntity("/plantios", JsonNode.class).getStatusCode().value()).isEqualTo(200);
        var spec = http.getForEntity("/v3/api-docs", JsonNode.class);
        assertThat(spec.getStatusCode().value()).isEqualTo(200);
        assertThat(spec.getBody().path("components").path("securitySchemes").has("bearerAuth")).isTrue();
        assertThat(spec.getBody().path("paths").has("/auth/login")).isTrue();
    }
}
