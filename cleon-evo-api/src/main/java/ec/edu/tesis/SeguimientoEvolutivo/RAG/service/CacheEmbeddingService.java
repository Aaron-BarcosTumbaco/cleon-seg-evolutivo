package ec.edu.tesis.SeguimientoEvolutivo.RAG.service;

import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
public class CacheEmbeddingService {

    private final EmbeddingService embeddingService;

    @Value("${spring.ai.ollama.embedding.options.model}")
    private String modeloEmbedding;

    @Value("${rag.cache.embeddings.habilitada:true}")
    private boolean habilitada;

    @Value("${rag.cache.embeddings.capacidad:500}")
    private int capacidad;

    @Value("${rag.cache.embeddings.expiracion-minutos:30}")
    private long expiracionMinutos;

    private final Map<String, EntradaCache> cache = new LinkedHashMap<>(16, 0.75f, true);

    private static final Set<String> CONSULTAS_AUTORIZADAS = Set.of(
            "¿Qué aspectos generales deben considerarse en el seguimiento de un paciente con antecedentes de hipertensión arterial?",
            "¿Qué aspectos deben considerarse al comparar los tratamientos antihipertensivos registrados?",
            "¿Cómo se debe evaluar la evolución de la temperatura corporal registrada?",
            "¿Qué importancia tienen los antecedentes familiares de hipertensión arterial?"
    );

    private record EntradaCache(float[] embedding, long creacion) {}

    @PostConstruct
    public void inicializar() {
        if (capacidad <= 0 || expiracionMinutos <= 0) {
            throw new IllegalArgumentException("La configuración de la caché de embeddings no es válida");
        }

        log.info("Caché de embeddings: habilitada={}, capacidad={}, expiración={} minutos",
                habilitada, capacidad, expiracionMinutos);
    }

    public float[] obtenerEmbedding(String pregunta) {
        if (pregunta == null || pregunta.isBlank()) {
            throw new IllegalArgumentException("La pregunta no puede estar vacía");
        }

        String consulta = pregunta.trim();

        if (!habilitada || !CONSULTAS_AUTORIZADAS.contains(consulta)) {
            log.info("Caché de embeddings: BYPASS");
            return embeddingService.generarEmbedding(consulta);
        }

        String clave = modeloEmbedding + "|" + consulta;
        float[] almacenado = recuperar(clave);

        if (almacenado != null) {
            log.info("Caché de embeddings: HIT");
            return almacenado;
        }

        log.info("Caché de embeddings: MISS");

        float[] embedding = embeddingService.generarEmbedding(consulta);

        almacenar(clave, embedding);

        return embedding;
    }

    private synchronized float[] recuperar(String clave) {
        eliminarExpirados();

        EntradaCache entrada = cache.get(clave);

        return entrada == null ? null : entrada.embedding().clone();
    }

    private synchronized void almacenar(String clave, float[] embedding) {
        embeddingService.validarEmbedding(embedding);
        eliminarExpirados();

        cache.put(clave, new EntradaCache(embedding.clone(), System.nanoTime()));

        while (cache.size() > capacidad) {
            String menosUtilizado = cache.keySet().iterator().next();
            cache.remove(menosUtilizado);
        }

        log.info("Embeddings almacenados en caché: {}", cache.size());
    }

    private void eliminarExpirados() {
        long ahora = System.nanoTime();
        long duracion = Duration.ofMinutes(expiracionMinutos).toNanos();

        cache.entrySet().removeIf(entrada -> ahora - entrada.getValue().creacion() >= duracion);
    }

    public synchronized int obtenerCantidad() {
        eliminarExpirados();
        return cache.size();
    }

    public synchronized void limpiar() {
        cache.clear();
        log.info("Caché de embeddings limpiada");
    }
}