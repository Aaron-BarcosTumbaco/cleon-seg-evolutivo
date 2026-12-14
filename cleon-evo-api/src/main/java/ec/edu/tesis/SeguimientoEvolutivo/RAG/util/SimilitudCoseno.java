package ec.edu.tesis.SeguimientoEvolutivo.RAG.util;

public final class SimilitudCoseno {

    private SimilitudCoseno() {
    }

    public static double calcular(float[] vectorA, float[] vectorB) {
        if (vectorA == null || vectorB == null || vectorA.length == 0
                || vectorA.length != vectorB.length) {
            throw new IllegalArgumentException("Los vectores deben tener la misma dimensión y no estar vacíos");
        }

        double productoPunto = 0.0;
        double normaA = 0.0;
        double normaB = 0.0;

        for (int i = 0; i < vectorA.length; i++) {
            double a = vectorA[i];
            double b = vectorB[i];

            if (!Double.isFinite(a) || !Double.isFinite(b)) {
                throw new IllegalArgumentException("Los vectores contienen valores inválidos");
            }

            productoPunto += a * b;
            normaA += a * a;
            normaB += b * b;
        }

        if (normaA == 0.0 || normaB == 0.0) {
            return 0.0;
        }

        double similitud = productoPunto / (Math.sqrt(normaA) * Math.sqrt(normaB));

        return Math.max(-1.0, Math.min(1.0, similitud));
    }
}