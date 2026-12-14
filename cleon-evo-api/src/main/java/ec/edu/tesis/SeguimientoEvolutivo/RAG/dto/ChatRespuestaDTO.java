package ec.edu.tesis.SeguimientoEvolutivo.RAG.dto;

import java.util.List;

public record ChatRespuestaDTO(
        String pregunta,
        String respuesta,
        List<String> fuentesClinicas,
        List<ResultadoSemanticoDTO> fuentesConocimiento
) {
}