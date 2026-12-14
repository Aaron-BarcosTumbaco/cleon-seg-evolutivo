package ec.edu.tesis.SeguimientoEvolutivo.dto;

import tools.jackson.databind.JsonNode;

public record HistorialClinicoDTO(
        String cedula,
        JsonNode historiaClinica,
        JsonNode hospitalizaciones,
        JsonNode anamnesis,
        JsonNode examenesFisicos
) {
}