// CAMADA: Segurança
// RESPONSABILIDADE: autentica a requisição a partir do cabeçalho Authorization: Bearer.
// SITUAÇÃO: implementada.
package api.security;

import java.io.IOException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.web.filter.OncePerRequestFilter;

public class JwtAuthenticationFilter extends OncePerRequestFilter {
    private static final String PREFIXO = "Bearer ";

    private final JwtService jwtService;
    private final UserDetailsService userDetailsService;

    public JwtAuthenticationFilter(JwtService jwtService, UserDetailsService userDetailsService) {
        this.jwtService = jwtService;
        this.userDetailsService = userDetailsService;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String cabecalho = request.getHeader("Authorization");
        if (cabecalho != null && cabecalho.startsWith(PREFIXO)
                && SecurityContextHolder.getContext().getAuthentication() == null) {
            jwtService.extrairUsername(cabecalho.substring(PREFIXO.length()).trim())
                    .ifPresent(username -> autenticar(username, request));
        }
        chain.doFilter(request, response);
    }

    private void autenticar(String username, HttpServletRequest request) {
        try {
            UserDetails usuario = userDetailsService.loadUserByUsername(username);
            if (usuario.isEnabled()) {
                var auth = UsernamePasswordAuthenticationToken.authenticated(
                        usuario, null, usuario.getAuthorities());
                SecurityContextHolder.getContext().setAuthentication(auth);
            }
        } catch (UsernameNotFoundException e) {
            // usuário removido: segue sem autenticação
        }
    }
}
