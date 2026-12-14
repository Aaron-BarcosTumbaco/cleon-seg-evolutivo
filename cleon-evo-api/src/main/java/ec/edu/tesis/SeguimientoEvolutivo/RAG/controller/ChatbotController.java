package ec.edu.tesis.SeguimientoEvolutivo.RAG.controller;

import ec.edu.tesis.SeguimientoEvolutivo.RAG.dto.ChatPreguntaDTO;
import ec.edu.tesis.SeguimientoEvolutivo.RAG.dto.ChatRespuestaDTO;
import ec.edu.tesis.SeguimientoEvolutivo.RAG.service.ChatbotService;
import ec.edu.tesis.SeguimientoEvolutivo.RAG.service.ContextoPacienteService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/seguimiento-evolutivo/chatbot")
@RequiredArgsConstructor
@Validated
public class ChatbotController {

    private final ContextoPacienteService contextoPacienteService;
    private final ChatbotService chatbotService;

    @PostMapping("/contexto/{cedula}")
    public ResponseEntity<Map<String, String>> crearContexto(
            @PathVariable @Pattern(regexp = "\\d{10}") String cedula,
            Authentication authentication,
            HttpServletRequest request) {

        String contextoId = contextoPacienteService.crearContexto(authentication.getName(), cedula, request);

        return ResponseEntity.ok(Map.of("contextoId", contextoId));
    }

    @PostMapping("/consultar")
    public ResponseEntity<ChatRespuestaDTO> consultar(
            @Valid @RequestBody ChatPreguntaDTO consulta,
            Authentication authentication,
            HttpServletRequest request) {

        ChatRespuestaDTO respuesta = chatbotService.consultar(
                consulta.contextoId(), consulta.pregunta(), authentication.getName(), request
        );

        return ResponseEntity.ok(respuesta);
    }
}