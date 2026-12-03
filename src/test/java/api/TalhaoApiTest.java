// CAMADA: Teste de integração
// RESPONSABILIDADE: verifica edição, exclusão, paginação e filtros de talhões em PostgreSQL isolado.
// SITUAÇÃO: implementada.
package api;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers
class TalhaoApiTest {
    @Container
    static final PostgreSQLContainer<?> banco = new PostgreSQLContainer<>("postgres:16-alpine");

    @DynamicPropertySource
    static void configurarBanco(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", banco::getJdbcUrl);
        registry.add("spring.datasource.username", banco::getUsername);
        registry.add("spring.datasource.password", banco::getPassword);
        registry.add("security.jwt.secret", () -> "chave-jwt-somente-para-testes-0123456789");
        registry.add("security.bootstrap.username", () -> "admin-teste");
        registry.add("security.bootstrap.password", () -> "senha-teste-123");
    }

    @Autowired TestRestTemplate http;
    @Autowired JdbcTemplate jdbc;

    private volatile String token;

    private String token() {
        if (token == null) {
            var response = http.postForEntity("/auth/login",
                    Map.of("username", "admin-teste", "password", "senha-teste-123"), JsonNode.class);
            assertThat(response.getStatusCode().value()).isEqualTo(200);
            token = response.getBody().path("token").asText();
        }
        return token;
    }

    private ResponseEntity<JsonNode> enviar(HttpMethod method, String path, Object body, boolean autenticado) {
        var headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        if (autenticado) {
            headers.setBearerAuth(token());
        }
        return http.exchange(path, method, new HttpEntity<>(body, headers), JsonNode.class);
    }

    private ResponseEntity<JsonNode> enviar(HttpMethod method, String path, Object body) {
        return enviar(method, path, body, true);
    }

    private long cadastrar(String path, Object body) {
        var response = enviar(HttpMethod.POST, path, body);
        assertThat(response.getStatusCode().value()).isEqualTo(201);
        return response.getBody().path("id").asLong();
    }

    private Map<String, Object> talhao(String nome, String area, boolean irrigado) {
        return Map.of("nome", nome, "areaHectares", new BigDecimal(area), "irrigado", irrigado);
    }

    private long plantio(long talhao, boolean exigeIrrigacao, String area) {
        long cultura = cadastrar("/culturas", Map.of("nome", "Cultura teste", "cicloDias", 90, "exigeIrrigacao", exigeIrrigacao));
        return cadastrar("/plantios", Map.of("talhaoId", talhao, "culturaId", cultura,
                "areaHectares", new BigDecimal(area), "dataPlantio", LocalDate.now().toString()));
    }

    private void erro(ResponseEntity<JsonNode> response, int status, String mensagem) {
        assertThat(response.getStatusCode().value()).isEqualTo(status);
        assertThat(response.getBody().path("status").asInt()).isEqualTo(status);
        assertThat(response.getBody().path("mensagem").asText()).contains(mensagem);
        assertThat(response.getBody().path("campos").isArray()).isTrue();
    }

    @Test
    void editaTalhaoENormalizaNome() {
        long id = cadastrar("/talhoes", talhao("Talhão antigo", "10", false));
        var response = enviar(HttpMethod.PUT, "/talhoes/" + id, talhao("  Talhão novo  ", "12.50", true));
        assertThat(response.getStatusCode().value()).isEqualTo(200);
        assertThat(response.getBody().path("id").asLong()).isEqualTo(id);
        assertThat(response.getBody().path("nome").asText()).isEqualTo("Talhão novo");
        assertThat(response.getBody().path("areaHectares").decimalValue()).isEqualByComparingTo("12.50");
        assertThat(response.getBody().path("irrigado").asBoolean()).isTrue();
        assertThat(http.getForEntity("/talhoes/" + id, JsonNode.class).getBody()).isEqualTo(response.getBody());
    }

    @Test
    void edicaoNaoReduzAreaAbaixoDaOcupadaNemRemoveIrrigacaoNecessaria() {
        long id = cadastrar("/talhoes", talhao("Talhão ocupado", "10", true));
        plantio(id, true, "6");
        erro(enviar(HttpMethod.PUT, "/talhoes/" + id, talhao("Talhão ocupado", "5.99", true)), 400, "área ocupada");
        erro(enviar(HttpMethod.PUT, "/talhoes/" + id, talhao("Talhão ocupado", "10", false)), 400, "exige irrigação");
        var igualOcupada = enviar(HttpMethod.PUT, "/talhoes/" + id, talhao("Talhão ocupado", "6", true));
        assertThat(igualOcupada.getStatusCode().value()).isEqualTo(200);
        assertThat(jdbc.queryForObject("select irrigado from talhoes where id = ?", Boolean.class, id)).isTrue();
    }

