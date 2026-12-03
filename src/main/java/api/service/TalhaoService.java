// CAMADA: Service
// RESPONSABILIDADE: coordena cadastro, consultas, edição e exclusão de talhões; atende /talhoes.
// REGRAS: a edição não pode reduzir a área abaixo da ocupada por plantios ativos (R1) nem remover
//         a irrigação de um talhão com plantio ativo de cultura que exige irrigação (R2);
//         talhão com plantios registrados não pode ser excluído (o histórico de plantios é preservado).
// ROTAS ATENDIDAS: /talhoes, conforme docs/contrato-da-api.md.
// SITUAÇÃO: implementada.
package api.service;

import java.math.BigDecimal;
import api.dto.TalhaoRequestDTO;
import api.dto.TalhaoResponseDTO;
import api.mapper.TalhaoMapper;
import api.model.Talhao;
import api.repository.PlantioRepository;
import api.repository.TalhaoRepository;
import api.repository.TalhaoSpecifications;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TalhaoService {
    private final TalhaoRepository repository;
    private final PlantioRepository plantioRepository;
    private final TalhaoMapper mapper;

    public TalhaoService(TalhaoRepository repository, PlantioRepository plantioRepository, TalhaoMapper mapper) {
        this.repository = repository;
        this.plantioRepository = plantioRepository;
        this.mapper = mapper;
    }

    @Transactional
    public TalhaoResponseDTO criar(TalhaoRequestDTO dto) {
        validarArea(dto.areaHectares());
        return mapper.toResponse(repository.save(mapper.toEntity(dto)));
    }

    @Transactional(readOnly = true)
    public Page<TalhaoResponseDTO> listar(String nome, Boolean irrigado, BigDecimal areaMinima,
                                          BigDecimal areaMaxima, Pageable paginacao) {
        if (areaMinima != null && areaMaxima != null && areaMinima.compareTo(areaMaxima) > 0) {
            throw new RegraDeNegocioException("A área mínima não pode ser maior que a área máxima");
        }
        return repository.findAll(TalhaoSpecifications.filtrar(nome, irrigado, areaMinima, areaMaxima), paginacao)
                .map(mapper::toResponse);
    }

    @Transactional(readOnly = true)
    public TalhaoResponseDTO buscar(Long id) {
        return mapper.toResponse(repository.findById(id)
                .orElseThrow(() -> new TalhaoNaoEncontradoException(id)));
    }

    @Transactional
    public TalhaoResponseDTO atualizar(Long id, TalhaoRequestDTO dto) {
        validarArea(dto.areaHectares());
        // Mesmo bloqueio usado no cadastro de plantios: evita reduzir a área enquanto um plantio é criado.
        Talhao talhao = repository.buscarParaAtualizar(id)
                .orElseThrow(() -> new TalhaoNaoEncontradoException(id));

        BigDecimal ocupada = plantioRepository.somarAreaAtiva(id);
        if (dto.areaHectares().compareTo(ocupada) < 0) {
            throw new RegraDeNegocioException("A área do talhão não pode ser menor que a área ocupada por plantios ativos ("
                    + ocupada.stripTrailingZeros().toPlainString() + " ha)");
        }
        if (!dto.irrigado()
                && plantioRepository.existsByTalhaoIdAndDataColheitaIsNullAndCulturaExigeIrrigacaoTrue(id)) {
            throw new RegraDeNegocioException(
                    "O talhão possui plantio ativo de cultura que exige irrigação; registre a colheita antes de remover a irrigação");
        }

        talhao.atualizar(dto.nome().strip(), dto.areaHectares(), dto.irrigado());
        return mapper.toResponse(talhao);
    }

    @Transactional
    public void excluir(Long id) {
        Talhao talhao = repository.buscarParaAtualizar(id)
                .orElseThrow(() -> new TalhaoNaoEncontradoException(id));
        if (plantioRepository.existsByTalhaoId(id)) {
            throw new RegraDeNegocioException("O talhão possui plantios registrados e não pode ser excluído");
        }
        repository.delete(talhao);
    }

    private void validarArea(BigDecimal areaHectares) {
        if (areaHectares.compareTo(BigDecimal.ZERO) <= 0) {
            throw new RegraDeNegocioException("A área do talhão deve ser maior que zero");
        }
    }
}
