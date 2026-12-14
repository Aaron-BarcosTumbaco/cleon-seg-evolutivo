package ec.edu.tesis.SeguimientoEvolutivo.controller;

import ec.edu.tesis.SeguimientoEvolutivo.dto.HistorialClinicoDTO;
import ec.edu.tesis.SeguimientoEvolutivo.service.HistorialClinicoService;
import jakarta.servlet.http.HttpServletRequest;
// import jakarta.validation.constraints.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/seguimiento-evolutivo")
@RequiredArgsConstructor
@Validated
public class HistorialClinicoController {

    private final HistorialClinicoService historialClinicoService;

    @GetMapping("/paciente/cedula/{cedula}")
    public ResponseEntity<HistorialClinicoDTO> consultarPorCedula(
            @PathVariable
            // @Pattern(
            //         regexp = "\\d{10}",
            //         message = "La cédula debe contener 10 dígitos"
            // )
            String cedula, HttpServletRequest request) {

                System.out.println(">>> ENTRÓ AL CONTROLADOR DE HISTORIAL CLÍNICO");

        HistorialClinicoDTO historial = 
            historialClinicoService.consultarPorCedula(cedula, request);

        return ResponseEntity.ok(historial);
    }
}