    @Test
    void excluiTalhaoSemPlantiosEBloqueiaTalhaoComPlantios() {
        long livre = cadastrar("/talhoes", talhao("Talhão livre", "3", false));
        var excluido = enviar(HttpMethod.DELETE, "/talhoes/" + livre, null);
        assertThat(excluido.getStatusCode().value()).isEqualTo(204);
        erro(http.getForEntity("/talhoes/" + livre, JsonNode.class), 404, "Talhão não encontrado");

        long ocupado = cadastrar("/talhoes", talhao("Talhão com histórico", "3", false));
        plantio(ocupado, false, "1");
        erro(enviar(HttpMethod.DELETE, "/talhoes/" + ocupado, null), 400, "possui plantios");
        assertThat(jdbc.queryForObject("select count(*) from talhoes where id = ?", Integer.class, ocupado)).isEqualTo(1);
    }

    @Test
    void edicaoEExclusaoExigemTokenERetornam404ParaIdInexistente() {
        long id = cadastrar("/talhoes", talhao("Talhão protegido", "2", false));
        erro(enviar(HttpMethod.PUT, "/talhoes/" + id, talhao("Invasor", "2", false), false), 401, "");
        erro(enviar(HttpMethod.DELETE, "/talhoes/" + id, null, false), 401, "");
        assertThat(jdbc.queryForObject("select nome from talhoes where id = ?", String.class, id)).isEqualTo("Talhão protegido");

        erro(enviar(HttpMethod.PUT, "/talhoes/" + Long.MAX_VALUE, talhao("X", "1", false)), 404, "Talhão não encontrado");
        erro(enviar(HttpMethod.DELETE, "/talhoes/" + Long.MAX_VALUE, null), 404, "Talhão não encontrado");
        erro(enviar(HttpMethod.PUT, "/talhoes/" + id, Map.of()), 400, "Dados inválidos");
    }

    @Test
    void listagemPaginaOrdenaEFiltra() {
        String prefixo = "Filtro " + UUID.randomUUID().toString().substring(0, 8);
        cadastrar("/talhoes", talhao(prefixo + " Norte", "5", true));
        cadastrar("/talhoes", talhao(prefixo + " Sul", "20", true));
        cadastrar("/talhoes", talhao(prefixo + " Leste", "8", false));

        var pagina = http.getForEntity("/talhoes?nome=" + prefixo.toLowerCase() + "&irrigado=true&sort=areaHectares,desc&size=1",
                JsonNode.class);
        assertThat(pagina.getStatusCode().value()).isEqualTo(200);
        assertThat(pagina.getBody().path("content")).hasSize(1);
        assertThat(pagina.getBody().path("content").get(0).path("nome").asText()).isEqualTo(prefixo + " Sul");
        assertThat(pagina.getBody().path("page").path("totalElements").asLong()).isEqualTo(2);
        assertThat(pagina.getBody().path("page").path("totalPages").asInt()).isEqualTo(2);
        assertThat(pagina.getBody().path("page").path("size").asInt()).isEqualTo(1);

        var faixa = http.getForEntity("/talhoes?nome=" + prefixo + "&areaMinima=6&areaMaxima=10", JsonNode.class);
        assertThat(faixa.getBody().path("content")).hasSize(1);
        assertThat(faixa.getBody().path("content").get(0).path("nome").asText()).isEqualTo(prefixo + " Leste");

        var padrao = http.getForEntity("/talhoes?nome=" + prefixo, JsonNode.class);
        assertThat(padrao.getBody().path("page").path("size").asInt()).isEqualTo(10);
        assertThat(padrao.getBody().path("content").get(0).path("nome").asText()).isEqualTo(prefixo + " Norte");
    }

    @Test
    void filtrosEOrdenacaoInvalidosRetornam400() {
        erro(http.getForEntity("/talhoes?sort=inexistente", JsonNode.class), 400, "Ordenação inválida");
        erro(http.getForEntity("/talhoes?areaMinima=10&areaMaxima=5", JsonNode.class), 400, "área mínima");
        erro(http.getForEntity("/talhoes?irrigado=talvez", JsonNode.class), 400, "Parâmetro inválido");
    }
}
