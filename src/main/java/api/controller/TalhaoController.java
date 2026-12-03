// CAMADA: Controller
// RESPONSABILIDADE: expõe cadastro, listagem paginada com filtros, busca, edição e exclusão de talhões por DTOs.
// ROTAS ATENDIDAS: /talhoes, conforme docs/contrato-da-api.md.
// SITUAÇÃO: implementada.
package api.controller;

import api.dto.ErroDTO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import java.math.BigDecimal;
import java.net.URI;
import api.dto.TalhaoRequestDTO;
import api.dto.TalhaoResponseDTO;
import api.service.TalhaoService;
import jakarta.validation.Valid;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Talhões", description = "Cadastro, consultas, edição e exclusão de talhões")
@RestController
@RequestMapping("/talhoes")
public class TalhaoController {
    private final TalhaoService service;

    public TalhaoController(TalhaoService service) {
        this.service = service;
    }

    @Operation(summary = "Cadastrar talhão")
    @ApiResponses({
        @ApiResponse(responseCode = "201", description = "Cadastro realizado",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = TalhaoResponseDTO.class))),
        @ApiResponse(responseCode = "400", description = "Dados inválidos",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErroDTO.class))),
        @ApiResponse(responseCode = "401", description = "Token JWT ausente ou inválido",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErroDTO.class)))
    })
    @SecurityRequirement(name = "bearerAuth")
    @PostMapping
    public ResponseEntity<TalhaoResponseDTO> criar(@Valid @RequestBody TalhaoRequestDTO dto) {
        TalhaoResponseDTO resposta = service.criar(dto);
        return ResponseEntity.created(URI.create("/talhoes/" + resposta.id())).body(resposta);
    }

    @Operation(summary = "Listar talhões com paginação, ordenação e filtros opcionais",
        description = "Padrão: página 0, 10 itens, ordenados por id. "
                + "Exemplo: /talhoes?irrigado=true&nome=norte&sort=areaHectares,desc")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Página de cadastros, possivelmente vazia"),
        @ApiResponse(responseCode = "400", description = "Filtro, página ou ordenação inválidos",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErroDTO.class)))
    })
    @GetMapping
    public Page<TalhaoResponseDTO> listar(
            @Parameter(description = "Parte do nome, sem diferenciar maiúsculas")
            @RequestParam(required = false) String nome,
            @Parameter(description = "true para irrigados, false para não irrigados")
            @RequestParam(required = false) Boolean irrigado,
            @Parameter(description = "Área mínima em hectares")
            @RequestParam(required = false) BigDecimal areaMinima,
            @Parameter(description = "Área máxima em hectares")
            @RequestParam(required = false) BigDecimal areaMaxima,
            @ParameterObject @PageableDefault(size = 10, sort = "id", direction = Sort.Direction.ASC) Pageable paginacao) {
        return service.listar(nome, irrigado, areaMinima, areaMaxima, paginacao);
    }

    @Operation(summary = "Buscar talhão por ID")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Cadastro encontrado",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = TalhaoResponseDTO.class))),
        @ApiResponse(responseCode = "400", description = "ID com formato inválido",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErroDTO.class))),
        @ApiResponse(responseCode = "404", description = "Cadastro não encontrado",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErroDTO.class)))
    })
    @GetMapping("/{id}")
    public TalhaoResponseDTO buscar(@PathVariable Long id) {
        return service.buscar(id);
    }

    @Operation(summary = "Editar talhão",
        description = "Substitui nome, área e irrigação. A área não pode ficar menor que a ocupada por plantios ativos.")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Cadastro atualizado",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = TalhaoResponseDTO.class))),
        @ApiResponse(responseCode = "400", description = "Dados inválidos ou regra de área/irrigação violada",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErroDTO.class))),
        @ApiResponse(responseCode = "401", description = "Token JWT ausente ou inválido",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErroDTO.class))),
        @ApiResponse(responseCode = "404", description = "Cadastro não encontrado",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErroDTO.class)))
    })
    @SecurityRequirement(name = "bearerAuth")
    @PutMapping("/{id}")
    public TalhaoResponseDTO atualizar(@PathVariable Long id, @Valid @RequestBody TalhaoRequestDTO dto) {
        return service.atualizar(id, dto);
    }

    @Operation(summary = "Excluir talhão", description = "Só é permitido para talhão sem plantios registrados.")
    @ApiResponses({
        @ApiResponse(responseCode = "204", description = "Cadastro excluído"),
        @ApiResponse(responseCode = "400", description = "Talhão possui plantios ou ID com formato inválido",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErroDTO.class))),
        @ApiResponse(responseCode = "401", description = "Token JWT ausente ou inválido",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErroDTO.class))),
        @ApiResponse(responseCode = "404", description = "Cadastro não encontrado",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErroDTO.class)))
    })
    @SecurityRequirement(name = "bearerAuth")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> excluir(@PathVariable Long id) {
        service.excluir(id);
        return ResponseEntity.noContent().build();
    }
}
