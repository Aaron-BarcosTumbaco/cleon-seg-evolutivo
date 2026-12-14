package ec.edu.tesis.SeguimientoEvolutivo.service;

import com.fasterxml.jackson.databind.JsonNode;
import ec.edu.tesis.SeguimientoEvolutivo.client.CitaMedicaClient;
import ec.edu.tesis.SeguimientoEvolutivo.dto.MedicoPerfilDTO;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.stream.Collectors;
import java.util.stream.Stream;

@Service
public class MedicoPerfilService {

    private final CitaMedicaClient citaMedicaClient;

    public MedicoPerfilService(CitaMedicaClient citaMedicaClient) {
        this.citaMedicaClient = citaMedicaClient;
    }

    public MedicoPerfilDTO obtenerMiPerfil(String username, String jwt) {

        JsonNode respuesta = citaMedicaClient.obtenerMedicos(jwt);

        if (respuesta == null || !respuesta.isArray()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Cita Médica no devolvió una lista válida de médicos"
            );
        }

        for (JsonNode medico : respuesta) {

            String usuarioMedico = medico
                    .path("usuario")
                    .path("username")
                    .asText("");

            if (!username.equals(usuarioMedico)) {
                continue;
            }

            JsonNode persona = medico.path("persona");

            String nombreCompleto = Stream.of(
                            texto(persona, "primerNombre"),
                            texto(persona, "segundoNombre"),
                            texto(persona, "primerApellido"),
                            texto(persona, "segundoApellido")
                    )
                    .filter(valor -> valor != null && !valor.isBlank())
                    .collect(Collectors.joining(" "));

            return new MedicoPerfilDTO(
                    medico.path("id").isNumber()
                            ? medico.path("id").asLong()
                            : null,
                    username,
                    texto(persona, "cedula"),
                    nombreCompleto,
                    texto(medico, "especialidad"),
                    texto(medico, "telefono"),
                    texto(medico, "correo"),
                    medico.path("activo").isBoolean()
                            ? medico.path("activo").asBoolean()
                            : null
            );
        }

        throw new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "No se encontró un médico asociado al usuario autenticado"
        );
    }

    private String texto(JsonNode nodo, String campo) {
        JsonNode valor = nodo.path(campo);
        return valor.isMissingNode() || valor.isNull()
                ? null
                : valor.asText();
    }
}