package ec.edu.tesis.SeguimientoEvolutivo.RAG.repository;

import ec.edu.tesis.SeguimientoEvolutivo.RAG.model.FragmentoClinico;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface FragmentoClinicoRepository
        extends MongoRepository<FragmentoClinico, String> {

    List<FragmentoClinico> findByModeloEmbedding(String modeloEmbedding);

    long countByModeloEmbedding(String modeloEmbedding);
}