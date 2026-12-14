package ec.edu.tesis.SeguimientoEvolutivo.RAG.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

@Document(collection = "conocimientos_vectoriales")
public record ConocimientoVectorial(
        @Id String id,
        String modeloEmbedding,
        String hashContenido,
        float[] embedding
) {
}