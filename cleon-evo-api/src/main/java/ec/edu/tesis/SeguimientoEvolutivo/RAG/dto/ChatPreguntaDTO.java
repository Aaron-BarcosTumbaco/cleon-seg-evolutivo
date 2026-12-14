package ec.edu.tesis.SeguimientoEvolutivo.RAG.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ChatPreguntaDTO(
        @NotBlank String contextoId,
        @NotBlank @Size(max = 1000) String pregunta
) {
}