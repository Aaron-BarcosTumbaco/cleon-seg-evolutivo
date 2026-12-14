package ec.edu.tesis.SeguimientoEvolutivo.RAG.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(
        name = "rag.dataset.importacion.automatica",
        havingValue = "true"
)
public class ImportacionDatasetRunner implements ApplicationRunner {

    private final DatasetClinicoService datasetClinicoService;

    @Value("${rag.dataset.importacion.limite-maximo:100}")
    private int limiteMaximo;

    @Override
    public void run(ApplicationArguments args) {
        log.info("Iniciando importación automática de MTSamples");

        Map<String, Object> resultado =
                datasetClinicoService.importarDataset(limiteMaximo);

        log.info("Fragmentos importados: {}",
                resultado.get("fragmentosImportados"));

        log.info("Fragmentos omitidos: {}",
                resultado.get("fragmentosOmitidos"));

        log.info("Fragmentos almacenados: {}",
                resultado.get("fragmentosAlmacenados"));

        log.info("Fragmentos estimados: {}",
                resultado.get("fragmentosEstimados"));

        log.info("Duración de la importación: {} segundos",
                resultado.get("duracionSegundos"));

        log.info("Importación automática finalizada");
    }
}