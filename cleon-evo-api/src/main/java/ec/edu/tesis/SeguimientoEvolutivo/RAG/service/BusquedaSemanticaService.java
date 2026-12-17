package ec.edu.tesis.SeguimientoEvolutivo.RAG.service;

import ec.edu.tesis.SeguimientoEvolutivo.RAG.dto.ConocimientoDTO;
import ec.edu.tesis.SeguimientoEvolutivo.RAG.dto.ResultadoSemanticoDTO;
import ec.edu.tesis.SeguimientoEvolutivo.RAG.model.ConocimientoVectorial;
import ec.edu.tesis.SeguimientoEvolutivo.RAG.util.SimilitudCoseno;
import ec.edu.tesis.SeguimientoEvolutivo.RAG.util.ConsultaRag;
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
import java.util.regex.Pattern;

@Slf4j
@Service
@RequiredArgsConstructor
public class BusquedaSemanticaService {

    private final BaseConocimientoService baseConocimientoService;
    private final EmbeddingService embeddingService;
    private final BusquedaDatasetClinicoService busquedaDatasetClinicoService;
    private final MongoTemplate mongoTemplate;
    private final CacheEmbeddingService cacheEmbeddingService;

    @Value("${spring.ai.ollama.embedding.options.model}")
    private String modeloEmbedding;

    @Value("${rag.busqueda.top-k:2}")
    private int topK;

    @Value("${rag.busqueda.similitud-minima:0.50}")
    private double similitudMinima;

    private volatile List<DocumentoIndexado> documentosVectoriales = List.of();
    private volatile boolean indicePreparado;

    private static final Pattern ACENTOS = Pattern.compile("\\p{M}");
    private static final Pattern SEPARADOR = Pattern.compile("[^a-z0-9]+");

    private static final Set<String> PALABRAS_COMUNES = Set.of(
            "que", "cual", "cuales", "como", "debe", "deben", "para", "con",
            "del", "las", "los", "una", "uno", "por", "paciente", "pacientes",
            "aspectos", "generales", "considerarse", "considerar", "sobre"
    );

    private record DocumentoIndexado(ConocimientoDTO conocimiento, float[] embedding,
                                    Set<String> terminosTema, Set<String> terminosContenido, Set<ConsultaRag.Tema> temas) {}

    private enum Ruta { GENERAL, CASOS_EXTERNOS, COMBINADA }

    private record Candidato(DocumentoIndexado documento, double similitud, double relevancia, int orden) {}

    @EventListener(ApplicationReadyEvent.class)
    public void prepararIndice() {
        inicializarIndice();
    }

    private synchronized void inicializarIndice() {
        if (indicePreparado) return;

        long inicio = System.nanoTime();
        int recuperados = 0;
        int generados = 0;

        List<DocumentoIndexado> documentos = new ArrayList<>();

        log.info("Preparando índices vectoriales optimizados");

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

            documentos.add(new DocumentoIndexado(
                    conocimiento,
                    SimilitudCoseno.normalizar(embedding),
                    obtenerTerminos(conocimiento.tema().replace("_", " ")),
                    obtenerTerminos(conocimiento.contenido()),
                    ConsultaRag.temas(conocimiento.tema() + " " + conocimiento.contenido())
            ));
        }

        busquedaDatasetClinicoService.cargarIndice();

        documentosVectoriales = List.copyOf(documentos);
        indicePreparado = true;

