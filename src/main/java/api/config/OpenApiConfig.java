// CAMADA: Configuração
// RESPONSABILIDADE: Configura a identificação inicial da API na documentação OpenAPI.
// SITUAÇÃO: implementada.
package api.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {
    @Bean
    public OpenAPI apiDoProjeto() {
        return new OpenAPI()
                .info(new Info()
                    .title("Controle de Plantios")
                    .version("0.1.0")
                    .description("Cadastro e consulta de talhões, culturas e plantios; controle de área, irrigação, previsão e colheita. "
                            + "POST, PUT e DELETE exigem token JWT (obtido em POST /auth/login)."))
                .components(new Components().addSecuritySchemes("bearerAuth",
                        new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")));
    }
}
