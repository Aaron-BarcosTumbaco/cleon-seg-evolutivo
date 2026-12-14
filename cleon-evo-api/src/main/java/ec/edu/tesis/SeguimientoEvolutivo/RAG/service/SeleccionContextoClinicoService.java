package ec.edu.tesis.SeguimientoEvolutivo.RAG.service;

import ec.edu.tesis.SeguimientoEvolutivo.dto.HistorialClinicoDTO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;

import java.text.Normalizer;
import java.util.*;
import java.util.regex.Pattern;

@Slf4j
@Service
public class SeleccionContextoClinicoService {

    private static final Set<String> CAMPOS_HISTORIA = Set.of(
            "alergias", "antecedentesMedicos", "antecedentesQuirurgicos",
            "antecedentesFamiliares", "medicamentosActuales", "observaciones"
    );

    private static final Set<String> CAMPOS_HOSPITALIZACION = Set.of(
            "fechaEgreso", "fechaAlta", "motivoIngreso", "motivoHospitalizacion",
            "diagnostico", "diagnosticos", "diagnosticoPrincipal",
            "diagnosticoIngreso", "diagnosticoEgreso", "evolucion",
            "tratamiento", "observaciones", "estado"
    );

    private static final Set<String> CAMPOS_ANAMNESIS = Set.of(
            "motivosConsulta", "enfermedadActual", "alergiaMedicamentos",
            "otrasAlergias", "vacunas", "patologiasClinicas", "medicacionHabitual",
            "antecedentesQuirurgicos", "habitos", "discapacidad",
            "antecedentesPersonalesNoRefiere", "antecedentesFamiliaresNoRefiere",
            "ginecoObstetricosAndrologicos", "tipificacionSanguinea"
    );

    private static final Set<String> CAMPOS_EXAMEN = Set.of(
            "temperatura", "presionArterial", "pulso", "frecuenciaRespiratoria",
            "peso", "talla", "imc", "perimetroCefalico", "pulsioximetria",
            "analisis", "diagnosticos", "planTratamiento"
    );

    private static final Set<String> CAMPOS_CARDIOVASCULARES = Set.of(
            "antecedentesMedicos", "antecedentesFamiliares", "medicamentosActuales",
            "alergias", "alergiaMedicamentos", "descripcionAlergias",
            "patologiasClinicas", "descripcionPatologiasClinicas",
            "medicacionHabitual", "descripcionMedicacionHabitual",
            "habitos", "descripcionHabitos", "presionArterial", "pulso",
            "peso", "talla", "imc", "familiarHipertension", "familiarCardiopatia",
            "antecedentesPersonalesNoRefiere", "antecedentesFamiliaresNoRefiere",
            "sistemaCardiovascular", "descripcionCardiovascular",
            "descripcionCardioVascular"
    );

    private static final Set<String> CAMPOS_SIGNOS_VITALES = Set.of(
            "temperatura", "presionArterial", "pulso",
            "frecuenciaRespiratoria", "pulsioximetria"
    );

    private static final Pattern PATRON_PRESION = Pattern.compile(
            "\\b\\d{2,3}\\s*/\\s*\\d{2,3}\\b"
    );

    private static final Map<String, String> ETIQUETAS = Map.ofEntries(
            Map.entry("antecedentesMedicos", "Antecedentes personales"),
            Map.entry("antecedentesFamiliares", "Antecedentes familiares"),
            Map.entry("antecedentesQuirurgicos", "Cirugías previas"),
            Map.entry("medicamentosActuales", "Medicación registrada"),
            Map.entry("diagnosticoPrincipal", "Diagnóstico principal"),
            Map.entry("motivoIngreso", "Motivo ingreso"),
            Map.entry("motivoHospitalizacion", "Motivo hospitalización"),
            Map.entry("fechaEgreso", "Egreso"),
            Map.entry("fechaAlta", "Alta"),
            Map.entry("enfermedadActual", "Enfermedad actual"),
            Map.entry("motivosConsulta", "Motivos consulta"),
            Map.entry("presionArterial", "Presión arterial"),
            Map.entry("frecuenciaRespiratoria", "Frecuencia respiratoria"),
            Map.entry("pulsioximetria", "Saturación O2"),
            Map.entry("planTratamiento", "Plan"),
            Map.entry("descripcionMedicacionHabitual", "Medicación habitual descrita"),
            Map.entry("descripcionAlergias", "Alergias descritas"),
            Map.entry("descripcionPatologiasClinicas", "Patologías descritas"),
            Map.entry("descripcionHabitos", "Hábitos descritos"),
            Map.entry("descripcionVacunas", "Vacunas descritas"),
            Map.entry("descripcionDiscapacidad", "Discapacidad descrita"),
            Map.entry("familiarHipertension", "Hipertensión familiar"),
            Map.entry("familiarCardiopatia", "Cardiopatía familiar"),
            Map.entry("perimetroCefalico", "Perímetro cefálico"),
            Map.entry("imc", "IMC")
    );

    public enum TipoConsulta {
        TEMPERATURA, PRESION_ARTERIAL, SIGNOS_VITALES, RESUMEN, SEGUIMIENTO_CARDIOVASCULAR, ABIERTA
    }

