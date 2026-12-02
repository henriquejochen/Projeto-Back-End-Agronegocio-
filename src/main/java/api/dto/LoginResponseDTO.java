// CAMADA: DTO
// RESPONSABILIDADE: devolve o token JWT gerado no login.
// SITUAÇÃO: implementada.
package api.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Token JWT para as rotas protegidas")
public record LoginResponseDTO(
        @Schema(description = "Token JWT assinado")
        String token,
        @Schema(example = "Bearer")
        String tipo,
        @Schema(description = "Validade do token em segundos", example = "3600")
        long expiraEmSegundos
) {
}