        log.info("Embeddings JSON recuperados: {}", recuperados);
        log.info("Embeddings JSON generados: {}", generados);
        log.info("Documentos JSON normalizados: {}", documentos.size());
        log.info("Índices preparados en {} ms", (System.nanoTime() - inicio) / 1_000_000);
    }

    public float[] generarVectorPregunta(String pregunta) {
        if (pregunta == null || pregunta.isBlank()) {
            throw new IllegalArgumentException("La pregunta no puede estar vacía");
        }

        long inicio = System.nanoTime();

        float[] vector = cacheEmbeddingService.obtenerEmbedding(pregunta);

        log.info("Obtención del embedding de la pregunta: {} ms", (System.nanoTime() - inicio) / 1_000_000);

        return vector;
    }

    public List<ResultadoSemanticoDTO> buscar(String pregunta) {
        Ruta ruta = ConsultaRag.solicitaCasosExternos(pregunta) ? Ruta.CASOS_EXTERNOS : Ruta.GENERAL;
        return buscarPorRuta(pregunta, null, ruta);
    }

    public List<ResultadoSemanticoDTO> buscarGeneral(String pregunta) {
        return buscarPorRuta(pregunta, null, Ruta.GENERAL);
    }

    public List<ResultadoSemanticoDTO> buscarCombinado(String pregunta) {
        return buscarPorRuta(pregunta, null, Ruta.COMBINADA);
    }

    public List<ResultadoSemanticoDTO> buscar(String pregunta, String categoria) {
        if (categoria == null || categoria.isBlank()) return buscar(pregunta);
        if ("MTSamples".equalsIgnoreCase(categoria)) return buscarPorRuta(pregunta, null, Ruta.CASOS_EXTERNOS);
        return buscarPorRuta(pregunta, categoria, Ruta.GENERAL);
    }

    public List<ResultadoSemanticoDTO> buscarPorVector(float[] vectorPregunta, String categoria) {
        Ruta ruta = "MTSamples".equalsIgnoreCase(categoria) ? Ruta.CASOS_EXTERNOS : Ruta.GENERAL;
        return recuperar(vectorPregunta, categoria, null, ruta);
    }

    private List<ResultadoSemanticoDTO> buscarPorRuta(String pregunta, String categoria, Ruta ruta) {
        if (pregunta == null || pregunta.isBlank()) {
            throw new IllegalArgumentException("La pregunta no puede estar vacía");
        }

        if (!indicePreparado) inicializarIndice();

        if (ruta == Ruta.CASOS_EXTERNOS && !busquedaDatasetClinicoService.disponible()) {
            log.info("Ruta de recuperación: CASOS_EXTERNOS. Índice MTSamples no disponible");
            return List.of();
        }

        return recuperar(generarVectorPregunta(pregunta), categoria, pregunta, ruta);
    }

    private List<ResultadoSemanticoDTO> recuperar(float[] vectorPregunta, String categoria, String pregunta, Ruta ruta) {
        if (!embeddingService.esValido(vectorPregunta)) {
            throw new IllegalArgumentException("El vector de búsqueda no es válido");
        }

        if (!indicePreparado) inicializarIndice();

        long inicio = System.nanoTime();
        float[] vectorNormalizado = SimilitudCoseno.normalizar(vectorPregunta);
        String texto = pregunta == null ? "" : normalizar(pregunta);
        Set<String> terminos = extraerTerminos(texto);
        ConsultaRag.Tema tema = ruta == Ruta.COMBINADA ? null : ConsultaRag.temaUnico(pregunta);

        boolean seguimiento = texto.contains("seguimiento")
                || texto.contains("evolucion")
                || texto.contains("control")
                || texto.contains("comparacion");

        log.info("Ruta de recuperación: {} | Filtro temático: {}", ruta, tema == null ? "NINGUNO" : tema);
        log.info("Preparación de consulta vectorial y léxica: {} ms", (System.nanoTime() - inicio) / 1_000_000);

        List<ResultadoSemanticoDTO> resultados = new ArrayList<>();

        if (ruta != Ruta.CASOS_EXTERNOS) {
            resultados.addAll(buscarConocimientos(vectorNormalizado, categoria, terminos, seguimiento, tema));
        }

        if (ruta != Ruta.GENERAL) {
            resultados.addAll(busquedaDatasetClinicoService.buscarNormalizado(vectorNormalizado, tema));
        }

        log.info("Recuperación vectorial total: {} ms, {} resultados",
                (System.nanoTime() - inicio) / 1_000_000, resultados.size());

        return List.copyOf(resultados);
    }

    private List<ResultadoSemanticoDTO> buscarConocimientos(float[] vectorPregunta, String categoria,
                                                         Set<String> terminos, boolean seguimiento, ConsultaRag.Tema tema) {
        List<DocumentoIndexado> indice = documentosVectoriales;

        if (topK <= 0 || indice.isEmpty()) {
            return List.of();
        }

        long inicio = System.nanoTime();

        Comparator<Candidato> comparador = Comparator.comparingDouble(Candidato::relevancia)
                .thenComparing(Comparator.comparingInt(Candidato::orden).reversed());

        PriorityQueue<Candidato> mejores = new PriorityQueue<>(Math.min(topK, indice.size()), comparador);

        int comparados = 0;
        int coincidencias = 0;
        int descartadosTema = 0;

        for (int i = 0; i < indice.size(); i++) {
            DocumentoIndexado documento = indice.get(i);

            if (categoria != null && !documento.conocimiento().categoria().equalsIgnoreCase(categoria)) {
                continue;
            }

            if (tema != null && !documento.temas().contains(tema)) {
                descartadosTema++;
                continue;
            }

            double similitud = SimilitudCoseno.productoEscalar(vectorPregunta, documento.embedding());

            comparados++;

            if (similitud < similitudMinima) {
                continue;
            }

            coincidencias++;

            double relevancia = calcularRelevancia(documento, similitud, terminos, seguimiento);
            Candidato candidato = new Candidato(documento, similitud, relevancia, i);

            if (mejores.size() < topK) {
                mejores.offer(candidato);
            } else if (comparador.compare(candidato, mejores.peek()) > 0) {
                mejores.poll();
                mejores.offer(candidato);
            }
        }

        List<Candidato> seleccionados = mejores.stream().sorted(comparador.reversed()).toList();

        List<ResultadoSemanticoDTO> resultados = new ArrayList<>();

        for (Candidato candidato : seleccionados) {
            ConocimientoDTO conocimiento = candidato.documento().conocimiento();

            resultados.add(new ResultadoSemanticoDTO(
                    conocimiento.id(),
                    conocimiento.categoria(),
                    conocimiento.tema(),
                    conocimiento.contenido(),
                    candidato.similitud()
            ));
        }

        log.info("Búsqueda JSON: {} ms, {} comparados, {} descartados por tema, {} coincidencias, {} resultados",
                (System.nanoTime() - inicio) / 1_000_000, comparados, descartadosTema, coincidencias, resultados.size());

        seleccionados.forEach(candidato -> log.info(
                "Conocimiento recuperado: {} | Coseno: {} | Relevancia: {}",
                candidato.documento().conocimiento().id(),
                candidato.similitud(),
                candidato.relevancia()
        ));

        return List.copyOf(resultados);
    }

    private double calcularRelevancia(DocumentoIndexado documento, double similitud,
                                      Set<String> terminos, boolean seguimiento) {
        if (terminos.isEmpty()) return similitud;

        int coincidenciasTema = 0;
        int coincidenciasContenido = 0;

        for (String termino : terminos) {
            if (documento.terminosTema().contains(termino)) {
                coincidenciasTema++;
            }

            if (documento.terminosContenido().contains(termino)) {
                coincidenciasContenido++;
            }
        }

        double relevancia = similitud * 0.75
                + 0.15 * coincidenciasTema / terminos.size()
                + 0.10 * coincidenciasContenido / terminos.size();

        if (seguimiento && "seguimiento_evolutivo".equals(documento.conocimiento().categoria())
                && coincidenciasTema > 0) {
            relevancia += 0.08;
        }

        return relevancia;
    }

    private Set<String> obtenerTerminos(String texto) {
        if (texto == null || texto.isBlank()) return Set.of();

        return extraerTerminos(normalizar(texto));
    }

    private Set<String> extraerTerminos(String texto) {
        if (texto.isBlank()) return Set.of();

        Set<String> terminos = new HashSet<>();

        for (String palabra : SEPARADOR.split(texto)) {
            if (palabra.length() > 2 && !PALABRAS_COMUNES.contains(palabra)) {
                terminos.add(palabra);
            }
        }

        return Set.copyOf(terminos);
    }

    private String normalizar(String texto) {
        return ACENTOS.matcher(Normalizer.normalize(texto.toLowerCase(Locale.ROOT), Normalizer.Form.NFD)).replaceAll("");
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