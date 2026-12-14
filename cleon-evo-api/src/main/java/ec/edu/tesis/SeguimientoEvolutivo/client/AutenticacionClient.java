package ec.edu.tesis.SeguimientoEvolutivo.client;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

@Component
@RequiredArgsConstructor
public class AutenticacionClient {

    private final RestTemplate restTemplate;

    @Value("${autenticacion.base-url}")
    private String baseUrl;

    @Value("${autenticacion.login-path}")
    private String loginPath;

    public ResponseEntity<Map> iniciarSesion(String username, String password) {
        String url = baseUrl + loginPath;
        Map<String, String> body = Map.of("username", username, "password", password);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        return restTemplate.exchange(url, HttpMethod.POST, new HttpEntity<>(body, headers), Map.class);
    }
}