package ec.edu.tesis.SeguimientoEvolutivo.RAG.controller;

import ec.edu.tesis.SeguimientoEvolutivo.RAG.repository.FragmentoClinicoRepository;
import ec.edu.tesis.SeguimientoEvolutivo.RAG.service.DatasetClinicoService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/seguimiento-evolutivo/dataset")
public class DatasetClinicoController {

    private final DatasetClinicoService datasetClinicoService;
    private final FragmentoClinicoRepository fragmentoClinicoRepository;
    private final MongoTemplate mongoTemplate;

    @Value("${rag.dataset.importacion.habilitada:false}")
    private boolean importacionHabilitada;

    @Value("${rag.dataset.importacion.clave:}")
    private String claveImportacion;

    @Value("${spring.ai.ollama.embedding.options.model}")
    private String modeloEmbedding;

    @GetMapping("/analizar")
    public Map<String, Object> analizar() {
        return datasetClinicoService.analizarDataset();
    }

    @GetMapping("/estado")
    public Map<String, Object> estado() {
        mongoTemplate.executeCommand("{ ping: 1 }");

        Map<String, Object> resultado = new LinkedHashMap<>();

        resultado.put("fuente", "MTSamples");
        resultado.put("mongoDB", "Conectado");
        resultado.put("baseDatos", mongoTemplate.getDb().getName());
        resultado.put("modeloEmbedding", modeloEmbedding);
        resultado.put("importacionHabilitada", importacionHabilitada);
        resultado.put("importando", datasetClinicoService.estaImportando());
        resultado.put(
                "fragmentosAlmacenados",
                fragmentoClinicoRepository.countByModeloEmbedding(modeloEmbedding)
        );

        return resultado;
    }

    @PostMapping("/importar")
    public Map<String, Object> importar(
            @RequestParam(defaultValue = "10") int limite,
            @RequestHeader(value = "X-Dataset-Key", required = false) String clave
    ) {
        if (!importacionHabilitada || claveImportacion.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "La importación del dataset está deshabilitada"
            );
        }

        if (clave == null || !MessageDigest.isEqual(
                clave.getBytes(StandardCharsets.UTF_8),
                claveImportacion.getBytes(StandardCharsets.UTF_8)
        )) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Clave de importación inválida"
            );
        }

        return datasetClinicoService.importarDataset(limite);
    }
}