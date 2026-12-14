package ec.edu.tesis.SeguimientoEvolutivo.RAG.service;

import ec.edu.tesis.SeguimientoEvolutivo.RAG.dto.ResultadoSemanticoDTO;
import ec.edu.tesis.SeguimientoEvolutivo.RAG.model.FragmentoClinico;
import ec.edu.tesis.SeguimientoEvolutivo.RAG.repository.FragmentoClinicoRepository;
import ec.edu.tesis.SeguimientoEvolutivo.RAG.util.SimilitudCoseno;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class BusquedaDatasetClinicoService {

    private final FragmentoClinicoRepository fragmentoClinicoRepository;
    private final EmbeddingService embeddingService;

    @Value("${spring.ai.ollama.embedding.options.model}")
    private String modeloEmbedding;

    @Value("${rag.dataset.top-k:1}")
    private int topK;

    @Value("${rag.dataset.similitud-minima:0.50}")
    private double similitudMinima;

    @Value("${rag.dataset.busqueda.habilitada:false}")
    private boolean habilitada;

    private volatile List<FragmentoClinico> fragmentos = List.of();

    public synchronized void cargarIndice() {
        long inicio = System.nanoTime();

        if (!habilitada) {
            fragmentos = List.of();
            return;
        }

        fragmentos = fragmentoClinicoRepository
                .findByModeloEmbedding(modeloEmbedding)
                .stream()
                .filter(fragmento ->
                        "MTSamples".equals(fragmento.fuente()))
                .filter(fragmento ->
                        fragmento.contenido() != null
                                && !fragmento.contenido().isBlank())
                .filter(fragmento ->
                        embeddingService.esValido(fragmento.embedding()))
                .toList();

        log.info("Índice MTSamples: {} fragmentos cargados en {} ms",
                fragmentos.size(),
                (System.nanoTime() - inicio) / 1_000_000);
    }

    public List<ResultadoSemanticoDTO> buscar(float[] vectorPregunta) {
        if (!habilitada || fragmentos.isEmpty()) {
            return List.of();
        }

        long inicio = System.nanoTime();

        embeddingService.validarEmbedding(vectorPregunta);

        List<ResultadoSemanticoDTO> resultados = fragmentos.stream()
                .map(fragmento -> comparar(fragmento, vectorPregunta))
                .filter(resultado ->
                        resultado.similitud() >= similitudMinima)
                .sorted(Comparator.comparingDouble(
                        ResultadoSemanticoDTO::similitud).reversed())
                .limit(topK)
                .toList();

        log.info("Búsqueda MTSamples: {} ms, {} resultados",
                (System.nanoTime() - inicio) / 1_000_000,
                resultados.size());

        return resultados;
    }

    private ResultadoSemanticoDTO comparar(
            FragmentoClinico fragmento, float[] vectorPregunta) {

        double similitud = SimilitudCoseno.calcular(
                vectorPregunta, fragmento.embedding()
        );

        return new ResultadoSemanticoDTO(
                fragmento.id(),
                "MTSamples",
                fragmento.titulo(),
                fragmento.contenido(),
                similitud
        );
    }

    public int obtenerCantidadVectorizada() {
        return fragmentos.size();
    }
}