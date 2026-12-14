package ec.edu.tesis.SeguimientoEvolutivo.RAG.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import ec.edu.tesis.SeguimientoEvolutivo.RAG.dto.ConocimientoDTO;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Slf4j
@Service
public class BaseConocimientoService {

    @Value("${rag.base-conocimiento}")
    private Resource archivoConocimiento;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private List<ConocimientoDTO> conocimientos = List.of();

    @PostConstruct
    public void cargarBaseConocimiento() {
        try (InputStream inputStream = archivoConocimiento.getInputStream()) {

            List<ConocimientoDTO> registros = objectMapper.readValue(
                    inputStream,
                    new TypeReference<List<ConocimientoDTO>>() {}
            );

            validarConocimientos(registros);

            conocimientos = List.copyOf(registros);

            log.info("Base de conocimiento cargada correctamente: {} registros", conocimientos.size());

        } catch (Exception ex) {
            throw new IllegalStateException("No se pudo cargar la base de conocimiento", ex);
        }
    }

    public List<ConocimientoDTO> obtenerConocimientos() {
        return conocimientos;
    }

    public int obtenerCantidad() {
        return conocimientos.size();
    }

    private void validarConocimientos(List<ConocimientoDTO> registros) {
        if (registros == null || registros.isEmpty()) {
            throw new IllegalStateException("La base de conocimiento está vacía");
        }

        Set<String> identificadores = new HashSet<>();

        for (ConocimientoDTO registro : registros) {
            if (registro == null || esVacio(registro.id()) || esVacio(registro.categoria())
                    || esVacio(registro.tema()) || esVacio(registro.contenido())) {
                throw new IllegalStateException("Existe un conocimiento con campos incompletos");
            }

            if (!identificadores.add(registro.id())) {
                throw new IllegalStateException("Identificador de conocimiento duplicado: " + registro.id());
            }
        }
    }

    private boolean esVacio(String valor) {
        return valor == null || valor.isBlank();
    }
}