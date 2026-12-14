package ec.edu.tesis.SeguimientoEvolutivo.RAG.dto;

public record ResultadoSemanticoDTO(
        String id,
        String categoria,
        String tema,
        String contenido,
        double similitud
) {
}