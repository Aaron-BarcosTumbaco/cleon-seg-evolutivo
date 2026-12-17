package ec.edu.tesis.SeguimientoEvolutivo.RAG.util;

import java.text.Normalizer;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

public final class ConsultaRag {

    private static final Pattern ACENTOS = Pattern.compile("\\p{M}");
    private static final Pattern SEPARADORES = Pattern.compile("[^a-z0-9]+");
    private static final String EXPRESION_CASOS = "(?:mtsamples|casos? (?:clinicos? )?(?:externos?|similares|de otros pacientes)|casos clinicos|en casos(?: clinicos)? de|ejemplos? (?:clinicos?|de casos(?: clinicos)?|de otros pacientes)|transcripciones clinicas)";
    private static final Pattern CASOS = Pattern.compile("\\b(?:" + EXPRESION_CASOS + "|(?:busca|buscame|muestra|muestrame|dame|encuentra|recupera|que) (?:los |algunos )?casos de)\\b");
    private static final Pattern EXCLUSION = Pattern.compile("\\b(?:sin|no (?:uses|incluyas|muestres|busques|quiero|necesito|consultes)) (?:los |las )?" + EXPRESION_CASOS + "\\b");

    private ConsultaRag() {}

    public enum Tema {
        HIPERTENSION("hipertens\\w*|antihipertens\\w*|hypertension|hypertensive|antihypertens\\w*|high blood pressure|presion arterial|tension arterial"),
        DIABETES("diabetes|diabet\\w*|antidiabet\\w*|diabetic"),
        FIEBRE("fiebre|febril\\w*|afebril\\w*|hipertermia|fever|febrile|afebrile|hyperthermia"),
        APENDICITIS("apendicitis|appendicitis"),
        RINITIS_ALERGICA("rinitis alergica|allergic rhinitis|hay fever"),
        INSUFICIENCIA_CARDIACA("insuficiencia cardiaca|heart failure");

        private final Pattern patron;

        Tema(String expresion) {
            this.patron = Pattern.compile("\\b(?:" + expresion + ")\\b");
        }
    }

    public static boolean solicitaCasosExternos(String pregunta) {
        String texto = normalizar(pregunta);
        return CASOS.matcher(texto).find() && !EXCLUSION.matcher(texto).find();
    }

    public static Set<Tema> temas(String texto) {
        String normalizado = normalizar(texto);
        Set<Tema> encontrados = EnumSet.noneOf(Tema.class);

        for (Tema tema : Tema.values()) {
            if (tema.patron.matcher(normalizado).find()) {
                encontrados.add(tema);
            }
        }

        return Set.copyOf(encontrados);
    }

    public static Tema temaUnico(String pregunta) {
        Set<Tema> encontrados = temas(pregunta);
        return encontrados.size() == 1 ? encontrados.iterator().next() : null;
    }

    private static String normalizar(String texto) {
        if (texto == null || texto.isBlank()) return "";
        String sinAcentos = ACENTOS.matcher(Normalizer.normalize(texto.toLowerCase(Locale.ROOT), Normalizer.Form.NFD)).replaceAll("");
        return SEPARADORES.matcher(sinAcentos).replaceAll(" ").trim();
    }
}
