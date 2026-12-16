package stylist.service.impl;

import org.springframework.stereotype.Component;
import stylist.model.Prenda;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;

/**
 * Recuperación léxica basada en el ejercicio de vocabulario, frecuencia y coseno.
 * El vocabulario se construye por consulta para que todos los vectores comparados
 * tengan exactamente las mismas dimensiones, sin persistir dimensiones inestables.
 */
@Component
class MotorFrecuencia {
    private static final Set<String> STOPWORDS = Set.of(
        "a", "al", "algo", "algunas", "algunos", "ante", "antes", "como", "con", "contra",
        "cual", "cuando", "de", "del", "desde", "donde", "durante", "e", "el", "ella",
        "ellas", "ello", "ellos", "en", "entre", "era", "erais", "eran", "eras", "eres",
        "es", "esa", "esas", "ese", "eso", "esos", "esta", "estaba", "estaban", "estado",
        "estais", "estamos", "estan", "estar", "estas", "este", "esto", "estos", "fue",
        "fueron", "ha", "habeis", "habia", "habian", "han", "has", "hasta", "hay", "la",
        "las", "le", "les", "lo", "los", "mas", "me", "mi", "mis", "mucho", "muy", "no",
        "nos", "nuestra", "nuestras", "nuestro", "nuestros", "o", "os", "otra", "otras",
        "otro", "otros", "para", "pero", "poco", "por", "porque", "que", "quien", "se",
        "sea", "seais", "sean", "ser", "si", "sin", "sobre", "sois", "somos", "son",
        "su", "sus", "tambien", "te", "teneis", "tenemos", "tener", "tengo", "ti", "tu",
        "tus", "un", "una", "uno", "unos", "unas", "y", "ya"
    );

    private static final Pattern SEPARADORES = Pattern.compile("[^a-z0-9]+");

    Map<Integer, Double> buscar(String consulta, List<Prenda> prendas) {
        if (consulta == null || consulta.isBlank() || prendas == null || prendas.isEmpty()) return Map.of();

        List<String> documentos = prendas.stream().map(Prenda::descripcion).toList();
        List<List<String>> tokensDocumentos = documentos.stream().map(this::tokenizar).toList();
        List<String> tokensConsulta = tokenizar(consulta);
        if (tokensConsulta.isEmpty()) return Map.of();

        Set<String> vocabulario = new TreeSet<>(tokensConsulta);
        tokensDocumentos.forEach(vocabulario::addAll);
        List<String> terminos = new ArrayList<>(vocabulario);
        double[] vectorConsulta = generarEmbedding(tokensConsulta, terminos);

        Map<Integer, Double> puntuaciones = new java.util.HashMap<>();
        for (int i = 0; i < prendas.size(); i++) {
            double[] vectorDocumento = generarEmbedding(tokensDocumentos.get(i), terminos);
            puntuaciones.put(prendas.get(i).id(), similitudCoseno(vectorConsulta, vectorDocumento));
        }
        return puntuaciones;
    }

    private List<String> tokenizar(String texto) {
        String normalizado = Normalizer.normalize(texto.toLowerCase(Locale.ROOT), Normalizer.Form.NFD)
            .replaceAll("\\p{M}+", "");
        List<String> tokens = new ArrayList<>();
        for (String token : SEPARADORES.split(normalizado)) {
            if (token.length() > 1 && !STOPWORDS.contains(token)) tokens.add(token);
        }
        return tokens;
    }

    private double[] generarEmbedding(List<String> tokens, List<String> vocabulario) {
        double[] vector = new double[vocabulario.size()];
        Map<String, Integer> indices = new java.util.HashMap<>();
        for (int i = 0; i < vocabulario.size(); i++) indices.put(vocabulario.get(i), i);
        for (String token : tokens) {
            Integer indice = indices.get(token);
            if (indice != null) vector[indice]++;
        }
        return vector;
    }

    private double similitudCoseno(double[] a, double[] b) {
        double producto = 0, normaA = 0, normaB = 0;
        for (int i = 0; i < a.length; i++) {
            producto += a[i] * b[i];
            normaA += a[i] * a[i];
            normaB += b[i] * b[i];
        }
        return normaA == 0 || normaB == 0 ? 0 : producto / Math.sqrt(normaA * normaB);
    }
}
