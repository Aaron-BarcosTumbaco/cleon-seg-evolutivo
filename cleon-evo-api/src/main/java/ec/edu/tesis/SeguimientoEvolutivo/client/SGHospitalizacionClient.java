package ec.edu.tesis.SeguimientoEvolutivo.client;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.NullNode;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;

@Slf4j
@Component
@RequiredArgsConstructor
public class SGHospitalizacionClient {

    private final RestTemplate restTemplate;

    @Value("${sghospitalizacion.base-url}")
    private String baseUrl;

    public String extraerToken(HttpServletRequest request) {
        String authorization = request.getHeader(HttpHeaders.AUTHORIZATION);

        if (authorization != null && authorization.startsWith("Bearer ")) {
            return authorization.substring(7).trim();
        }

        Cookie[] cookies = request.getCookies();

        if (cookies != null) {
            for (Cookie cookie : cookies) {
                if ("SEGUIMIENTO_JWT".equals(cookie.getName())
                        || "JWT_TOKEN".equals(cookie.getName())) {
                    return cookie.getValue();
                }
            }
        }

        return null;
    }

    public JsonNode obtenerHistoriaClinica(String cedula, String token) {
        return consultar("Historia clínica",
                "/api/v1/historias-clinicas/paciente/cedula/" + cedula, token);
    }

    public JsonNode obtenerHospitalizaciones(String cedula, String token) {
        return consultar("Hospitalizaciones",
                "/api/v1/hospitalizaciones/paciente/cedula/" + cedula, token);
    }

    public JsonNode obtenerAnamnesis(String cedula, String token) {
        return consultar("Anamnesis",
                "/api/v1/anamnesis/paciente/cedula/" + cedula, token);
    }

    public JsonNode obtenerExamenesFisicos(String cedula, String token) {
        return consultar("Exámenes físicos",
                "/api/v1/examenes-medicos/paciente/cedula/" + cedula, token);
    }

    public JsonNode obtenerHistoriaClinica(String cedula, HttpServletRequest request) {
        return obtenerHistoriaClinica(cedula, extraerToken(request));
    }

    public JsonNode obtenerHospitalizaciones(String cedula, HttpServletRequest request) {
        return obtenerHospitalizaciones(cedula, extraerToken(request));
    }

    public JsonNode obtenerAnamnesis(String cedula, HttpServletRequest request) {
        return obtenerAnamnesis(cedula, extraerToken(request));
    }

    public JsonNode obtenerExamenesFisicos(String cedula, HttpServletRequest request) {
        return obtenerExamenesFisicos(cedula, extraerToken(request));
    }

    private JsonNode consultar(String servicio, String path, String token) {
        long inicio = System.nanoTime();

        URI uri = UriComponentsBuilder.fromUriString(baseUrl)
                .path(path).build().encode().toUri();

        HttpHeaders headers = new HttpHeaders();

        if (token != null && !token.isBlank()) {
            headers.setBearerAuth(token);
            headers.add(HttpHeaders.COOKIE, "JWT_TOKEN=" + token);
        }

        try {
            JsonNode respuesta = restTemplate.exchange(
                    uri, HttpMethod.GET, new HttpEntity<Void>(headers), JsonNode.class
            ).getBody();

            return respuesta != null ? respuesta : NullNode.getInstance();

        } catch (HttpClientErrorException.NotFound ex) {
            return NullNode.getInstance();

        } catch (ResourceAccessException ex) {
            log.warn("Error de comunicación con SGHospitalización: {}", servicio);

            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "No se pudo consultar el servicio de " + servicio);

        } finally {
            log.info("SGHospitalización - {}: {} ms",
                    servicio, (System.nanoTime() - inicio) / 1_000_000);
        }
    }
}