package ec.edu.tesis.SeguimientoEvolutivo.RAG.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ConsultaSemanticaDTO(

        @NotBlank(message = "La pregunta es obligatoria")
        @Size(max = 1000, message = "La pregunta no puede superar los 1000 caracteres")
        String pregunta

) {
}