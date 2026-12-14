package ec.edu.tesis.SeguimientoEvolutivo.client;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.server.ResponseStatusException;

@Component
public class CitaMedicaClient {

    private final RestTemplate restTemplate;
    private final String baseUrl;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public CitaMedicaClient(RestTemplate restTemplate, @Value("${autenticacion.base-url}") String baseUrl) {
        this.restTemplate = restTemplate;
        this.baseUrl = baseUrl;
    }

    public JsonNode obtenerMedicos(String jwt) {
        return consultar(baseUrl + "/api/medicos", jwt);
    }

    public JsonNode obtenerMedicoPorCedula(String cedula, String jwt) {
        return consultar(baseUrl + "/api/medicos/cedula/" + cedula, jwt);
    }

    public JsonNode obtenerMedicoPorId(Long id, String jwt) {
        return consultar(baseUrl + "/api/medicos/" + id, jwt);
    }

    private JsonNode consultar(String url, String jwt) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(jwt);

        HttpEntity<Void> entity = new HttpEntity<>(headers);

        ResponseEntity<String> response = restTemplate.exchange(
                url,
                HttpMethod.GET,
                entity,
                String.class
        );

        String json = response.getBody();

        if (json == null || json.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Cita Médica devolvió una respuesta vacía");
        }

        try {
            return objectMapper.readTree(json);
        } catch (JsonProcessingException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Cita Médica devolvió un JSON inválido", ex);
        }
    }
}