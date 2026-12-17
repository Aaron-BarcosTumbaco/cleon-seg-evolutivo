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
import tools.jackson.databind.JsonNode;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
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

    private record CampoRevision(String nombre, String etiqueta) {}

    private static final List<CampoRevision> MEDICIONES = List.of(
            new CampoRevision("temperatura", "Temperatura"),
            new CampoRevision("presionArterial", "Presión arterial"),
            new CampoRevision("pulso", "Pulso"),
            new CampoRevision("frecuenciaRespiratoria", "Frecuencia respiratoria"),
            new CampoRevision("pulsioximetria", "Pulsioximetría"),
            new CampoRevision("peso", "Peso"),
            new CampoRevision("talla", "Talla"),
            new CampoRevision("imc", "IMC")
    );

    private static final List<CampoRevision> CAMPOS_HOSPITALARIOS = List.of(
            new CampoRevision("motivoIngreso", "Motivo de ingreso"),
            new CampoRevision("motivoHospitalizacion", "Motivo de hospitalización"),
            new CampoRevision("diagnosticoPrincipal", "Diagnóstico principal"),
            new CampoRevision("diagnostico", "Diagnóstico registrado"),
            new CampoRevision("diagnosticos", "Diagnósticos registrados"),
            new CampoRevision("diagnosticoIngreso", "Diagnóstico de ingreso"),
            new CampoRevision("diagnosticoEgreso", "Diagnóstico de egreso"),
            new CampoRevision("tratamiento", "Tratamiento registrado"),
            new CampoRevision("evolucion", "Evolución registrada"),
            new CampoRevision("observaciones", "Observaciones"),
            new CampoRevision("estado", "Estado"),
            new CampoRevision("fechaEgreso", "Fecha de egreso"),
            new CampoRevision("fechaAlta", "Fecha de alta")
    );

    private static final List<String> TERMINOS_DIGESTIVOS = List.of(
            "digestiv", "gastro", "gastritis", "abdominal",
            "abdomen", "epigastr", "fosa iliaca", "nause",
            "vomit", "diarre", "apendic", "intestinal",
            "estrenimiento", "deposicion", "dispepsia",
            "reflujo"
    );

    private static final Set<String> CAMPOS_IDENTIFICADORES = Set.of(
            "id", "_id", "cedula", "identificacion", "idPaciente",
            "pacienteId", "idMedico", "medicoId"
    );

    public ChatRespuestaDTO consultar(
            String contextoId,
            String pregunta,
            String medico,
            HttpServletRequest request) {

        long inicioTotal = System.nanoTime();

        try {

            long inicio = System.nanoTime();

            HistorialClinicoDTO historial =
                    contextoPacienteService.obtenerHistorial(
                            contextoId, medico, request
                    );

            registrarTiempo("Obtención del historial", inicio);

            if (ConsultaRag.solicitaCasosExternos(pregunta)) {
                return responderCasosExternos(pregunta);
            }

            var registros =
                    respuestaClinicaService.obtenerRegistros(historial);

            String consulta = normalizar(pregunta);

            var tipoDirecto =
                    respuestaClinicaService.clasificar(pregunta);

            if (tipoDirecto != RespuestaClinicaService.Tipo.ABIERTA) {

                return responderEstructurado(
                        pregunta, tipoDirecto, registros
                );
            }

            if (esRelacionCardiovascular(consulta)) {

                return responderRelacionCardiovascular(
                        pregunta, registros
                );
            }

            if (esRevisionGeneral(consulta)) {

                return responderDisponibilidad(
                        pregunta, registros
                );
            }

            if (esConsultaHospitalariaDocumental(consulta)) {

                return responderHospitalizaciones(
                        pregunta, consulta, registros
                );
            }

            if (esSeguimientoCardiovascular(consulta)) {

                return responderCardiovascular(
                        pregunta, registros
                );
            }

            if (solicitaConocimientoGeneral(consulta)
                    && !haceReferenciaAlPaciente(consulta)) {

                return responderConocimientoGeneral(pregunta);
            }

            var contexto =
                    seleccionContextoClinicoService.seleccionar(
                            pregunta, historial
                    );

            if (contexto.tipo() ==
                    SeleccionContextoClinicoService.TipoConsulta
                            .SEGUIMIENTO_CARDIOVASCULAR) {

                return responderCardiovascular(
                        pregunta, registros
                );
            }

            return responderGenerativo(
                    pregunta, consulta, contexto
            );

        } catch (ResourceAccessException ex) {

            log.warn(
                    "No se pudo establecer comunicación con un servicio requerido"
            );

            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Un servicio requerido por el chatbot no está disponible"
            );

        } finally {

            registrarTiempo("Tiempo total del chatbot", inicioTotal);
        }
    }

    private ChatRespuestaDTO responderEstructurado(
            String pregunta,
            RespuestaClinicaService.Tipo tipo,
            List<RespuestaClinicaService.Registro> registros) {

        long inicio = System.nanoTime();

        log.info("Modo de respuesta: ESTRUCTURADO");
        log.info("Tipo de consulta: {}", tipo);

        var resultado = respuestaClinicaService.responder(
                tipo, registros
        );

        registrarTiempo("Respuesta clínica estructurada", inicio);

        return new ChatRespuestaDTO(
                pregunta,
                resultado.respuesta(),
                resultado.fuentes(),
                List.of()
        );
    }

    private ChatRespuestaDTO responderGenerativo(
            String pregunta,
            String consulta,
            SeleccionContextoClinicoService.ContextoSeleccionado contexto) {

        log.info("Modo de respuesta: RAG GENERATIVO");

        List<ResultadoSemanticoDTO> conocimientos = List.of();

        if (contexto.requiereConocimiento()
                && solicitaConocimientoGeneral(consulta)) {

            conocimientos = recuperarConocimiento(pregunta);

        } else {

            log.info(
                    "Recuperación complementaria omitida: consulta documental"
            );
        }

        String conocimiento = construirConocimiento(conocimientos);

        validarContexto(
                pregunta,
                contexto.contenido(),
                conocimiento
        );

        log.info("Contexto clínico: {} caracteres",
                contexto.contenido().length());

        log.info("Contexto de conocimiento: {} caracteres",
                conocimiento.length());

        log.info("Conocimientos seleccionados: {}",
                conocimientos.size());

        long inicio = System.nanoTime();

        String respuesta =
                generacionRespuestaService.generarRespuesta(
                        pregunta,
                        contexto.contenido(),
                        conocimiento,
                        contexto.tipo()
                );

        registrarTiempo("Servicio generativo", inicio);

        return new ChatRespuestaDTO(
                pregunta,
                respuesta,
                contexto.fuentes(),
                conocimientos
        );
    }

    private ChatRespuestaDTO responderConocimientoGeneral(
            String pregunta) {

        log.info("Modo de respuesta: CONOCIMIENTO GENERAL");

        List<ResultadoSemanticoDTO> conocimientos =
                recuperarConocimiento(pregunta);

        String respuesta =
                construirComplementoDocumental(conocimientos);

        return new ChatRespuestaDTO(
                pregunta,
                respuesta,
                List.of(),
                conocimientos
        );
    }

    private ChatRespuestaDTO responderCardiovascular(
            String pregunta,
            List<RespuestaClinicaService.Registro> registros) {

        log.info("Modo de respuesta: ESTRUCTURADO + RAG DOCUMENTAL");

        long inicio = System.nanoTime();

        var datosClinicos =
                respuestaClinicaService.construirSeguimientoCardiovascular(
                        registros
                );

        registrarTiempo(
                "Construcción cardiovascular estructurada",
                inicio
        );

        List<ResultadoSemanticoDTO> conocimientos = List.of();

        String complemento;

        try {

            conocimientos = recuperarConocimiento(pregunta);

            complemento =
                    construirComplementoDocumental(conocimientos);

            log.info(
                    "Generación LLM omitida: complemento documental"
            );

        } catch (RuntimeException ex) {

            log.warn("Conocimiento complementario no disponible: {}",
                    ex.getClass().getSimpleName());

            complemento = "El conocimiento complementario no está "
                    + "disponible en este momento. "
                    + "Los datos clínicos anteriores se conservan.";
        }

        String respuesta = datosClinicos.respuesta()
                + "\n\n### Información complementaria de seguimiento\n\n"
                + complemento;

        return new ChatRespuestaDTO(
                pregunta,
                respuesta,
                datosClinicos.fuentes(),
                conocimientos
        );
    }

    private ChatRespuestaDTO responderRelacionCardiovascular(
            String pregunta,
            List<RespuestaClinicaService.Registro> registros) {

        long inicio = System.nanoTime();

        log.info(
                "Modo de respuesta: RELACIÓN CARDIOVASCULAR DOCUMENTADA"
        );

        var resultado =
                respuestaClinicaService.construirSeguimientoCardiovascular(
                        registros
                );

        String respuesta = resultado.respuesta()
                + "\n\n### Relación entre los registros\n\n"
                + "Los antecedentes, las mediciones de presión arterial "
                + "y la medicación documentada permiten organizar "
                + "la información cardiovascular del paciente por fecha. "
                + "Su coexistencia en el historial no demuestra una "
                + "relación causal ni permite atribuir las mediciones "
                + "a un tratamiento específico."
                + "\n\nLa interpretación clínica corresponde al médico.";

        registrarTiempo(
                "Relación cardiovascular estructurada",
                inicio
        );

        return new ChatRespuestaDTO(
                pregunta,
                respuesta,
                resultado.fuentes(),
                List.of()
        );
    }

    private ChatRespuestaDTO responderDisponibilidad(
            String pregunta,
            List<RespuestaClinicaService.Registro> registros) {

        long inicio = System.nanoTime();

        log.info("Modo de respuesta: REVISIÓN DE REGISTROS");

        StringBuilder respuesta = new StringBuilder(
                "## Revisión de la información documentada\n\n"
        );

        Set<String> fuentes = new LinkedHashSet<>();

        revisarMediciones(respuesta, fuentes, registros);

        revisarHospitalizaciones(respuesta, fuentes, registros);

        respuesta.append("\n### Revisión de medicación\n\n");

        var medicacion = respuestaClinicaService.responder(
                RespuestaClinicaService.Tipo.MEDICACION,
                registros
        );

        respuesta.append(medicacion.respuesta()).append("\n\n");

        fuentes.addAll(medicacion.fuentes());

        respuesta.append("**Limitaciones:** Esta revisión identifica ")
                .append("la disponibilidad de información en los campos ")
                .append("consultados. No determina que todos los campos ")
                .append("sean clínicamente obligatorios ni descarta ")
                .append("información adicional en notas narrativas. ")
                .append("Los campos vacíos no demuestran ausencia de enfermedad. ")
                .append("El médico determina la información necesaria ")
                .append("para el seguimiento.");

        registrarTiempo(
                "Revisión estructurada de registros",
                inicio
        );

        return new ChatRespuestaDTO(
                pregunta,
                respuesta.toString().trim(),
                List.copyOf(fuentes),
                List.of()
        );
    }

    private void revisarMediciones(
            StringBuilder respuesta,
            Set<String> fuentes,
            List<RespuestaClinicaService.Registro> registros) {

        respuesta.append("### Mediciones estructuradas\n\n");

        int examenes = 0;
        int medicionesDocumentadas = 0;
        int medicionesRevisadas = 0;

        for (var registro : registros) {

            if (!"Examen físico".equals(registro.tipo())) {
                continue;
            }

            examenes++;

            List<String> presentes = new ArrayList<>();
            List<String> faltantes = new ArrayList<>();

            for (CampoRevision campo : MEDICIONES) {

                medicionesRevisadas++;

                JsonNode valor = registro.datos().path(campo.nombre());

                if (valorDocumentado(valor)) {

                    presentes.add(campo.etiqueta());
                    medicionesDocumentadas++;

                } else {

                    faltantes.add(campo.etiqueta());
                }
            }

            fuentes.add(registro.fuente());

            respuesta.append("**")
                    .append(registro.fecha())
                    .append(" (")
                    .append(registro.referencia())
                    .append(")**\n\n");

            respuesta.append("- Campos documentados: ")
                    .append(presentes.isEmpty()
                            ? "Ninguno de los campos revisados"
                            : String.join(", ", presentes))
                    .append(".\n");

            respuesta.append("- Campos sin valor registrado: ")
                    .append(faltantes.isEmpty()
                            ? "Ninguno de los campos revisados"
                            : String.join(", ", faltantes))
                    .append(".\n\n");
        }

        if (examenes == 0) {

            respuesta.append(
                    "No se encontraron exámenes físicos "
                            + "en el historial consultado.\n\n"
            );

            return;
        }

        respuesta.append("**Cobertura documental:** ")
                .append(medicionesDocumentadas)
                .append(" de ")
                .append(medicionesRevisadas)
                .append(" campos revisados contienen valores.\n\n");
    }

    private void revisarHospitalizaciones(
            StringBuilder respuesta,
            Set<String> fuentes,
            List<RespuestaClinicaService.Registro> registros) {

        respuesta.append("### Registros hospitalarios\n\n");

        int hospitalizaciones = 0;

        for (var registro : registros) {

            if (!"Hospitalización".equals(registro.tipo())) {
                continue;
            }

            hospitalizaciones++;

            fuentes.add(registro.fuente());

            String estado =
                    registro.datos().path("estado").stringValue("");

            boolean tieneEgreso =
                    valorDocumentado(
                            registro.datos().path("fechaEgreso"))
                    || valorDocumentado(
                            registro.datos().path("fechaAlta"));

            respuesta.append("- Hospitalización del ")
                    .append(registro.fecha())
                    .append(": ");

            if ("ALTA".equalsIgnoreCase(estado.trim())
                    && !tieneEgreso) {

                respuesta.append(
                        "Estado de alta registrado, sin fecha de egreso "
                                + "en los campos revisados"
                );

            } else if (tieneEgreso) {

                respuesta.append("Fecha de egreso documentada");

            } else {

                respuesta.append(
                        "Sin fecha de egreso en los campos revisados"
                );
            }

            respuesta.append(" (")
                    .append(registro.referencia())
                    .append(").\n");
        }

        if (hospitalizaciones == 0) {

            respuesta.append(
                    "No constan hospitalizaciones "
                            + "en el historial consultado.\n"
            );
        }
    }

    private ChatRespuestaDTO responderHospitalizaciones(
            String pregunta,
            String consulta,
            List<RespuestaClinicaService.Registro> registros) {

        long inicio = System.nanoTime();

        log.info("Modo de respuesta: DOCUMENTACIÓN HOSPITALARIA");

        List<RespuestaClinicaService.Registro> hospitalizaciones =
                registros.stream()
                        .filter(registro ->
                                "Hospitalización".equals(registro.tipo()))
                        .toList();

        if (hospitalizaciones.isEmpty()) {

            return new ChatRespuestaDTO(
                    pregunta,
                    "No se encontraron hospitalizaciones "
                            + "en el historial consultado.",
                    List.of(),
                    List.of()
            );
        }

        boolean consultaDigestiva = contieneTemaDigestivo(consulta);

        List<RespuestaClinicaService.Registro> seleccionados =
                consultaDigestiva
                        ? hospitalizaciones.stream()
                                .filter(this::tieneMencionesDigestivas)
                                .toList()
                        : hospitalizaciones;

        log.info("Hospitalizaciones disponibles: {}",
                hospitalizaciones.size());

        log.info("Hospitalizaciones seleccionadas: {}",
                seleccionados.size());

        if (seleccionados.isEmpty()) {

            registrarTiempo(
                    "Selección documental hospitalaria",
                    inicio
            );

            return new ChatRespuestaDTO(
                    pregunta,
                    "No se encontraron menciones digestivas coincidentes "
                            + "en los campos hospitalarios revisados. "
                            + "Esto no demuestra ausencia de síntomas "
                            + "ni de enfermedades digestivas.",
                    hospitalizaciones.stream()
                            .map(RespuestaClinicaService.Registro::fuente)
                            .toList(),
                    List.of()
            );
        }

        StringBuilder respuesta = new StringBuilder(
                "## Resumen de hospitalizaciones\n\n"
        );

        Set<String> fuentes = new LinkedHashSet<>();

        if (consultaDigestiva) {

            respuesta.append(
                    "Se presentan las hospitalizaciones con menciones "
                            + "relacionadas con el sistema digestivo.\n\n"
            );
        }

        for (var registro : seleccionados) {

            fuentes.add(registro.fuente());

            respuesta.append("### ")
                    .append(registro.fecha())
                    .append(" (")
                    .append(registro.referencia())
                    .append(")\n\n");

            int camposPresentes = 0;

            for (CampoRevision campo : CAMPOS_HOSPITALARIOS) {

                String valor = obtenerTexto(
                        registro.datos().path(campo.nombre())
                );

                if (valor.isBlank()) {
                    continue;
                }

                camposPresentes++;

                respuesta.append("- **")
                        .append(campo.etiqueta())
                        .append(":** ")
                        .append(valor)
                        .append(" (")
                        .append(registro.referencia())
                        .append(").\n");
            }

            if (camposPresentes == 0) {

                respuesta.append(
                        "No se encontraron valores en los campos revisados.\n"
                );
            }

            respuesta.append("\n");
        }

        respuesta.append("**Alcance:** Esta respuesta conserva ")
                .append("la información documentada en las hospitalizaciones ")
                .append("seleccionadas, sin incorporar hechos procedentes ")
                .append("de otras atenciones ni conocimiento externo.");

        registrarTiempo(
                "Respuesta documental hospitalaria",
                inicio
        );

        return new ChatRespuestaDTO(
                pregunta,
                respuesta.toString().trim(),
                List.copyOf(fuentes),
                List.of()
        );
    }

    private boolean tieneMencionesDigestivas(
            RespuestaClinicaService.Registro registro) {

        StringJoiner contenido = new StringJoiner(" ");

        for (CampoRevision campo : CAMPOS_HOSPITALARIOS) {

            String valor =
                    obtenerTexto(
                            registro.datos().path(campo.nombre())
                    );

            if (!valor.isBlank()) {
                contenido.add(valor);
            }
        }

        return contieneTemaDigestivo(
                normalizar(contenido.toString())
        );
    }

    private boolean contieneTemaDigestivo(String texto) {

        return TERMINOS_DIGESTIVOS.stream()
                .anyMatch(texto::contains);
    }

    private ChatRespuestaDTO responderCasosExternos(
            String pregunta) {

        log.info(
                "Modo de respuesta: CASOS_EXTERNOS RESERVADOS"
        );

        return new ChatRespuestaDTO(
                pregunta,
                "Los casos de MTSamples están disponibles "
                        + "para evaluación técnica de recuperación. "
                        + "Su contenido no se utiliza como evidencia "
                        + "del paciente hasta completar la revisión "
                        + "de privacidad y pertinencia.",
                List.of(),
                List.of()
        );
    }

    private List<ResultadoSemanticoDTO> recuperarConocimiento(
            String pregunta) {

        long inicio = System.nanoTime();

        List<ResultadoSemanticoDTO> resultados =
                seleccionarConocimientos(
                        busquedaSemanticaService.buscarGeneral(pregunta)
                );

        registrarTiempo("Recuperación semántica", inicio);

        return resultados;
    }

    private List<ResultadoSemanticoDTO> seleccionarConocimientos(
            List<ResultadoSemanticoDTO> recuperados) {

        List<ResultadoSemanticoDTO> seleccionados =
                new ArrayList<>();

        int longitud = 0;

        for (ResultadoSemanticoDTO conocimiento : recuperados) {

            if ("MTSamples".equalsIgnoreCase(
                    conocimiento.categoria())) {

                continue;
            }

            if (conocimiento.contenido() == null
                    || conocimiento.contenido().isBlank()) {

                continue;
            }

            if (seleccionados.size() >= MAX_CONOCIMIENTOS) {
                break;
            }

            int caracteres =
                    representarConocimiento(conocimiento).length() + 1;

            if (longitud + caracteres > LIMITE_CONOCIMIENTO) {
                continue;
            }

            seleccionados.add(conocimiento);

            longitud += caracteres;
        }

        return List.copyOf(seleccionados);
    }

    private String construirComplementoDocumental(
            List<ResultadoSemanticoDTO> conocimientos) {

        if (conocimientos.isEmpty()) {

            return "No se recuperó conocimiento complementario pertinente.";
        }

        StringJoiner complemento = new StringJoiner("\n\n");

        for (ResultadoSemanticoDTO conocimiento : conocimientos) {

            String tema = conocimiento.tema().replace("_", " ");

            complemento.add(
                    "**" + tema + " (" + conocimiento.id() + ")**\n\n"
                            + conocimiento.contenido()
            );
        }

        return complemento
                + "\n\nEsta información corresponde a conocimiento "
                + "general y no constituye evidencia clínica adicional "
                + "del paciente.";
    }

    private String construirConocimiento(
            List<ResultadoSemanticoDTO> conocimientos) {

        StringJoiner apoyo = new StringJoiner("\n");

        conocimientos.forEach(
                conocimiento ->
                        apoyo.add(representarConocimiento(conocimiento))
        );

        return apoyo.toString();
    }

    private String representarConocimiento(
            ResultadoSemanticoDTO conocimiento) {

        return "%s | %s | %s | %s".formatted(
                "Conocimiento general",
                conocimiento.id(),
                conocimiento.tema(),
                conocimiento.contenido()
        );
    }

    private void validarContexto(
            String pregunta,
            String contextoClinico,
            String conocimiento) {

        int longitud = pregunta.length()
                + contextoClinico.length()
                + conocimiento.length();

        if (longitud > LIMITE_CONTEXTO) {

            throw new ResponseStatusException(
                    HttpStatus.UNPROCESSABLE_CONTENT,
                    "El historial supera el tamaño de contexto permitido"
            );
        }
    }

    private boolean esRelacionCardiovascular(String texto) {

        boolean relacion = contieneAlguno(
                texto, "relacion", "compar", "contrast", "vincul"
        );

        boolean antecedentes =
                texto.contains("antecedente");

        boolean presion = contieneAlguno(
                texto, "presion arterial", "tension arterial"
        );

        return relacion
                && antecedentes
                && presion
                && haceReferenciaAlPaciente(texto);
    }

    private boolean esSeguimientoCardiovascular(String texto) {

        boolean seguimiento = contieneAlguno(
                texto, "seguimiento", "control cardiovascular"
        );

        boolean cardiovascular = contieneAlguno(
                texto, "hipertension", "presion arterial",
                "tension arterial"
        );

        return seguimiento
                && cardiovascular
                && solicitaConocimientoGeneral(texto)
                && contieneAlguno(texto, "paciente", "historial");
    }

    private boolean esRevisionGeneral(String texto) {

        boolean ausencia = contieneAlguno(
                texto, "falt", "ausen", "incomplet", "no consta"
        );

        boolean registros = contieneAlguno(
                texto, "informacion", "datos", "registro", "campo"
        );

        boolean evolucion = contieneAlguno(
                texto, "seguimiento", "evolucion", "historial"
        );

        boolean ambitoEspecifico = contieneAlguno(
                texto, "hospitalizacion", "internamiento",
                "anamnesis", "examen fisico", "medicacion",
                "medicamento"
        );

        return ausencia
                && registros
                && evolucion
                && !ambitoEspecifico
                && ConsultaRag.temas(texto).isEmpty();
    }

    private boolean esConsultaHospitalariaDocumental(
            String texto) {

        boolean hospitalizaciones = contieneAlguno(
                texto, "hospitalizacion", "internamiento"
        );

        boolean documentacion = contieneAlguno(
                texto, "hallazgo", "sintetiz",
                "resum", "documentad"
        );

        boolean multiplesAmbitos = contieneAlguno(
                texto, "anamnesis", "examen fisico",
                "examenes fisicos"
        );

        return hospitalizaciones
                && documentacion
                && !multiplesAmbitos
                && !solicitaConocimientoGeneral(texto)
                && !contieneAlguno(texto, "falt", "ausen", "incomplet");
    }

    private boolean solicitaConocimientoGeneral(String texto) {

        return contieneAlguno(
                texto,
                "aspectos generales",
                "conocimiento general",
                "en general",
                "informacion complementaria",
                "orientaciones generales",
                "explicacion general",
                "recomendaciones generales",
                "que es ",
                "que significa ",
                "en que consiste ",
                "suelen ",
                "generalmente ",
                "habitualmente "
        );
    }

    private boolean haceReferenciaAlPaciente(String texto) {

        return contieneAlguno(
                texto,
                "del paciente",
                "este paciente",
                "el paciente",
                "historial",
                "sus registros",
                "su historial",
                "documentad",
                "registrad"
        );
    }

    private boolean contieneAlguno(
            String texto,
            String... terminos) {

        for (String termino : terminos) {

            if (texto.contains(termino)) {
                return true;
            }
        }

        return false;
    }

    private boolean valorDocumentado(JsonNode nodo) {

        if (nodo == null
                || nodo.isNull()
                || nodo.isMissingNode()) {

            return false;
        }

        if (nodo.isTextual()) {
            return !nodo.stringValue("").isBlank();
        }

        return nodo.isNumber();
    }

    private String obtenerTexto(JsonNode nodo) {

        if (nodo == null
                || nodo.isNull()
                || nodo.isMissingNode()) {

            return "";
        }

        if (nodo.isTextual()) {

            return nodo.stringValue("")
                    .replaceAll("\\s+", " ")
                    .trim();
        }

        if (nodo.isNumber()) {
            return nodo.toString();
        }

        if (nodo.isBoolean()) {

            return nodo.asBoolean()
                    ? "Marcado"
                    : "No marcado";
        }

        StringJoiner resultado = new StringJoiner("; ");

        if (nodo.isArray()) {

            for (JsonNode elemento : nodo) {

                String valor = obtenerTexto(elemento);

                if (!valor.isBlank()) {
                    resultado.add(valor);
                }
            }
        }

        if (nodo.isObject()) {

            for (var propiedad : nodo.properties()) {

                if (CAMPOS_IDENTIFICADORES.contains(
                        propiedad.getKey())) {

                    continue;
                }

                String valor = obtenerTexto(propiedad.getValue());

                if (!valor.isBlank()) {

                    String etiqueta = propiedad.getKey()
                            .replaceAll("([a-z])([A-Z])", "$1 $2");

                    resultado.add(etiqueta + ": " + valor);
                }
            }
        }

        return resultado.toString();
    }

    private String normalizar(String texto) {

        return Normalizer.normalize(texto, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT)
                .replaceAll("[¿?¡!.]", "")
                .replaceAll("\\s+", " ")
                .trim();
    }

    private void registrarTiempo(String etapa, long inicio) {

        log.info("{}: {} ms",
                etapa,
                (System.nanoTime() - inicio) / 1_000_000);
    }
}