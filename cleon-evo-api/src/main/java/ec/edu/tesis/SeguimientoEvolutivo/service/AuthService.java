package ec.edu.tesis.SeguimientoEvolutivo.service;

import ec.edu.tesis.SeguimientoEvolutivo.client.AutenticacionClient;
import ec.edu.tesis.SeguimientoEvolutivo.dto.LoginRequestDTO;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpStatusCodeException;

import java.util.HashMap;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final AutenticacionClient autenticacionClient;

    @Value("${app.cookie.secure:false}")
    private boolean cookieSecure;

    public ResponseEntity<Map<String, Object>> iniciarSesion(LoginRequestDTO request, HttpServletResponse response) {
        try {
            ResponseEntity<Map> resultado = autenticacionClient.iniciarSesion(request.username(), request.password());
            Map<String, Object> datos = resultado.getBody();

            if (datos == null || datos.get("token") == null) {
                return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(Map.of("error", "El servicio de autenticación no devolvió un token válido"));
            }

            String token = String.valueOf(datos.get("token"));
            if (token.startsWith("Bearer ")) token = token.substring(7).trim();

            ResponseCookie cookie = ResponseCookie.from("SEGUIMIENTO_JWT", token)
                    .httpOnly(true)
                    .secure(cookieSecure)
                    .path("/")
                    .sameSite("Lax")
                    .build();

            response.addHeader("Set-Cookie", cookie.toString());

            Map<String, Object> respuesta = new HashMap<>(datos);
            respuesta.remove("token");

            return ResponseEntity.status(resultado.getStatusCode()).body(respuesta);

        } catch (HttpStatusCodeException ex) {
            HttpStatus status = ex.getStatusCode().is4xxClientError() ? HttpStatus.UNAUTHORIZED : HttpStatus.BAD_GATEWAY;
            return ResponseEntity.status(status).body(Map.of("error", status == HttpStatus.UNAUTHORIZED ? "Usuario o contraseña incorrectos" : "No fue posible comunicarse con el servicio de autenticación"));
        }
    }

    public void cerrarSesion(HttpServletResponse response) {
        ResponseCookie cookie = ResponseCookie.from("SEGUIMIENTO_JWT", "")
                .httpOnly(true)
                .secure(cookieSecure)
                .path("/")
                .sameSite("Lax")
                .maxAge(0)
                .build();

        response.addHeader("Set-Cookie", cookie.toString());
    }
}