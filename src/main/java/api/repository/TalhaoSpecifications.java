// CAMADA: Repository
// RESPONSABILIDADE: monta os filtros opcionais da listagem de talhões (nome, irrigação e faixa de área).
// SITUAÇÃO: implementada.
package api.repository;

import java.math.BigDecimal;
import api.model.Talhao;
import org.springframework.data.jpa.domain.Specification;

public final class TalhaoSpecifications {
    private TalhaoSpecifications() {
    }

    public static Specification<Talhao> filtrar(String nome, Boolean irrigado,
                                                BigDecimal areaMinima, BigDecimal areaMaxima) {
        return Specification.allOf(nomeContem(nome), irrigado(irrigado),
                areaMinima(areaMinima), areaMaxima(areaMaxima));
    }

    private static Specification<Talhao> nomeContem(String nome) {
        if (nome == null || nome.isBlank()) {
            return null;
        }
        String padrao = "%" + nome.strip().toLowerCase() + "%";
        return (raiz, consulta, cb) -> cb.like(cb.lower(raiz.get("nome")), padrao);
    }

    private static Specification<Talhao> irrigado(Boolean irrigado) {
        return irrigado == null ? null : (raiz, consulta, cb) -> cb.equal(raiz.get("irrigado"), irrigado);
    }

    private static Specification<Talhao> areaMinima(BigDecimal area) {
        return area == null ? null : (raiz, consulta, cb) -> cb.greaterThanOrEqualTo(raiz.get("areaHectares"), area);
    }

    private static Specification<Talhao> areaMaxima(BigDecimal area) {
        return area == null ? null : (raiz, consulta, cb) -> cb.lessThanOrEqualTo(raiz.get("areaHectares"), area);
    }
}