    private record Campo(String nombre, String valor, boolean indicador) {}

    private record Registro(String id, String tipo, String fecha, List<Campo> campos) {}

    public record ContextoSeleccionado(String contenido, List<String> fuentes,
                                       int totalRegistros, TipoConsulta tipo) {
        public boolean requiereConocimiento() {
            return tipo == TipoConsulta.ABIERTA || tipo == TipoConsulta.SEGUIMIENTO_CARDIOVASCULAR;
        }
    }

    public ContextoSeleccionado seleccionar(String pregunta, HistorialClinicoDTO historial) {
        long inicio = System.nanoTime();
        TipoConsulta tipo = identificarConsulta(pregunta);
        List<Registro> registros = new ArrayList<>();

        agregar(registros, historial.historiaClinica(), "Historia clínica", "fechaApertura", CAMPOS_HISTORIA);
        agregar(registros, historial.hospitalizaciones(), "Hospitalización", "fechaIngreso", CAMPOS_HOSPITALIZACION);
        agregar(registros, historial.anamnesis(), "Anamnesis", "fechaRegistro", CAMPOS_ANAMNESIS);
        agregar(registros, historial.examenesFisicos(), "Examen físico", "fechaRegistro", CAMPOS_EXAMEN);

        registros.sort(Comparator.comparing(Registro::fecha)
                .thenComparing(Registro::tipo)
                .thenComparing(Registro::id)
                .thenComparing(registro -> representarCampos(registro.campos())));

        StringJoiner contexto = new StringJoiner("\n");
        List<String> fuentes = new ArrayList<>();

        for (int i = 0; i < registros.size(); i++) {
            Registro registro = registros.get(i);
            String referencia = "F" + (i + 1);

            List<Campo> campos = registro.campos().stream()
                    .filter(campo -> seleccionarCampo(campo, tipo))
                    .toList();

            if (campos.isEmpty()) continue;

            contexto.add(referencia + " | " + registro.tipo() + " | "
                    + registro.fecha() + " | " + representarCampos(campos));

            fuentes.add(referencia + " | " + registro.tipo()
                    + " | ID: " + registro.id() + " | Fecha: " + registro.fecha());
        }

        String contenido = contexto.toString();

        if (contenido.isBlank()) {
            contenido = "No se encontraron datos pertinentes en los campos consultados.";
        }

        if (tipo != TipoConsulta.RESUMEN && tipo != TipoConsulta.ABIERTA) {
            contenido = "Selección parcial de registros.\n" + contenido;
        }

        log.info("Tipo de consulta: {}", tipo);
        log.info("Registros clínicos disponibles: {}", registros.size());
        log.info("Registros clínicos seleccionados: {}", fuentes.size());
        log.info("Contexto clínico compactado: {} caracteres", contenido.length());
        log.info("Selección clínica: {} ms", (System.nanoTime() - inicio) / 1_000_000);

        return new ContextoSeleccionado(contenido, List.copyOf(fuentes), registros.size(), tipo);
    }

    private TipoConsulta identificarConsulta(String pregunta) {
        String texto = normalizar(pregunta).replaceAll("[¿?¡!.]", "")
                .replaceAll("\\s+", " ").trim();

        if (texto.matches("(realiza|genera|elabora|dame|haz) (un )?resumen"
                + "( general| clinico)?( del historial clinico| del historial)?( del paciente)?")
                || texto.matches("resume (el )?historial clinico( del paciente)?")) {
            return TipoConsulta.RESUMEN;
        }

        if (texto.matches("(que valores de|que valor de|cual fue la|cuales fueron los valores de)"
                + " temperatura( se registraron| se registro| registrados| del paciente)?")) {
            return TipoConsulta.TEMPERATURA;
        }

        if (texto.matches("(que valores de|que valor de|cual fue la|cuales fueron los valores de)"
                + " presion arterial( se registraron| se registro| registrados| del paciente)?")) {
            return TipoConsulta.PRESION_ARTERIAL;
        }

        if (texto.matches("(cuales son|cuales fueron|que|muestra los) (los )?signos vitales"
                + "( registrados| del paciente| se registraron)?")) {
            return TipoConsulta.SIGNOS_VITALES;
        }

        if (texto.matches("que aspectos( generales)? deben considerarse en el seguimiento"
                + " de (un |el )?paciente con (antecedentes de )?hipertension( arterial)?")) {
            return TipoConsulta.SEGUIMIENTO_CARDIOVASCULAR;
        }

        return TipoConsulta.ABIERTA;
    }

