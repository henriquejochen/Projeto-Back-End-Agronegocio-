// CAMADA: Configuração
// RESPONSABILIDADE: serializa as páginas (Page) das listagens num JSON estável: "content" + "page"
//                   (size, number, totalElements, totalPages). Vale para todas as listagens paginadas.
// SITUAÇÃO: implementada.
package api.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.data.web.config.EnableSpringDataWebSupport;
import static org.springframework.data.web.config.EnableSpringDataWebSupport.PageSerializationMode.VIA_DTO;

@Configuration
@EnableSpringDataWebSupport(pageSerializationMode = VIA_DTO)
public class PaginacaoConfig {
}
