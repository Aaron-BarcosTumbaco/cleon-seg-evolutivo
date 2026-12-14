package ec.edu.tesis.SeguimientoEvolutivo.RAG.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

@Service
public class FragmentacionService {

    @Value("${rag.dataset.fragmento-palabras:300}")
    private int tamanoFragmento;

    @Value("${rag.dataset.solapamiento-palabras:40}")
    private int solapamiento;

    public List<String> fragmentar(String texto) {
        if (texto == null || texto.isBlank()) {
            return List.of();
        }

        if (tamanoFragmento <= 0 || solapamiento < 0
                || solapamiento >= tamanoFragmento) {
            throw new IllegalStateException(
                    "Configuración de fragmentación inválida"
            );
        }

        String[] palabras = texto.trim().split("\\s+");

        List<String> fragmentos = new ArrayList<>();

        int inicio = 0;

        while (inicio < palabras.length) {
            int fin = Math.min(
                    inicio + tamanoFragmento,
                    palabras.length
            );

            String fragmento = String.join(
                    " ",
                    Arrays.copyOfRange(palabras, inicio, fin)
            );

            fragmentos.add(fragmento);

            if (fin == palabras.length) {
                break;
            }

            inicio = fin - solapamiento;
        }

        return fragmentos;
    }
}