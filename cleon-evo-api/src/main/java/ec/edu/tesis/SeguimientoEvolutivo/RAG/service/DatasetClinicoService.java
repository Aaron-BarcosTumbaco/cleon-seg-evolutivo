package ec.edu.tesis.SeguimientoEvolutivo.RAG.service;

import ec.edu.tesis.SeguimientoEvolutivo.RAG.model.FragmentoClinico;
import ec.edu.tesis.SeguimientoEvolutivo.RAG.repository.FragmentoClinicoRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

@Slf4j
@Service
@RequiredArgsConstructor
public class DatasetClinicoService {

    private final FragmentacionService fragmentacionService;
    private final EmbeddingService embeddingService;
    private final FragmentoClinicoRepository fragmentoClinicoRepository;
    private final BusquedaDatasetClinicoService busquedaDatasetClinicoService;

    @Value("${rag.dataset.archivo}")
    private Resource archivoDataset;

    @Value("${spring.ai.ollama.embedding.options.model}")
    private String modeloEmbedding;

    @Value("${rag.dataset.fragmento-palabras:300}")
    private int tamanoFragmento;

    @Value("${rag.dataset.solapamiento-palabras:40}")
    private int solapamiento;

    @Value("${rag.dataset.importacion.limite-maximo:100}")
    private int limiteMaximo;

    @Value("${rag.dataset.importacion.tamano-lote:32}")
    private int tamanoLote;

    private final AtomicBoolean importando = new AtomicBoolean(false);

    private record DocumentoClinico(String id, String titulo, String contenido, Set<String> categorias) {}

    private record DatasetProcesado(int registros, int vacios, int duplicados, Set<String> categorias, List<DocumentoClinico> documentos) {}

    private record FragmentoPendiente(String id, String documentoId, List<String> categorias, String titulo, int numeroFragmento, String contenido) {}

    public Map<String, Object> analizarDataset() {
        DatasetProcesado dataset = cargarDataset();

        long fragmentos = dataset.documentos().stream()
                .mapToLong(documento -> fragmentacionService.fragmentar(documento.contenido()).size())
                .sum();

        Map<String, Object> resultado = new LinkedHashMap<>();

        resultado.put("fuente", "MTSamples");
        resultado.put("idioma", "en");
        resultado.put("registrosOriginales", dataset.registros());
        resultado.put("registrosVacios", dataset.vacios());
        resultado.put("registrosDuplicados", dataset.duplicados());
        resultado.put("documentosUnicos", dataset.documentos().size());
        resultado.put("cantidadCategorias", dataset.categorias().size());
        resultado.put("fragmentosEstimados", fragmentos);
        resultado.put("categorias", dataset.categorias());

        return resultado;
    }

    public Map<String, Object> importarDataset(int limite) {
        if (limite < 1 || limite > limiteMaximo) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El límite debe estar entre 1 y " + limiteMaximo);
        }

        if (tamanoLote < 1 || tamanoLote > 128) {
            throw new IllegalStateException("El tamaño del lote debe estar entre 1 y 128");
        }

        if (!importando.compareAndSet(false, true)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Ya existe una importación en ejecución");
        }

        long inicio = System.nanoTime();

        int importados = 0;
        int omitidos = 0;
        int lotesProcesados = 0;

