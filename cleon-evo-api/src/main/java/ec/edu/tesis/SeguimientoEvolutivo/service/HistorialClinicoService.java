package ec.edu.tesis.SeguimientoEvolutivo.service;

import tools.jackson.databind.JsonNode;
import ec.edu.tesis.SeguimientoEvolutivo.client.SGHospitalizacionClient;
import ec.edu.tesis.SeguimientoEvolutivo.dto.HistorialClinicoDTO;
import jakarta.annotation.PreDestroy;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@Slf4j
@Service
@RequiredArgsConstructor
public class HistorialClinicoService {

    private final SGHospitalizacionClient hospitalizacionClient;

    private final ExecutorService executor = Executors.newFixedThreadPool(4);

    public HistorialClinicoDTO consultarPorCedula(
            String cedula, HttpServletRequest request) {

        long inicio = System.nanoTime();

        String token = hospitalizacionClient.extraerToken(request);

        CompletableFuture<JsonNode> historiaClinica =
                CompletableFuture.supplyAsync(
                        () -> hospitalizacionClient.obtenerHistoriaClinica(cedula, token),
                        executor
                );

        CompletableFuture<JsonNode> hospitalizaciones =
                CompletableFuture.supplyAsync(
                        () -> hospitalizacionClient.obtenerHospitalizaciones(cedula, token),
                        executor
                );

        CompletableFuture<JsonNode> anamnesis =
                CompletableFuture.supplyAsync(
                        () -> hospitalizacionClient.obtenerAnamnesis(cedula, token),
                        executor
                );

        CompletableFuture<JsonNode> examenesFisicos =
                CompletableFuture.supplyAsync(
                        () -> hospitalizacionClient.obtenerExamenesFisicos(cedula, token),
                        executor
                );

        try {
            CompletableFuture.allOf(
                    historiaClinica,
                    hospitalizaciones,
                    anamnesis,
                    examenesFisicos
            ).join();

            return new HistorialClinicoDTO(
                    cedula,
                    historiaClinica.join(),
                    hospitalizaciones.join(),
                    anamnesis.join(),
                    examenesFisicos.join()
            );

        } catch (CompletionException ex) {
            if (ex.getCause() instanceof RuntimeException causa) {
                throw causa;
            }

            throw ex;

        } finally {
            log.info("Consulta paralela del historial: {} ms",
                    (System.nanoTime() - inicio) / 1_000_000);
        }
    }

    @PreDestroy
    public void cerrarExecutor() {
        executor.shutdown();
    }
}