package ec.edu.tesis.SeguimientoEvolutivo.RAG.controller;

import ec.edu.tesis.SeguimientoEvolutivo.RAG.dto.ConsultaSemanticaDTO;
import ec.edu.tesis.SeguimientoEvolutivo.RAG.dto.ResultadoSemanticoDTO;
import ec.edu.tesis.SeguimientoEvolutivo.RAG.service.BaseConocimientoService;
import ec.edu.tesis.SeguimientoEvolutivo.RAG.service.BusquedaSemanticaService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/seguimiento-evolutivo/conocimiento")
@RequiredArgsConstructor
public class ConocimientoController {

    private final BaseConocimientoService baseConocimientoService;
    private final BusquedaSemanticaService busquedaSemanticaService;

    @GetMapping("/estado")
    public ResponseEntity<Map<String, Object>> obtenerEstado() {
        return ResponseEntity.ok(Map.of(
                "conocimientosCargados", baseConocimientoService.obtenerCantidad(),
                "documentosVectorizados", busquedaSemanticaService.obtenerCantidadVectorizada()
        ));
    }

    @PostMapping("/buscar")
    public ResponseEntity<List<ResultadoSemanticoDTO>> buscar(
            @Valid @RequestBody ConsultaSemanticaDTO consulta) {

        List<ResultadoSemanticoDTO> resultados = busquedaSemanticaService.buscar(consulta.pregunta());

        return ResponseEntity.ok(resultados);
    }
}