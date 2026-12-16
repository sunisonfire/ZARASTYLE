package stylist.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Component
public class GeminiClient {
    private static final String API = "https://generativelanguage.googleapis.com/v1beta/models/";
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(4)).build();
    private final ObjectMapper json;
    private final String key;
    private final String modelo;
    private final String modeloChat;

    public GeminiClient(ObjectMapper json, @Value("${gemini.key}") String key,
                        @Value("${gemini.embedding-model}") String modelo, @Value("${gemini.chat-model}") String modeloChat) {
        this.json = json;
        this.key = key;
        this.modelo = modelo;
        this.modeloChat = modeloChat;
    }

    public boolean configurado() {
        return !key.isBlank();
    }

    public String modeloEmbedding() {
        return modelo;
    }

    public List<double[]> indexar(List<String> textos) throws IOException, InterruptedException {
        var solicitudes = textos.stream().map(texto -> solicitud(texto, "RETRIEVAL_DOCUMENT")).toList();
        var resultados = post(modelo + ":batchEmbedContents", Map.of("requests", solicitudes)).path("embeddings");
        if (resultados.size() != textos.size()) throw new IllegalStateException("Cantidad de embeddings inválida");

        var vectores = new ArrayList<double[]>();
        for (JsonNode resultado : resultados) vectores.add(vector(resultado));
        return vectores;
    }

    public double[] vectorizarConsulta(String consulta) throws IOException, InterruptedException {
        return vector(post(modelo + ":embedContent", solicitud(consulta, "RETRIEVAL_QUERY")).path("embedding"));
    }

    public String generarTexto(String prompt) throws IOException, InterruptedException {
        return post(modeloChat + ":generateContent", Map.of("contents",
            List.of(Map.of("parts", List.of(Map.of("text", prompt))))))
            .path("candidates").path(0).path("content").path("parts").path(0).path("text").asText("").strip();
    }

    private JsonNode post(String ruta, Object body) throws IOException, InterruptedException {
        var req = HttpRequest.newBuilder(URI.create(API + ruta)).timeout(Duration.ofSeconds(7))
            .header("x-goog-api-key", key).header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body))).build();
        var res = http.send(req, HttpResponse.BodyHandlers.ofString());
        if (res.statusCode() != 200) throw new IllegalStateException("Gemini HTTP " + res.statusCode());
        return json.readTree(res.body());
    }

    private Map<String, Object> solicitud(String texto, String tarea) {
        return Map.of("model", "models/" + modelo, "taskType", tarea, "outputDimensionality", 768,
                      "content", Map.of("parts", List.of(Map.of("text", texto))));
    }

    private double[] vector(JsonNode nodo) throws IOException {
        return json.treeToValue(nodo.required("values"), double[].class);
    }

}
