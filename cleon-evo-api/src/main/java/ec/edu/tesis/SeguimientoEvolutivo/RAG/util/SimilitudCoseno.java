package ec.edu.tesis.SeguimientoEvolutivo.RAG.util;

public final class SimilitudCoseno {

    private SimilitudCoseno() {
    }

    public static double calcular(float[] vectorA, float[] vectorB) {
        if (vectorA == null || vectorB == null || vectorA.length == 0 || vectorA.length != vectorB.length) {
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

    public static float[] normalizar(float[] vector) {
        if (vector == null || vector.length == 0) {
            throw new IllegalArgumentException("El vector no puede estar vacío");
        }

        double norma = 0.0;

        for (float valor : vector) {
            if (!Float.isFinite(valor)) {
                throw new IllegalArgumentException("El vector contiene valores inválidos");
            }

            norma += (double) valor * valor;
        }

        if (norma == 0.0) {
            throw new IllegalArgumentException("El vector no puede tener norma cero");
        }

        double factor = 1.0 / Math.sqrt(norma);
        float[] normalizado = new float[vector.length];

        for (int i = 0; i < vector.length; i++) {
            normalizado[i] = (float) (vector[i] * factor);
        }

        return normalizado;
    }

    public static double productoEscalar(float[] vectorA, float[] vectorB) {
        if (vectorA == null || vectorB == null || vectorA.length == 0 || vectorA.length != vectorB.length) {
            throw new IllegalArgumentException("Los vectores deben tener la misma dimensión y no estar vacíos");
        }

        double producto = 0.0;

        for (int i = 0; i < vectorA.length; i++) {
            producto += (double) vectorA[i] * vectorB[i];
        }

        return Math.max(-1.0, Math.min(1.0, producto));
    }
}