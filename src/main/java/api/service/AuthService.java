// CAMADA: Service
// RESPONSABILIDADE: autentica usuário e senha e emite o token JWT.
// ROTAS ATENDIDAS: POST /auth/login.
// SITUAÇÃO: implementada.
package api.service;

import api.dto.LoginRequestDTO;
import api.dto.LoginResponseDTO;
import api.security.JwtService;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.stereotype.Service;

@Service
public class AuthService {
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;

    public AuthService(AuthenticationManager authenticationManager, JwtService jwtService) {
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
    }

    public LoginResponseDTO login(LoginRequestDTO dto) {
        // Credenciais inválidas lançam AuthenticationException, tratada como 401 no ApiExceptionHandler.
        authenticationManager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated(dto.username(), dto.password()));
        return new LoginResponseDTO(jwtService.gerarToken(dto.username()), "Bearer",
                jwtService.getExpiracaoSegundos());
    }
}
