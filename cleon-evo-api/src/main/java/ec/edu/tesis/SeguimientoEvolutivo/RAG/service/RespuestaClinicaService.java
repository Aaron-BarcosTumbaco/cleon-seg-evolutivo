package ec.edu.tesis.SeguimientoEvolutivo.RAG.service;

import ec.edu.tesis.SeguimientoEvolutivo.dto.HistorialClinicoDTO;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import java.text.Normalizer;
import java.util.*;
import java.util.regex.Pattern;

@Service
public class RespuestaClinicaService {

    private static final Pattern TEMPERATURA = Pattern.compile("\\b\\d{2}(?:[.,]\\d+)?\\s*°\\s*[CF]\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern PRESION = Pattern.compile("\\b\\d{2,3}\\s*/\\s*\\d{2,3}\\b");

    private static final Map<String, String> SIGNOS = Map.ofEntries(
            Map.entry("temperatura", "Temperatura"),
            Map.entry("presionArterial", "Presión arterial"),
            Map.entry("pulso", "Pulso"),
            Map.entry("frecuenciaRespiratoria", "Frecuencia respiratoria"),
            Map.entry("peso", "Peso"),
            Map.entry("talla", "Talla"),
            Map.entry("imc", "IMC"),
            Map.entry("perimetroCefalico", "Perímetro cefálico"),
            Map.entry("pulsioximetria", "Pulsioximetría")
    );

    private static final List<String> ORDEN_SIGNOS = List.of("temperatura", "presionArterial", "pulso", "frecuenciaRespiratoria", "pulsioximetria", "peso", "talla", "imc", "perimetroCefalico");

    public enum Tipo {
        TEMPERATURA, PRESION_ARTERIAL, SIGNOS_VITALES, MEDICACION, RESUMEN, ABIERTA
    }

    public record Registro(String referencia, String tipo, String fecha, JsonNode datos) {
        public String fuente() {
            return referencia + " | " + tipo + " | ID: " + datos.path("id").asText() + " | Fecha: " + fecha;
        }
    }

    public record Resultado(String respuesta, List<String> fuentes) {}

    public Tipo clasificar(String pregunta) {
        String texto = normalizar(pregunta).replaceAll("[¿?¡!.]", "").trim();

        if (texto.matches("(que valores de|que valor de|cual fue la|cuales fueron los valores de|cual es la) temperatura( se registraron| se registro| registrados| registrada| del paciente)?")) {
            return Tipo.TEMPERATURA;
        }

        if (texto.matches("(que valores de|que valor de|cual fue la|cuales fueron los valores de|cual es la) presion arterial( se registraron| se registro| registrados| registrada| del paciente)?")) {
            return Tipo.PRESION_ARTERIAL;
        }

        if (texto.matches("(cuales son|cuales fueron|que|muestra|muestra los) (los )?signos vitales( registrados| del paciente| se registraron)?")) {
            return Tipo.SIGNOS_VITALES;
        }

        if (texto.matches("que diferencias existen entre los medicamentos registrados( en el historial( clinico)?( del paciente)?)?") ||
                texto.matches("(que medicamentos|cuales son los medicamentos|cuales fueron los medicamentos)( se registraron| registrados| del paciente| en el historial)?") ||
                texto.matches("(compara|comparar) (los )?medicamentos( registrados| del paciente)?")) {
            return Tipo.MEDICACION;
        }

        if (texto.matches("(realiza|genera|elabora|dame|haz) (un )?resumen( general| clinico)?( del historial clinico| del historial)?( del paciente)?") ||
                texto.matches("resume (el )?historial clinico( del paciente)?")) {
            return Tipo.RESUMEN;
        }

        return Tipo.ABIERTA;
    }

    public List<Registro> obtenerRegistros(HistorialClinicoDTO historial) {
        List<Registro> registros = new ArrayList<>();

        agregar(registros, historial.historiaClinica(), "Historia clínica", "fechaApertura");
        agregar(registros, historial.hospitalizaciones(), "Hospitalización", "fechaIngreso");
        agregar(registros, historial.anamnesis(), "Anamnesis", "fechaRegistro");
        agregar(registros, historial.examenesFisicos(), "Examen físico", "fechaRegistro");

        registros.sort(Comparator.comparing(Registro::fecha).thenComparing(Registro::tipo).thenComparing(r -> r.datos().path("id").asText()));

        List<Registro> resultado = new ArrayList<>();

        for (int i = 0; i < registros.size(); i++) {
            Registro registro = registros.get(i);
            resultado.add(new Registro("F" + (i + 1), registro.tipo(), registro.fecha(), registro.datos()));
        }

        return List.copyOf(resultado);
    }

    private void agregar(List<Registro> registros, JsonNode nodo, String tipo, String campoFecha) {
        if (nodo == null || nodo.isNull() || nodo.isMissingNode()) {
            return;
        }

        if (nodo.isArray()) {
            for (JsonNode elemento : nodo) {
                agregar(registros, elemento, tipo, campoFecha);
            }
        } else if (nodo.isObject() && nodo.size() > 0) {
            String fecha = texto(nodo.path(campoFecha));
            registros.add(new Registro("", tipo, fecha.isBlank() ? "Sin fecha registrada" : fecha, nodo));
        }
    }

    public Resultado responder(Tipo tipo, List<Registro> registros) {
        return switch (tipo) {
            case TEMPERATURA -> responderMedicion(registros, true);
            case PRESION_ARTERIAL -> responderMedicion(registros, false);
            case SIGNOS_VITALES -> responderSignosVitales(registros);
            case MEDICACION -> responderMedicacion(registros);
            case RESUMEN -> construirResumen(registros);
            case ABIERTA -> throw new IllegalArgumentException("La consulta requiere procesamiento generativo");
        };
    }

    private Resultado responderMedicion(List<Registro> registros, boolean temperatura) {
        String campo = temperatura ? "temperatura" : "presionArterial";
        String titulo = temperatura ? "Temperaturas registradas" : "Presión arterial registrada";

        StringBuilder mediciones = new StringBuilder();
        StringBuilder menciones = new StringBuilder();
        Set<String> fuentes = new LinkedHashSet<>();
        int cantidadMediciones = 0;

        for (Registro registro : registros) {
            String valor = texto(registro.datos().path(campo));

            if (!valor.isBlank()) {
                mediciones.append("| ").append(registro.fecha()).append(" | ").append(celda(valor)).append(" | ").append(registro.referencia()).append(" |\n");
                fuentes.add(registro.fuente());
                cantidadMediciones++;
            }

            for (var propiedad : registro.datos().properties()) {
                String nombre = propiedad.getKey();

                if (!esCampoNarrativo(nombre)) {
                    continue;
                }

                String contenido = texto(propiedad.getValue());

                if (contenido.isBlank()) {
                    continue;
                }

                String normalizado = normalizar(contenido);

                boolean pertinente = temperatura
                        ? TEMPERATURA.matcher(contenido).find() || normalizado.matches("(?s).*\\b(fiebre|febril|afebril|temperatura|hipertermia|hipotermia)\\b.*")
                        : PRESION.matcher(contenido).find() || normalizado.contains("presion arterial") || normalizado.contains("tension arterial");

                if (pertinente) {
                    menciones.append("- **").append(registro.fecha()).append(" (").append(registro.referencia()).append("):** ").append(contenido).append("\n");
                    fuentes.add(registro.fuente());
                }
            }
        }

        StringBuilder respuesta = new StringBuilder("### ").append(titulo).append("\n\n");

        if (cantidadMediciones > 0) {
            respuesta.append("| Fecha | Valor registrado | Fuente |\n|---|---|---|\n").append(mediciones);
        } else {
            respuesta.append("No se encontraron valores en el campo estructurado correspondiente.\n");
        }

        if (!menciones.isEmpty()) {
            respuesta.append("\n**Menciones en registros narrativos:**\n\n").append(menciones);
            respuesta.append("\nLas menciones narrativas no equivalen necesariamente a mediciones directas.\n");
        }

        if (cantidadMediciones < 2) {
            respuesta.append("\nNo hay suficientes mediciones estructuradas para establecer una tendencia.");
        }

        return new Resultado(respuesta.toString().trim(), List.copyOf(fuentes));
    }

    private Resultado responderSignosVitales(List<Registro> registros) {
        StringBuilder respuesta = new StringBuilder("### Signos vitales y mediciones registradas\n\n");
        Set<String> fuentes = new LinkedHashSet<>();

        for (Registro registro : registros) {
            if (!registro.tipo().equals("Examen físico")) {
                continue;
            }

            respuesta.append("**").append(registro.fecha()).append(" (").append(registro.referencia()).append(")**\n\n");
            respuesta.append("| Parámetro | Valor |\n|---|---|\n");

            for (String campo : ORDEN_SIGNOS) {
                String valor = texto(registro.datos().path(campo));
                respuesta.append("| ").append(SIGNOS.get(campo)).append(" | ").append(valor.isBlank() ? "No registrado" : celda(valor)).append(" |\n");
            }

            respuesta.append("\n");
            fuentes.add(registro.fuente());
        }

        if (fuentes.isEmpty()) {
            respuesta.append("No se encontraron exámenes físicos disponibles.");
        }

        return new Resultado(respuesta.toString().trim(), List.copyOf(fuentes));
    }

    private Resultado responderMedicacion(List<Registro> registros) {
        StringBuilder respuesta = new StringBuilder("### Medicación registrada\n\n");
        Set<String> fuentes = new LinkedHashSet<>();
        Set<String> valores = new LinkedHashSet<>();
        StringBuilder filas = new StringBuilder();

        for (Registro registro : registros) {
            for (String campo : List.of("medicamentosActuales", "descripcionMedicacionHabitual")) {
                JsonNode nodo = registro.datos().path(campo);

                for (String medicamento : valoresTexto(nodo)) {
                    filas.append("| ").append(registro.fecha()).append(" | ").append(celda(medicamento)).append(" | ").append(registro.tipo()).append(" | ").append(registro.referencia()).append(" |\n");
                    valores.add(normalizar(medicamento).replaceAll("\\s+", ""));
                    fuentes.add(registro.fuente());
                }
            }
        }

        if (fuentes.isEmpty()) {
            respuesta.append("No se encontró medicación explícitamente registrada en los campos consultados.");
        } else {
            respuesta.append("| Fecha | Medicamento registrado | Registro | Fuente |\n|---|---|---|---|\n").append(filas);

            if (valores.size() > 1) {
                respuesta.append("\nSe encontraron anotaciones de medicación diferentes. Deben contrastarse sus nombres, dosis y frecuencias sin asumir que corresponden a cambios de tratamiento.");
            } else {
                respuesta.append("\nNo se encontraron diferencias textuales entre las anotaciones de medicación recuperadas.");
            }

            respuesta.append("\n\nEstos registros no permiten confirmar por sí solos la medicación vigente.");
        }

        return new Resultado(respuesta.toString().trim(), List.copyOf(fuentes));
    }

    public Resultado construirResumen(List<Registro> registros) {
        StringBuilder antecedentes = new StringBuilder();
        StringBuilder hospitalizaciones = new StringBuilder();
        StringBuilder anamnesis = new StringBuilder();
        StringBuilder examenes = new StringBuilder();
        Set<String> fuentes = new LinkedHashSet<>();

        for (Registro registro : registros) {
            StringBuilder bloque = new StringBuilder();

            switch (registro.tipo()) {
                case "Historia clínica" -> {
                    agregarCampo(bloque, registro, "alergias", "Alergias");
                    agregarCampo(bloque, registro, "antecedentesMedicos", "Antecedentes personales");
                    agregarCampo(bloque, registro, "antecedentesFamiliares", "Antecedentes familiares");
                    agregarCampo(bloque, registro, "antecedentesQuirurgicos", "Antecedentes quirúrgicos");
                    agregarCampo(bloque, registro, "observaciones", "Observaciones");
                    antecedentes.append(bloque);
                }
                case "Hospitalización" -> {
                    agregarCampo(bloque, registro, "motivoIngreso", "Motivo de ingreso");
                    agregarCampo(bloque, registro, "diagnosticoPrincipal", "Diagnóstico registrado");
                    agregarCampo(bloque, registro, "estado", "Estado");
                    agregarCampo(bloque, registro, "fechaEgreso", "Fecha de egreso");
                    agregarCampo(bloque, registro, "observaciones", "Evolución registrada");
                    if (!bloque.isEmpty()) {
                        hospitalizaciones.append("\n**").append(registro.fecha()).append(" (").append(registro.referencia()).append(")**\n").append(bloque);
                    }
                }
                case "Anamnesis" -> {
                    agregarCampo(bloque, registro, "descripcionAlergias", "Alergias");
                    agregarCampo(bloque, registro, "descripcionPatologiasClinicas", "Patologías registradas");
                    agregarCampo(bloque, registro, "descripcionHabitos", "Hábitos");
                    agregarCampo(bloque, registro, "descripcionVacunas", "Vacunas");
                    agregarCampo(bloque, registro, "descripcionTipificacionSanguinea", "Grupo sanguíneo");
                    agregarCampo(bloque, registro, "descripcionAntecedentesQuirurgicos", "Antecedentes quirúrgicos");
                    agregarCampo(bloque, registro, "descripcionDiscapacidad", "Discapacidad");

                    if (registro.datos().path("familiarHipertension").asBoolean(false)) {
                        bloque.append("- Indicador de hipertensión familiar marcado (").append(registro.referencia()).append(").\n");
                    }

                    if (registro.datos().path("familiarCardiopatia").asBoolean(false)) {
                        bloque.append("- Indicador de cardiopatía familiar marcado (").append(registro.referencia()).append(").\n");
                    }

                    agregarCampo(bloque, registro, "motivosConsulta", "Motivos de consulta");
                    agregarCampo(bloque, registro, "enfermedadActual", "Enfermedad actual");
                    agregarCampo(bloque, registro, "descripcionDigestivo", "Sistema digestivo");

                    if (!bloque.isEmpty()) {
                        anamnesis.append("\n**").append(registro.fecha()).append(" (").append(registro.referencia()).append(")**\n").append(bloque);
                    }
                }
                case "Examen físico" -> {
                    List<String> signos = new ArrayList<>();

                    for (String campo : ORDEN_SIGNOS) {
                        String valor = texto(registro.datos().path(campo));

                        if (!valor.isBlank()) {
                            signos.add(SIGNOS.get(campo) + ": " + valor);
                        }
                    }

                    if (!signos.isEmpty()) {
                        bloque.append("- Mediciones: ").append(String.join("; ", signos)).append(" (").append(registro.referencia()).append(").\n");
                    } else {
                        bloque.append("- Sin mediciones estructuradas registradas (").append(registro.referencia()).append(").\n");
                    }

                    for (var propiedad : registro.datos().properties()) {
                        String campo = propiedad.getKey();

                        if (campo.startsWith("descripcion")) {
                            String indicador = campo.substring("descripcion".length());

                            if (!indicador.isEmpty()) {
                                indicador = Character.toLowerCase(indicador.charAt(0)) + indicador.substring(1);

                                if (registro.datos().path(indicador).asBoolean(false)) {
                                    agregarCampo(bloque, registro, campo, separarNombre(indicador));
                                }
                            }
                        }
                    }

                    agregarCampo(bloque, registro, "analisis", "Análisis registrado");
                    agregarCampo(bloque, registro, "diagnosticos", "Diagnósticos registrados");
                    agregarCampo(bloque, registro, "planTratamiento", "Plan registrado");

                    examenes.append("\n**").append(registro.fecha()).append(" (").append(registro.referencia()).append(")**\n").append(bloque);
                }
            }

            if (!bloque.isEmpty()) {
                fuentes.add(registro.fuente());
            }
        }

        Resultado medicacion = responderMedicacion(registros);
        fuentes.addAll(medicacion.fuentes());

        StringBuilder resumen = new StringBuilder("## Resumen del historial clínico\n\n");

        agregarSeccion(resumen, "Antecedentes", antecedentes);
        resumen.append(medicacion.respuesta()).append("\n\n");
        agregarSeccion(resumen, "Hospitalizaciones", hospitalizaciones);
        agregarSeccion(resumen, "Anamnesis", anamnesis);
        agregarSeccion(resumen, "Exámenes físicos", examenes);

        resumen.append("\n**Limitaciones:** Los datos corresponden a registros documentados en diferentes atenciones. Los campos vacíos o indicadores no marcados no demuestran ausencia de enfermedad. Las diferencias entre registros requieren revisión profesional.");

        return new Resultado(resumen.toString().trim(), List.copyOf(fuentes));
    }

    public Resultado construirSeguimientoCardiovascular(List<Registro> registros) {
        StringBuilder antecedentes = new StringBuilder();
        StringBuilder mediciones = new StringBuilder();
        Set<String> fuentes = new LinkedHashSet<>();
        int cantidadPresiones = 0;

        for (Registro registro : registros) {
            StringBuilder bloque = new StringBuilder();

            switch (registro.tipo()) {
                case "Historia clínica" -> {
                    agregarCampo(bloque, registro, "antecedentesMedicos", "Antecedentes personales");
                    agregarCampo(bloque, registro, "antecedentesFamiliares", "Antecedentes familiares");
                    agregarCampo(bloque, registro, "alergias", "Alergias");
                    agregarCampo(bloque, registro, "observaciones", "Observaciones");
                }
                case "Anamnesis" -> {
                    agregarCampo(bloque, registro, "descripcionPatologiasClinicas", "Patologías registradas");
                    agregarCampo(bloque, registro, "descripcionHabitos", "Hábitos");
                    agregarCampo(bloque, registro, "descripcionAlergias", "Alergias");

                    if (registro.datos().path("familiarHipertension").asBoolean(false)) {
                        bloque.append("- Indicador de hipertensión familiar marcado (").append(registro.referencia()).append(").\n");
                    }

                    if (registro.datos().path("familiarCardiopatia").asBoolean(false)) {
                        bloque.append("- Indicador de cardiopatía familiar marcado (").append(registro.referencia()).append(").\n");
                    }
                }
                case "Examen físico" -> {
                    List<String> valores = new ArrayList<>();

                    for (String campo : List.of("presionArterial", "pulso", "peso", "talla", "imc")) {
                        String valor = texto(registro.datos().path(campo));

                        if (!valor.isBlank()) {
                            valores.add(SIGNOS.get(campo) + ": " + valor);

                            if (campo.equals("presionArterial")) {
                                cantidadPresiones++;
                            }
                        }
                    }

                    if (!valores.isEmpty()) {
                        mediciones.append("- **").append(registro.fecha()).append(" (").append(registro.referencia()).append("):** ").append(String.join("; ", valores)).append(".\n");
                        fuentes.add(registro.fuente());
                    }
                }
            }

            if (!bloque.isEmpty()) {
                antecedentes.append("**").append(registro.fecha()).append(" — ").append(registro.tipo()).append("**\n\n").append(bloque).append("\n");
                fuentes.add(registro.fuente());
            }
        }

        Resultado medicacion = responderMedicacion(registros);
        fuentes.addAll(medicacion.fuentes());

        StringBuilder respuesta = new StringBuilder("## Seguimiento cardiovascular\n\n");

        agregarSeccion(respuesta, "Antecedentes documentados", antecedentes);
        agregarSeccion(respuesta, "Mediciones cardiovasculares", mediciones);

        if (mediciones.isEmpty()) {
            respuesta.append("No se encontraron mediciones cardiovasculares en los campos consultados.\n\n");
        }

        respuesta.append(medicacion.respuesta()).append("\n\n");

        if (cantidadPresiones < 2) {
            respuesta.append("**Limitaciones:** No hay suficientes mediciones estructuradas de presión arterial para establecer una tendencia.\n");
        } else {
            respuesta.append("**Limitaciones:** Las mediciones deben interpretarse según sus fechas y condiciones de registro.\n");
        }

        respuesta.append("La valoración del control de la enfermedad corresponde al profesional de salud.");

        List<String> fuentesOrdenadas = registros.stream().map(Registro::fuente).filter(fuentes::contains).distinct().toList();

        return new Resultado(respuesta.toString().trim(), fuentesOrdenadas);
    }

    private void agregarCampo(StringBuilder bloque, Registro registro, String campo, String etiqueta) {
        String valor = texto(registro.datos().path(campo));

        if (!valor.isBlank()) {
            bloque.append("- ").append(etiqueta).append(": ").append(valor).append(" (").append(registro.referencia()).append(").\n");
        }
    }

    private void agregarSeccion(StringBuilder resumen, String titulo, StringBuilder contenido) {
        if (!contenido.isEmpty()) {
            resumen.append("### ").append(titulo).append("\n\n").append(contenido).append("\n");
        }
    }

    private boolean esCampoNarrativo(String campo) {
        return campo.startsWith("descripcion") || Set.of("motivosConsulta", "motivoIngreso", "diagnosticoPrincipal", "diagnosticos", "enfermedadActual", "observaciones", "analisis", "evolucion").contains(campo);
    }

    private List<String> valoresTexto(JsonNode nodo) {
        List<String> valores = new ArrayList<>();

        if (nodo != null && nodo.isArray()) {
            for (JsonNode elemento : nodo) {
                String valor = texto(elemento);

                if (!valor.isBlank()) {
                    valores.add(valor);
                }
            }
        } else {
            String valor = texto(nodo);

            if (!valor.isBlank()) {
                valores.add(valor);
            }
        }

        return valores;
    }

    private String texto(JsonNode nodo) {
        if (nodo == null || nodo.isNull() || nodo.isMissingNode()) {
            return "";
        }

        if (nodo.isArray()) {
            List<String> valores = new ArrayList<>();

            for (JsonNode elemento : nodo) {
                String valor = texto(elemento);

                if (!valor.isBlank()) {
                    valores.add(valor);
                }
            }

            return String.join("; ", valores);
        }

        if (nodo.isObject()) {
            List<String> valores = new ArrayList<>();

            for (var propiedad : nodo.properties()) {
                String valor = texto(propiedad.getValue());

                if (!valor.isBlank()) {
                    valores.add(separarNombre(propiedad.getKey()) + ": " + valor);
                }
            }

            return String.join("; ", valores);
        }

        if (nodo.isBoolean()) {
            return nodo.asBoolean() ? "marcado" : "no marcado";
        }

        return nodo.asText().replaceAll("\\s+", " ").trim();
    }

    private String separarNombre(String nombre) {
        return nombre.replaceAll("([a-z])([A-Z])", "$1 $2");
    }

    private String celda(String valor) {
        return valor.replace("|", "\\|").replace("\n", " ");
    }

    private String normalizar(String texto) {
        return Normalizer.normalize(texto, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
    }
}