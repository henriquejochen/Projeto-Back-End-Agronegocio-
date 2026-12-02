// CAMADA: Segurança
// RESPONSABILIDADE: cria o usuário inicial (senha com BCrypt) se ainda não existir; credenciais vêm do ambiente.
// SITUAÇÃO: implementada.
package api.security;

import api.model.Usuario;
import api.repository.UsuarioRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class UsuarioInicialConfig implements ApplicationRunner {
    private final UsuarioRepository repository;
    private final PasswordEncoder passwordEncoder;
    private final String username;
    private final String password;

    public UsuarioInicialConfig(UsuarioRepository repository, PasswordEncoder passwordEncoder,
                                @Value("${security.bootstrap.username:}") String username,
                                @Value("${security.bootstrap.password:}") String password) {
        this.repository = repository;
        this.passwordEncoder = passwordEncoder;
        this.username = username;
        this.password = password;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (username.isBlank() || password.isBlank() || repository.existsByUsername(username)) {
            return;
        }
        repository.save(new Usuario(username, passwordEncoder.encode(password)));
    }
}
