package ec.edu.tesis.SeguimientoEvolutivo.RAG.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.util.List;

@Document(collection = "fragmentos_clinicos")
public record FragmentoClinico(
        @Id String id,
        String documentoId,
        String fuente,
        List<String> categorias,
        String titulo,
        String idioma,
        int numeroFragmento,
        String contenido,
        String modeloEmbedding,
        float[] embedding
) {
}