package ec.edu.tesis.SeguimientoEvolutivo.RAG.service;

import ec.edu.tesis.SeguimientoEvolutivo.RAG.dto.ResultadoSemanticoDTO;
import ec.edu.tesis.SeguimientoEvolutivo.RAG.model.FragmentoClinico;
import ec.edu.tesis.SeguimientoEvolutivo.RAG.repository.FragmentoClinicoRepository;
import ec.edu.tesis.SeguimientoEvolutivo.RAG.util.ConsultaRag;
import ec.edu.tesis.SeguimientoEvolutivo.RAG.util.SimilitudCoseno;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.PriorityQueue;
import java.util.Set;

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

    private volatile List<FragmentoIndexado> fragmentos = List.of();

    private record FragmentoIndexado(String id, float[] embedding, Set<ConsultaRag.Tema> temas) {}

    private record Candidato(FragmentoIndexado fragmento, double similitud, int orden) {}

    public synchronized void cargarIndice() {
        long inicio = System.nanoTime();

        if (!habilitada) {
            fragmentos = List.of();
            log.info("Búsqueda MTSamples deshabilitada");
            return;
        }

        List<FragmentoClinico> almacenados = fragmentoClinicoRepository.findByModeloEmbedding(modeloEmbedding);
        List<FragmentoIndexado> indice = new ArrayList<>();

        for (FragmentoClinico fragmento : almacenados) {
            if (!"MTSamples".equals(fragmento.fuente())
                    || fragmento.contenido() == null
                    || fragmento.contenido().isBlank()
                    || !embeddingService.esValido(fragmento.embedding())) {
                continue;
            }

            indice.add(new FragmentoIndexado(
                    fragmento.id(),
                    SimilitudCoseno.normalizar(fragmento.embedding()),
                    ConsultaRag.temas(fragmento.contenido())
            ));
        }

        fragmentos = List.copyOf(indice);

        log.info("Índice MTSamples: {} fragmentos normalizados y clasificados en {} ms",
                fragmentos.size(), (System.nanoTime() - inicio) / 1_000_000);
    }

    public boolean disponible() {
        return habilitada && topK > 0 && !fragmentos.isEmpty();
    }

    public List<ResultadoSemanticoDTO> buscar(float[] vectorPregunta) {
        if (!disponible()) return List.of();

        embeddingService.validarEmbedding(vectorPregunta);

        return buscarNormalizado(SimilitudCoseno.normalizar(vectorPregunta), null);
    }

    List<ResultadoSemanticoDTO> buscarNormalizado(float[] vectorPregunta) {
        return buscarNormalizado(vectorPregunta, null);
    }

    List<ResultadoSemanticoDTO> buscarNormalizado(float[] vectorPregunta, ConsultaRag.Tema tema) {
        List<FragmentoIndexado> indice = fragmentos;

        if (!habilitada || indice.isEmpty() || topK <= 0) return List.of();

        long inicio = System.nanoTime();

        Comparator<Candidato> comparador = Comparator.comparingDouble(Candidato::similitud)
                .thenComparing(Comparator.comparingInt(Candidato::orden).reversed());

        PriorityQueue<Candidato> mejores = new PriorityQueue<>(Math.min(topK, indice.size()), comparador);

        int comparados = 0;
        int descartadosTema = 0;
        int coincidencias = 0;

        for (int i = 0; i < indice.size(); i++) {
            FragmentoIndexado fragmento = indice.get(i);

            if (tema != null && !fragmento.temas().contains(tema)) {
                descartadosTema++;
                continue;
            }

            double similitud = SimilitudCoseno.productoEscalar(vectorPregunta, fragmento.embedding());

            comparados++;

            if (similitud < similitudMinima) continue;

            coincidencias++;

            Candidato candidato = new Candidato(fragmento, similitud, i);

            if (mejores.size() < topK) {
                mejores.offer(candidato);
            } else if (comparador.compare(candidato, mejores.peek()) > 0) {
                mejores.poll();
                mejores.offer(candidato);
            }
        }

        List<ResultadoSemanticoDTO> resultados = mejores.stream()
                .sorted(comparador.reversed())
                .map(candidato -> new ResultadoSemanticoDTO(
                        candidato.fragmento().id(),
                        "MTSamples",
                        "Caso externo de evaluación técnica",
                        "Contenido reservado hasta revisión de privacidad y pertinencia.",
                        candidato.similitud()
                ))
                .toList();

        log.info("Búsqueda MTSamples: {} ms, {} comparados, {} descartados por tema, {} coincidencias, {} resultados",
                (System.nanoTime() - inicio) / 1_000_000, comparados, descartadosTema, coincidencias, resultados.size());

        return resultados;
    }

    public int obtenerCantidadVectorizada() {
        return fragmentos.size();
    }
}
