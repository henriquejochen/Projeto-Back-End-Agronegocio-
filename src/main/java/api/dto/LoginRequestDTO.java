// CAMADA: DTO
// RESPONSABILIDADE: valida os dados de login.
// SITUAÇÃO: implementada.
package api.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

@Schema(description = "Credenciais de acesso")
public record LoginRequestDTO(
        @NotBlank(message = "Usuário é obrigatório")
        @Schema(example = "admin")
        String username,

        @NotBlank(message = "Senha é obrigatória")
        @Schema(example = "senha-do-admin")
        String password
) {
}
