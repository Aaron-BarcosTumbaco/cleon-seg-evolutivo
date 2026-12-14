package ec.edu.tesis.SeguimientoEvolutivo.security;

import ec.edu.tesis.SeguimientoEvolutivo.config.TokenJwtConfig;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

@Component
public class JwtValidationFilter extends OncePerRequestFilter {

    private final TokenJwtConfig tokenJwtConfig;

    public JwtValidationFilter(TokenJwtConfig tokenJwtConfig) {
        this.tokenJwtConfig = tokenJwtConfig;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getServletPath();
        return path.equals("/api/auth/login") || path.equals("/api/auth/logout");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain) throws ServletException, IOException {
        String token = obtenerToken(request);

        if (token == null || token.isBlank()) {
            filterChain.doFilter(request, response);
            return;
        }

        try {
            Claims claims = Jwts.parser().verifyWith(tokenJwtConfig.getSecretKey()).build().parseSignedClaims(token).getPayload();
            String username = claims.getSubject();

            if (username == null || username.isBlank()) {
                responderNoAutorizado(response);
                return;
            }

            Collection<SimpleGrantedAuthority> authorities = obtenerAutoridades(claims);
            var authentication = new UsernamePasswordAuthenticationToken(username, null, authorities);
            SecurityContextHolder.getContext().setAuthentication(authentication);

        } catch (JwtException | IllegalArgumentException ex) {
            SecurityContextHolder.clearContext();
            responderNoAutorizado(response);
            return;
        }

        filterChain.doFilter(request, response);
    }

    private String obtenerToken(HttpServletRequest request) {
        String authorization = request.getHeader(HttpHeaders.AUTHORIZATION);

        if (authorization != null && authorization.startsWith("Bearer ")) {
            return authorization.substring(7).trim();
        }

        Cookie[] cookies = request.getCookies();

        if (cookies != null) {
            for (Cookie cookie : cookies) {
                if ("SEGUIMIENTO_JWT".equals(cookie.getName()) || "JWT_TOKEN".equals(cookie.getName())) {
                    return cookie.getValue();
                }
            }
        }

        return null;
    }

    private Collection<SimpleGrantedAuthority> obtenerAutoridades(Claims claims) {
        List<SimpleGrantedAuthority> resultado = new ArrayList<>();
        Object valor = claims.get("authorities");

        try {
            JsonNode autoridades;

            if (valor instanceof String contenido) {
                autoridades = new ObjectMapper().readTree(contenido);
            } else {
                autoridades = new ObjectMapper().valueToTree(valor);
            }

            if (autoridades.isArray()) {
                for (JsonNode autoridad : autoridades) {
                    String nombre = autoridad.isTextual()
                            ? autoridad.asText()
                            : autoridad.path("authority").asText(null);

                    if (nombre != null && !nombre.isBlank()) {
                        String normalizado = nombre.startsWith("ROLE_") ? nombre : "ROLE_" + nombre;
                        resultado.add(new SimpleGrantedAuthority(normalizado));
                    }
                }
            }
        } catch (Exception ex) {
            throw new IllegalArgumentException("No se pudieron interpretar las autoridades del JWT", ex);
        }

        return resultado;
    }

    private void responderNoAutorizado(HttpServletResponse response) throws IOException {
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write("{\"error\":\"Token JWT ausente o inválido\"}");
    }
}