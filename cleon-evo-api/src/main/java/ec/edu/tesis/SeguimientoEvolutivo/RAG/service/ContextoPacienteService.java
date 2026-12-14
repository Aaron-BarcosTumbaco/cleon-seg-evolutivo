package ec.edu.tesis.SeguimientoEvolutivo.RAG.service;

import ec.edu.tesis.SeguimientoEvolutivo.dto.HistorialClinicoDTO;
import ec.edu.tesis.SeguimientoEvolutivo.service.HistorialClinicoService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.JsonNode;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Service
@RequiredArgsConstructor
public class ContextoPacienteService {

    private final HistorialClinicoService historialClinicoService;

    private final Map<String, Contexto> contextos = new ConcurrentHashMap<>();

    private record Contexto(String medico, String cedula, Instant expiracion) {
    }

    public String crearContexto(String medico, String cedula, HttpServletRequest request) {
        HistorialClinicoDTO historial = historialClinicoService.consultarPorCedula(cedula, request);

        if (!tieneDatos(historial)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "No se encontraron registros del paciente");
        }

        contextos.entrySet().removeIf(e -> e.getValue().expiracion().isBefore(Instant.now()));

        String contextoId = UUID.randomUUID().toString();

        contextos.put(contextoId, new Contexto(medico, cedula, Instant.now().plusSeconds(1800)));

        return contextoId;
    }

    public HistorialClinicoDTO obtenerHistorial(String contextoId, String medico, HttpServletRequest request) {
        Contexto contexto = contextos.get(contextoId);

        if (contexto == null || !contexto.medico().equals(medico)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Contexto no disponible");
        }

        if (contexto.expiracion().isBefore(Instant.now())) {
            contextos.remove(contextoId);
            throw new ResponseStatusException(HttpStatus.GONE, "El contexto del paciente ha expirado");
        }

        return historialClinicoService.consultarPorCedula(contexto.cedula(), request);
    }

    private boolean tieneDatos(HistorialClinicoDTO historial) {
        return existe(historial.historiaClinica()) || existe(historial.hospitalizaciones())
                || existe(historial.anamnesis()) || existe(historial.examenesFisicos());
    }

    private boolean existe(JsonNode nodo) {
        return nodo != null && !nodo.isNull() && !nodo.isMissingNode() && !nodo.isEmpty();
    }
}