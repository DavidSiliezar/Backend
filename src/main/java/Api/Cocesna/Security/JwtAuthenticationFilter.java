package Api.Cocesna.Security;

import Api.Cocesna.Usuario.Repository.UsuarioRepository;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.MalformedJwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtService jwtService;
    private final UsuarioRepository usuarioRepository;
    private final Api.Cocesna.Sesion.Service.SesionService sesionService;
    private static final String AUTH_COOKIE_NAME = "authToken";

    public JwtAuthenticationFilter(JwtService jwtService, UsuarioRepository usuarioRepository, Api.Cocesna.Sesion.Service.SesionService sesionService) {
        this.jwtService = jwtService;
        this.usuarioRepository = usuarioRepository;
        this.sesionService = sesionService;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {

        if (isPublicEndPoint(request)) {
            filterChain.doFilter(request, response);
            return;
        }

        try {
            String token = null;

            if (request.getCookies() != null) {
                for (Cookie cookie : request.getCookies()) {
                    if (AUTH_COOKIE_NAME.equals(cookie.getName())) {
                        token = cookie.getValue();
                        break;
                    }
                }
            }

            if (token == null) {
                String authHeader = request.getHeader("Authorization");
                if (authHeader != null && authHeader.startsWith("Bearer ")) {
                    token = authHeader.substring(7);
                }
            }

            if (token == null || token.isBlank()) {
                if (!isPublicEndPoint(request)) {
                    sendError(response, "Token no encontrado", HttpServletResponse.SC_UNAUTHORIZED);
                    return;
                }
                filterChain.doFilter(request, response);
                return;
            }

            if (jwtService.validateToken(token)) {
                String username = jwtService.extractUsername(token);

                if (username == null || !usuarioRepository.existsByCorreo(username)) {
                    response.setHeader("Set-Cookie", "authToken=; Path=/; Max-Age=0; HttpOnly; Secure; SameSite=None");
                    sendError(response, "Usuario no existe o ha sido eliminado del sistema", HttpServletResponse.SC_UNAUTHORIZED);
                    return;
                }

                if (!usuarioRepository.existsByCorreoAndActivo(username, 1)) {
                    response.setHeader("Set-Cookie", "authToken=; Path=/; Max-Age=0; HttpOnly; Secure; SameSite=None");
                    sendError(response, "Tu cuenta está desactivada. Contacta al administrador.", HttpServletResponse.SC_UNAUTHORIZED);
                    return;
                }

                if (!sesionService.estaVigente(jwtService.extractSessionId(token))) {
                    response.setHeader("Set-Cookie", "authToken=; Path=/; Max-Age=0; HttpOnly; Secure; SameSite=None");
                    sendError(response, "Sesion cerrada o inactiva", HttpServletResponse.SC_UNAUTHORIZED);
                    return;
                }

                String role = jwtService.extractRole(token);

                if (SecurityContextHolder.getContext().getAuthentication() == null) {
                    java.util.List<SimpleGrantedAuthority> authorities = new java.util.ArrayList<>();
                    if (role == null) {
                        authorities.add(new SimpleGrantedAuthority("ROLE_USER"));
                    } else {
                        authorities.add(new SimpleGrantedAuthority(role));
                        if (!role.startsWith("ROLE_")) {
                            authorities.add(new SimpleGrantedAuthority("ROLE_" + role));
                            authorities.add(new SimpleGrantedAuthority("ROLE_" + role.toUpperCase()));
                            authorities.add(new SimpleGrantedAuthority("ROLE_" + role.toLowerCase()));
                        }
                    }

                    UsernamePasswordAuthenticationToken authToken = new UsernamePasswordAuthenticationToken(
                            username, null, authorities);

                    authToken.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                    SecurityContextHolder.getContext().setAuthentication(authToken);
                }
            } else {
                response.setHeader("Set-Cookie", "authToken=; Path=/; Max-Age=0; HttpOnly; Secure; SameSite=None");
                sendError(response, "Token invalido", HttpServletResponse.SC_UNAUTHORIZED);
                return;
            }

            filterChain.doFilter(request, response);
            
        } catch (ExpiredJwtException e) {
            response.setHeader("Set-Cookie", "authToken=; Path=/; Max-Age=0; HttpOnly; Secure; SameSite=None");
            sendError(response, "Token expirado", HttpServletResponse.SC_UNAUTHORIZED);
        } catch (MalformedJwtException e) {
            response.setHeader("Set-Cookie", "authToken=; Path=/; Max-Age=0; HttpOnly; Secure; SameSite=None");
            sendError(response, "Token invalido", HttpServletResponse.SC_FORBIDDEN);
        } catch (Exception e) {
            sendError(response, "Error de autenticacion", HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
        }
    }

    private void sendError(HttpServletResponse response, String mensaje, int status) throws IOException {
        response.setContentType("application/json");
        response.setStatus(status);
        response.getWriter().write(String.format(
                "{\"error\": \"%s\", \"status\": %d}", mensaje, status
        ));
    }

    private boolean isPublicEndPoint(HttpServletRequest request) {
        String path = request.getRequestURI();
        if (path.startsWith("/api/auth/me") || path.startsWith("/auth/me") || path.startsWith("/api/auth/actividad") || path.startsWith("/auth/actividad")) {
            return false;
        }
        return path.startsWith("/api/auth/") ||
               path.startsWith("/auth/") ||
               path.startsWith("/error") ||
               path.startsWith("/ws");
    }
}
