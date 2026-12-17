package ec.edu.tesis.SeguimientoEvolutivo.RAG.service;

import ec.edu.tesis.SeguimientoEvolutivo.RAG.dto.ChatRespuestaDTO;
import ec.edu.tesis.SeguimientoEvolutivo.RAG.dto.ResultadoSemanticoDTO;
import ec.edu.tesis.SeguimientoEvolutivo.RAG.util.ConsultaRag;
import ec.edu.tesis.SeguimientoEvolutivo.dto.HistorialClinicoDTO;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.List;
import java.util.StringJoiner;

@Slf4j
@Service
@RequiredArgsConstructor
public class ChatbotService {

    private final ContextoPacienteService contextoPacienteService;
    private final BusquedaSemanticaService busquedaSemanticaService;
    private final GeneracionRespuestaService generacionRespuestaService;
    private final SeleccionContextoClinicoService seleccionContextoClinicoService;
    private final RespuestaClinicaService respuestaClinicaService;

    private static final int LIMITE_CONTEXTO = 20000;
    private static final int LIMITE_CONOCIMIENTO = 1600;
    private static final int MAX_CONOCIMIENTOS = 2;

    public ChatRespuestaDTO consultar(String contextoId, String pregunta, String medico, HttpServletRequest request) {
        long inicioTotal = System.nanoTime();

        try {
            long inicio = System.nanoTime();

            HistorialClinicoDTO historial = contextoPacienteService.obtenerHistorial(contextoId, medico, request);
            registrarTiempo("Obtención del historial", inicio);

            if (ConsultaRag.solicitaCasosExternos(pregunta)) {
                log.info("Modo de respuesta: CASOS_EXTERNOS RESERVADOS PARA EVALUACIÓN TÉCNICA");

                return new ChatRespuestaDTO(pregunta,
                        "Los casos de MTSamples están disponibles para evaluación técnica de recuperación. "
                                + "Su contenido no se utiliza en respuestas sobre el paciente hasta completar la revisión de privacidad y pertinencia.",
                        List.of(), List.of());
            }

            var tipoDirecto = respuestaClinicaService.clasificar(pregunta);

            if (tipoDirecto != RespuestaClinicaService.Tipo.ABIERTA) {
                inicio = System.nanoTime();
                var registros = respuestaClinicaService.obtenerRegistros(historial);
                var resultado = respuestaClinicaService.responder(tipoDirecto, registros);

                log.info("Modo de respuesta: ESTRUCTURADO");
                log.info("Tipo de consulta: {}", tipoDirecto);
                registrarTiempo("Respuesta clínica estructurada", inicio);

                return new ChatRespuestaDTO(pregunta, resultado.respuesta(), resultado.fuentes(), List.of());
            }

            var contexto = seleccionContextoClinicoService.seleccionar(pregunta, historial);

            if (contexto.tipo() == SeleccionContextoClinicoService.TipoConsulta.SEGUIMIENTO_CARDIOVASCULAR) {
                return responderCardiovascular(pregunta, respuestaClinicaService.obtenerRegistros(historial));
            }

            log.info("Modo de respuesta: RAG GENERATIVO");

            List<ResultadoSemanticoDTO> conocimientos = List.of();

            if (contexto.requiereConocimiento()) {
                inicio = System.nanoTime();
                conocimientos = seleccionarConocimientos(busquedaSemanticaService.buscarGeneral(pregunta));
                registrarTiempo("Recuperación semántica", inicio);
            }

            String conocimiento = construirConocimiento(conocimientos);

            if (pregunta.length() + contexto.contenido().length() + conocimiento.length() > LIMITE_CONTEXTO) {
                throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, "El historial supera el tamaño de contexto permitido");
            }

            log.info("Contexto clínico: {} caracteres", contexto.contenido().length());
            log.info("Contexto de conocimiento: {} caracteres", conocimiento.length());
            log.info("Conocimientos seleccionados: {}", conocimientos.size());

            inicio = System.nanoTime();

            String respuesta = generacionRespuestaService.generarRespuesta(pregunta, contexto.contenido(), conocimiento, contexto.tipo());

            registrarTiempo("Servicio generativo", inicio);

            return new ChatRespuestaDTO(pregunta, respuesta, contexto.fuentes(), conocimientos);

        } catch (ResourceAccessException ex) {
            log.warn("No se pudo establecer comunicación con un servicio requerido");

            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Un servicio requerido por el chatbot no está disponible");
        } finally {
            registrarTiempo("Tiempo total del chatbot", inicioTotal);
        }
    }

    private ChatRespuestaDTO responderCardiovascular(String pregunta, List<RespuestaClinicaService.Registro> registros) {
        log.info("Modo de respuesta: HÍBRIDO ESTRUCTURADO + RAG");

        long inicio = System.nanoTime();

        var datosClinicos = respuestaClinicaService.construirSeguimientoCardiovascular(registros);

        registrarTiempo("Construcción cardiovascular estructurada", inicio);

        List<ResultadoSemanticoDTO> conocimientos = List.of();
        String complemento;

        try {
            inicio = System.nanoTime();

            conocimientos = seleccionarConocimientos(busquedaSemanticaService.buscarGeneral(pregunta));

            registrarTiempo("Recuperación semántica", inicio);

            String conocimiento = construirConocimiento(conocimientos);

            log.info("Contexto clínico enviado al modelo: 0 caracteres");
            log.info("Contexto de conocimiento: {} caracteres", conocimiento.length());
            log.info("Fuentes clínicas: {}", datosClinicos.fuentes().size());
            log.info("Conocimientos seleccionados: {}", conocimientos.size());

            if (conocimiento.isBlank()) {
                complemento = "No se recuperó conocimiento complementario pertinente.";
            } else {
                inicio = System.nanoTime();
                complemento = generacionRespuestaService.generarComplemento(pregunta, conocimiento);
                registrarTiempo("Generación complementaria", inicio);
            }

        } catch (RuntimeException ex) {
            log.warn("No se pudo generar el complemento: {}", ex.getClass().getSimpleName());

            complemento = "El conocimiento complementario no está disponible en este momento. Los datos clínicos anteriores se conservan.";
        }

        String respuesta = datosClinicos.respuesta() + "\n\n### Aspectos generales de seguimiento\n\n" + complemento;

        return new ChatRespuestaDTO(pregunta, respuesta, datosClinicos.fuentes(), conocimientos);
    }

    private List<ResultadoSemanticoDTO> seleccionarConocimientos(List<ResultadoSemanticoDTO> recuperados) {
        List<ResultadoSemanticoDTO> seleccionados = new ArrayList<>();
        int longitud = 0;

        for (ResultadoSemanticoDTO conocimiento : recuperados) {
            if ("MTSamples".equalsIgnoreCase(conocimiento.categoria())) continue;
            if (seleccionados.size() >= MAX_CONOCIMIENTOS) break;

            int caracteres = representarConocimiento(conocimiento).length() + 1;

            if (longitud + caracteres > LIMITE_CONOCIMIENTO) continue;

            seleccionados.add(conocimiento);
            longitud += caracteres;
        }

        return List.copyOf(seleccionados);
    }

    private String construirConocimiento(List<ResultadoSemanticoDTO> conocimientos) {
        StringJoiner apoyo = new StringJoiner("\n");
        conocimientos.forEach(c -> apoyo.add(representarConocimiento(c)));
        return apoyo.toString();
    }

    private String representarConocimiento(ResultadoSemanticoDTO conocimiento) {
        return "%s | %s | %s | %s".formatted("Conocimiento general", conocimiento.id(), conocimiento.tema(), conocimiento.contenido());
    }

    private void registrarTiempo(String etapa, long inicio) {
        log.info("{}: {} ms", etapa, (System.nanoTime() - inicio) / 1_000_000);
    }
}
