package ec.edu.tesis.SeguimientoEvolutivo.RAG.service;

import lombok.RequiredArgsConstructor;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class EmbeddingService {

    private final EmbeddingModel embeddingModel;

    public float[] generarEmbedding(String texto) {
        if (texto == null || texto.isBlank()) {
            throw new IllegalArgumentException(
                    "El texto no puede estar vacío"
            );
        }

        float[] embedding = embeddingModel.embed(texto.trim());

        validarEmbedding(embedding);

        return embedding;
    }

    public List<float[]> generarEmbeddings(List<String> textos) {
        if (textos == null || textos.isEmpty()
                || textos.stream().anyMatch(
                        texto -> texto == null || texto.isBlank())) {
            throw new IllegalArgumentException(
                    "Los textos no pueden estar vacíos"
            );
        }

        List<float[]> embeddings = embeddingModel.embed(
                textos.stream().map(String::trim).toList()
        );

        if (embeddings == null || embeddings.size() != textos.size()) {
            throw new IllegalStateException(
                    "Cantidad de embeddings incorrecta"
            );
        }

        embeddings.forEach(this::validarEmbedding);

        return embeddings;
    }

    public boolean esValido(float[] embedding) {
        if (embedding == null || embedding.length != 1024) {
            return false;
        }

        double norma = 0;

        for (float valor : embedding) {
            if (!Float.isFinite(valor)) {
                return false;
            }

            norma += (double) valor * valor;
        }

        return norma > 0;
    }

    public void validarEmbedding(float[] embedding) {
        if (!esValido(embedding)) {
            throw new IllegalStateException(
                    "El embedding generado no es válido"
            );
        }
    }
}