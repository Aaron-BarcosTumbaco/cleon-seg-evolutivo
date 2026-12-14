package ec.edu.tesis.SeguimientoEvolutivo.RAG.service;

import ec.edu.tesis.SeguimientoEvolutivo.RAG.dto.ConocimientoDTO;
import ec.edu.tesis.SeguimientoEvolutivo.RAG.dto.ResultadoSemanticoDTO;
import ec.edu.tesis.SeguimientoEvolutivo.RAG.model.ConocimientoVectorial;
import ec.edu.tesis.SeguimientoEvolutivo.RAG.model.DocumentoVectorial;
import ec.edu.tesis.SeguimientoEvolutivo.RAG.util.SimilitudCoseno;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.text.Normalizer;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class BusquedaSemanticaService {

    private final BaseConocimientoService baseConocimientoService;
    private final EmbeddingService embeddingService;
    private final BusquedaDatasetClinicoService busquedaDatasetClinicoService;
    private final MongoTemplate mongoTemplate;

    @Value("${spring.ai.ollama.embedding.options.model}")
    private String modeloEmbedding;

    @Value("${rag.busqueda.top-k:2}")
    private int topK;

    @Value("${rag.busqueda.similitud-minima:0.50}")
    private double similitudMinima;

    private volatile List<DocumentoVectorial> documentosVectoriales = List.of();
    private volatile boolean indicePreparado;

    private static final Set<String> PALABRAS_COMUNES = Set.of(
            "que", "cual", "cuales", "como", "debe", "deben", "para", "con",
            "del", "las", "los", "una", "uno", "por", "paciente", "pacientes",
            "aspectos", "generales", "considerarse", "considerar", "sobre"
    );

    @EventListener(ApplicationReadyEvent.class)
    public void prepararIndice() {
        inicializarIndice();
    }

    private synchronized void inicializarIndice() {
        if (indicePreparado) return;

        long inicio = System.nanoTime();
        int recuperados = 0, generados = 0;
        List<DocumentoVectorial> documentos = new ArrayList<>();

        log.info("Preparando índices vectoriales");

        for (ConocimientoDTO conocimiento : baseConocimientoService.obtenerConocimientos()) {
            String texto = construirTexto(conocimiento);
            String hash = generarHash(texto);
            String id = conocimiento.id() + "|" + modeloEmbedding;
            ConocimientoVectorial almacenado = mongoTemplate.findById(id, ConocimientoVectorial.class);
            float[] embedding;

            if (almacenado != null && modeloEmbedding.equals(almacenado.modeloEmbedding())
                    && hash.equals(almacenado.hashContenido())
                    && embeddingService.esValido(almacenado.embedding())) {
                embedding = almacenado.embedding();
                recuperados++;
            } else {
                embedding = embeddingService.generarEmbedding(texto);
                mongoTemplate.save(new ConocimientoVectorial(id, modeloEmbedding, hash, embedding));
                generados++;
            }

            documentos.add(new DocumentoVectorial(conocimiento, embedding));
        }

        busquedaDatasetClinicoService.cargarIndice();
        documentosVectoriales = List.copyOf(documentos);
        indicePreparado = true;

        log.info("Embeddings JSON recuperados: {}", recuperados);
        log.info("Embeddings JSON generados: {}", generados);
        log.info("Índices preparados en {} ms", (System.nanoTime() - inicio) / 1_000_000);
    }

    public float[] generarVectorPregunta(String pregunta) {
        if (pregunta == null || pregunta.isBlank()) {
            throw new IllegalArgumentException("La pregunta no puede estar vacía");
        }

        long inicio = System.nanoTime();
        float[] vector = embeddingService.generarEmbedding(pregunta);
        log.info("Embedding de la pregunta: {} ms", (System.nanoTime() - inicio) / 1_000_000);
        return vector;
    }

    public List<ResultadoSemanticoDTO> buscar(String pregunta) {
        return buscar(pregunta, null);
    }

    public List<ResultadoSemanticoDTO> buscar(String pregunta, String categoria) {
        if (!indicePreparado) inicializarIndice();
        return recuperar(generarVectorPregunta(pregunta), categoria, pregunta);
    }

    public List<ResultadoSemanticoDTO> buscarPorVector(float[] vectorPregunta, String categoria) {
        return recuperar(vectorPregunta, categoria, null);
    }

    private List<ResultadoSemanticoDTO> recuperar(float[] vectorPregunta, String categoria, String pregunta) {
        if (!embeddingService.esValido(vectorPregunta)) {
            throw new IllegalArgumentException("El vector de búsqueda no es válido");
        }

        if (!indicePreparado) inicializarIndice();

        long inicio = System.nanoTime();
        Set<String> terminos = obtenerTerminos(pregunta);
        String texto = pregunta == null ? "" : normalizar(pregunta);

        Comparator<ResultadoSemanticoDTO> comparador = Comparator
                .comparingDouble((ResultadoSemanticoDTO r) -> calcularRelevancia(r, terminos, texto))
                .reversed();

        List<ResultadoSemanticoDTO> resultados = documentosVectoriales.stream()
                .filter(d -> categoria == null || d.conocimiento().categoria().equalsIgnoreCase(categoria))
                .map(d -> comparar(d, vectorPregunta))
                .filter(r -> r.similitud() >= similitudMinima)
                .sorted(comparador)
                .limit(topK)
                .toList();

        log.info("Búsqueda JSON: {} ms", (System.nanoTime() - inicio) / 1_000_000);

        resultados.forEach(r -> log.info("Conocimiento recuperado: {} | Coseno: {} | Relevancia: {}",
                r.id(), r.similitud(), calcularRelevancia(r, terminos, texto)));

        List<ResultadoSemanticoDTO> combinados = new ArrayList<>(resultados);

        if (categoria == null) {
            combinados.addAll(busquedaDatasetClinicoService.buscar(vectorPregunta));
        }

        return List.copyOf(combinados);
    }

    private double calcularRelevancia(ResultadoSemanticoDTO resultado, Set<String> terminos, String pregunta) {
        if (terminos.isEmpty()) return resultado.similitud();

        Set<String> tema = obtenerTerminos(resultado.tema().replace("_", " "));
        Set<String> contenido = obtenerTerminos(resultado.contenido());

        long coincidenciasTema = terminos.stream().filter(tema::contains).count();
        long coincidenciasContenido = terminos.stream().filter(contenido::contains).count();

        double relevancia = resultado.similitud() * 0.75
                + 0.15 * coincidenciasTema / terminos.size()
                + 0.10 * coincidenciasContenido / terminos.size();

        boolean seguimiento = pregunta.contains("seguimiento") || pregunta.contains("evolucion")
                || pregunta.contains("control") || pregunta.contains("comparacion");

        if (seguimiento && "seguimiento_evolutivo".equals(resultado.categoria())
                && coincidenciasTema > 0) {
            relevancia += 0.08;
        }

        return relevancia;
    }

    private Set<String> obtenerTerminos(String texto) {
        if (texto == null || texto.isBlank()) return Set.of();

        Set<String> terminos = new HashSet<>();

        for (String palabra : normalizar(texto).split("[^a-z0-9]+")) {
            if (palabra.length() > 2 && !PALABRAS_COMUNES.contains(palabra)) {
                terminos.add(palabra);
            }
        }

        return terminos;
    }

    private String normalizar(String texto) {
        return Normalizer.normalize(texto.toLowerCase(Locale.ROOT), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "");
    }

    private ResultadoSemanticoDTO comparar(DocumentoVectorial documento, float[] vectorPregunta) {
        ConocimientoDTO conocimiento = documento.conocimiento();
        double similitud = SimilitudCoseno.calcular(vectorPregunta, documento.embedding());

        return new ResultadoSemanticoDTO(conocimiento.id(), conocimiento.categoria(),
                conocimiento.tema(), conocimiento.contenido(), similitud);
    }

    private String construirTexto(ConocimientoDTO conocimiento) {
        return "Categoría: " + conocimiento.categoria().replace("_", " ")
                + ". Tema: " + conocimiento.tema().replace("_", " ")
                + ". Contenido: " + conocimiento.contenido();
    }

    private String generarHash(String texto) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(texto.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("No se pudo generar el hash", ex);
        }
    }

    public int obtenerCantidadVectorizada() {
        return documentosVectoriales.size();
    }
}