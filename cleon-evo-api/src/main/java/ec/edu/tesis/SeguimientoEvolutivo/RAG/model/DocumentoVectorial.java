package ec.edu.tesis.SeguimientoEvolutivo.RAG.model;

import ec.edu.tesis.SeguimientoEvolutivo.RAG.dto.ConocimientoDTO;

public record DocumentoVectorial(
        ConocimientoDTO conocimiento,
        float[] embedding
) {
}