        try {
            DatasetProcesado dataset = cargarDataset();

            long totalFragmentos = dataset.documentos().stream()
                    .mapToLong(documento -> fragmentacionService.fragmentar(documento.contenido()).size())
                    .sum();

            log.info("Iniciando importación MTSamples. Límite: {}. Tamaño de lote: {}", limite, tamanoLote);

            Set<String> identificadoresExistentes = new HashSet<>();

            fragmentoClinicoRepository.findByModeloEmbedding(modeloEmbedding)
                    .stream()
                    .filter(fragmento -> "MTSamples".equals(fragmento.fuente()))
                    .filter(fragmento -> embeddingService.esValido(fragmento.embedding()))
                    .forEach(fragmento -> identificadoresExistentes.add(fragmento.id()));

            log.info("Fragmentos existentes: {}", identificadoresExistentes.size());

            List<FragmentoPendiente> pendientes = new ArrayList<>(tamanoLote);

            importacion:
            for (DocumentoClinico documento : dataset.documentos()) {
                List<String> fragmentos = fragmentacionService.fragmentar(documento.contenido());

                for (int i = 0; i < fragmentos.size(); i++) {
                    String contenido = fragmentos.get(i);
                    String fragmentoId = generarIdFragmento(documento, i + 1, contenido);

                    if (identificadoresExistentes.contains(fragmentoId)) {
                        omitidos++;
                        continue;
                    }

                    pendientes.add(new FragmentoPendiente(
                            fragmentoId,
                            documento.id(),
                            List.copyOf(documento.categorias()),
                            documento.titulo(),
                            i + 1,
                            contenido
                    ));

                    if (pendientes.size() >= tamanoLote || importados + pendientes.size() >= limite) {
                        importados += procesarLote(pendientes, identificadoresExistentes);
                        lotesProcesados++;

                        log.info("Progreso MTSamples: {}/{}. Lotes procesados: {}", importados, limite, lotesProcesados);

                        if (importados >= limite) {
                            break importacion;
                        }
                    }
                }
            }

            if (!pendientes.isEmpty()) {
                importados += procesarLote(pendientes, identificadoresExistentes);
                lotesProcesados++;
            }

            long almacenados = fragmentoClinicoRepository.countByModeloEmbedding(modeloEmbedding);

            busquedaDatasetClinicoService.cargarIndice();

            double duracionSegundos = (System.nanoTime() - inicio) / 1_000_000_000.0;
            double promedioMilisegundos = importados > 0 ? duracionSegundos * 1000 / importados : 0;
            double fragmentosPorSegundo = duracionSegundos > 0 ? importados / duracionSegundos : 0;

            Map<String, Object> resultado = new LinkedHashMap<>();

            resultado.put("fuente", "MTSamples");
            resultado.put("modeloEmbedding", modeloEmbedding);
            resultado.put("dimensiones", 1024);
            resultado.put("limiteSolicitado", limite);
            resultado.put("tamanoLote", tamanoLote);
            resultado.put("lotesProcesados", lotesProcesados);
            resultado.put("fragmentosImportados", importados);
            resultado.put("fragmentosOmitidos", omitidos);
            resultado.put("fragmentosEstimados", totalFragmentos);
            resultado.put("fragmentosAlmacenados", almacenados);
            resultado.put("duracionSegundos", duracionSegundos);
            resultado.put("promedioMilisegundosPorFragmento", promedioMilisegundos);
            resultado.put("fragmentosPorSegundo", fragmentosPorSegundo);

            log.info("Importación finalizada. Importados: {}. Omitidos: {}. Lotes: {}. Duración: {} segundos", importados, omitidos, lotesProcesados, duracionSegundos);

            return resultado;

        } finally {
            importando.set(false);
        }
    }

    private int procesarLote(List<FragmentoPendiente> pendientes, Set<String> identificadoresExistentes) {
        if (pendientes.isEmpty()) {
            return 0;
        }

        long inicio = System.nanoTime();

        List<String> textos = pendientes.stream()
                .map(FragmentoPendiente::contenido)
                .toList();

        List<float[]> embeddings = embeddingService.generarEmbeddings(textos);

        long tiempoEmbedding = (System.nanoTime() - inicio) / 1_000_000;

        List<FragmentoClinico> fragmentos = new ArrayList<>(pendientes.size());

        for (int i = 0; i < pendientes.size(); i++) {
            FragmentoPendiente pendiente = pendientes.get(i);

            fragmentos.add(new FragmentoClinico(
                    pendiente.id(),
                    pendiente.documentoId(),
                    "MTSamples",
                    pendiente.categorias(),
                    pendiente.titulo(),
                    "en",
                    pendiente.numeroFragmento(),
                    pendiente.contenido(),
                    modeloEmbedding,
                    embeddings.get(i)
            ));
        }

        long inicioPersistencia = System.nanoTime();

        fragmentoClinicoRepository.saveAll(fragmentos);

        long tiempoPersistencia = (System.nanoTime() - inicioPersistencia) / 1_000_000;

        fragmentos.forEach(fragmento -> identificadoresExistentes.add(fragmento.id()));

        int cantidad = fragmentos.size();

        pendientes.clear();

        long tiempoTotal = (System.nanoTime() - inicio) / 1_000_000;

        log.info("Lote almacenado. Fragmentos: {}. Embeddings: {} ms. MongoDB: {} ms. Total: {} ms", cantidad, tiempoEmbedding, tiempoPersistencia, tiempoTotal);

        return cantidad;
    }

    public boolean estaImportando() {
        return importando.get();
    }

    private DatasetProcesado cargarDataset() {
        int registros = 0;
        int vacios = 0;
        int duplicados = 0;

        Map<String, DocumentoClinico> documentos = new LinkedHashMap<>();
        Set<String> categorias = new LinkedHashSet<>();

        CSVFormat formato = CSVFormat.DEFAULT.builder()
                .setHeader()
                .setSkipHeaderRecord(true)
                .setAllowMissingColumnNames(true)
                .get();

        try (
                InputStreamReader reader = new InputStreamReader(archivoDataset.getInputStream(), StandardCharsets.UTF_8);
                CSVParser parser = formato.parse(reader)
        ) {
            for (CSVRecord registro : parser) {
                registros++;

                String contenido = registro.get("transcription").trim();
                String categoria = registro.get("medical_specialty").trim();
                String titulo = registro.get("sample_name").trim();

                if (contenido.isBlank()) {
                    vacios++;
                    continue;
                }

                if (!categoria.isBlank()) {
                    categorias.add(categoria);
                }

                DocumentoClinico documento = documentos.get(contenido);

                if (documento != null) {
                    duplicados++;

                    if (!categoria.isBlank()) {
                        documento.categorias().add(categoria);
                    }

                    continue;
                }

                Set<String> categoriasDocumento = new LinkedHashSet<>();

                if (!categoria.isBlank()) {
                    categoriasDocumento.add(categoria);
                }

                documento = new DocumentoClinico(
                        "MT-" + generarHash(contenido),
                        titulo,
                        contenido,
                        categoriasDocumento
                );

                documentos.put(contenido, documento);
            }

        } catch (Exception ex) {
            throw new IllegalStateException("No se pudo leer el dataset MTSamples", ex);
        }

        return new DatasetProcesado(registros, vacios, duplicados, categorias, List.copyOf(documentos.values()));
    }

    private String generarIdFragmento(DocumentoClinico documento, int numero, String contenido) {
        String identificador = documento.id()
                + "|" + modeloEmbedding
                + "|" + tamanoFragmento
                + "|" + solapamiento
                + "|" + numero
                + "|" + contenido;

        return "MTF-" + generarHash(identificador);
    }

    private String generarHash(String texto) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(texto.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);

        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("No se pudo generar el identificador", ex);
        }
    }
}