    private boolean seleccionarCampo(Campo campo, TipoConsulta tipo) {
        if (tipo == TipoConsulta.RESUMEN || tipo == TipoConsulta.ABIERTA) return true;

        String nombre = campo.nombre();
        String valor = normalizar(campo.valor());

        return switch (tipo) {
            case TEMPERATURA -> nombre.equals("temperatura")
                    || contiene(valor, "fiebre", "temperatura", "febril", "afebril",
                    "hipertermia", "hipotermia", "pirexia", "°c", "°f");
            case PRESION_ARTERIAL -> nombre.equals("presionArterial")
                    || contiene(valor, "presion arterial", "tension arterial", "mmhg")
                    || PATRON_PRESION.matcher(valor).find();
            case SIGNOS_VITALES -> CAMPOS_SIGNOS_VITALES.contains(nombre)
                    || contiene(valor, "signos vitales", "fiebre", "temperatura",
                    "presion arterial", "tension arterial", "pulso", "saturacion",
                    "frecuencia cardiaca", "frecuencia respiratoria", "mmhg", "°c", "°f")
                    || PATRON_PRESION.matcher(valor).find();
            case SEGUIMIENTO_CARDIOVASCULAR -> CAMPOS_CARDIOVASCULARES.contains(nombre)
                    || contiene(valor, "hipertens", "presion arterial", "tension arterial",
                    "antihipertens", "cardiovascular", "cardiopatia", "control medico",
                    "diabetes", "renal", "creatinina", "edema", "disnea", "mmhg")
                    || PATRON_PRESION.matcher(valor).find();
            default -> true;
        };
    }

    private String representarCampos(List<Campo> campos) {
        StringJoiner datos = new StringJoiner("; ");
        StringJoiner marcados = new StringJoiner(", ");
        StringJoiner noMarcados = new StringJoiner(", ");

        for (Campo campo : campos) {
            if (campo.indicador()) {
                if ("marcado".equals(campo.valor())) {
                    marcados.add(etiqueta(campo.nombre()));
                } else {
                    noMarcados.add(etiqueta(campo.nombre()));
                }
            } else {
                datos.add(etiqueta(campo.nombre()) + ": " + campo.valor());
            }
        }

        if (marcados.length() > 0) datos.add("Marcados: " + marcados);
        if (noMarcados.length() > 0) datos.add("No marcados: " + noMarcados);

        return datos.toString();
    }

    private void agregar(List<Registro> registros, JsonNode nodo, String tipo,
                         String campoFecha, Set<String> permitidos) {
        if (nodo == null || nodo.isNull() || nodo.isMissingNode()) return;

        if (nodo.isArray()) {
            nodo.forEach(registro -> agregarRegistro(registros, registro, tipo, campoFecha, permitidos));
        } else {
            agregarRegistro(registros, nodo, tipo, campoFecha, permitidos);
        }
    }

    private void agregarRegistro(List<Registro> registros, JsonNode nodo, String tipo,
                                 String campoFecha, Set<String> permitidos) {
        if (!nodo.isObject() || nodo.isEmpty()) return;

        String id = nodo.path("id").asText("No disponible");
        String fecha = nodo.path(campoFecha).asText("No disponible");
        List<Campo> campos = new ArrayList<>();

        nodo.properties().stream()
                .sorted(Map.Entry.comparingByKey())
                .forEach(campo -> {
                    String nombre = campo.getKey();

                    if (!permitido(tipo, nombre, permitidos)) return;

                    String valor = compactar(campo.getValue());

                    if (!valor.isBlank()) {
                        campos.add(new Campo(nombre, valor, campo.getValue().isBoolean()));
                    }
                });

        registros.add(new Registro(id, tipo, fecha, List.copyOf(campos)));
    }

    private boolean permitido(String tipo, String nombre, Set<String> permitidos) {
        return permitidos.contains(nombre)
                || (tipo.equals("Anamnesis") && (nombre.startsWith("descripcion")
                || nombre.startsWith("familiar") || nombre.startsWith("sistema")))
                || (tipo.equals("Examen físico") && nombre.startsWith("descripcion"));
    }

    private String compactar(JsonNode nodo) {
        if (nodo == null || nodo.isNull() || nodo.isMissingNode()) return "";

        if (nodo.isTextual()) {
            return nodo.asText().replaceAll("\\s+", " ").trim();
        }

        if (nodo.isBoolean()) {
            return nodo.asBoolean() ? "marcado" : "no marcado";
        }

        if (nodo.isArray()) {
            StringJoiner valores = new StringJoiner(" | ");

            nodo.forEach(elemento -> {
                String valor = compactar(elemento);
                if (!valor.isBlank()) valores.add(valor);
            });

            return valores.toString();
        }

        if (nodo.isObject()) {
            StringJoiner valores = new StringJoiner("; ");

            nodo.properties().stream()
                    .sorted(Map.Entry.comparingByKey())
                    .forEach(campo -> {
                        String valor = compactar(campo.getValue());

                        if (!valor.isBlank()) {
                            valores.add(etiqueta(campo.getKey()) + ": " + valor);
                        }
                    });

            return valores.toString();
        }

        return nodo.asText();
    }

    private String etiqueta(String nombre) {
        return ETIQUETAS.getOrDefault(nombre,
                nombre.replaceAll("([a-z])([A-Z])", "$1 $2").toLowerCase(Locale.ROOT));
    }

    private boolean contiene(String texto, String... palabras) {
        return Arrays.stream(palabras).anyMatch(texto::contains);
    }

    private String normalizar(String texto) {
        return Normalizer.normalize(texto.toLowerCase(Locale.ROOT), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "");
    }
}