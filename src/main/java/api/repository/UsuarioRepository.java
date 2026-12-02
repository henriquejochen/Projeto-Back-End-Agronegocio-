// CAMADA: Repository
// RESPONSABILIDADE: persiste e consulta os usuários.
// SITUAÇÃO: implementada.
package api.repository;

import java.util.Optional;
import api.model.Usuario;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {
    Optional<Usuario> findByUsername(String username);

    boolean existsByUsername(String username);
}
