package stylist.repository;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import stylist.model.EmbeddingPrenda;

import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Repository
public class EmbeddingRepository {
    private final JdbcTemplate db;
    private final ObjectMapper json;

    public EmbeddingRepository(JdbcTemplate db, ObjectMapper json) {
        this.db = db;
        this.json = json;
    }

    public Map<Integer, String> listarDescripciones(String modelo) {
        return db.query("SELECT id, descripcion FROM embedding WHERE modelo = ?", filas -> {
            Map<Integer, String> documentos = new HashMap<>();
            while (filas.next()) documentos.put(filas.getInt("id"), filas.getString("descripcion"));
            return documentos;
        }, modelo);
    }

    public Map<Integer, Double> buscarPorSimilitud(String modelo, double[] consulta, List<Integer> ids) {
        if (ids == null || ids.isEmpty()) return Map.of();
        String vector = jsonVector(consulta);
        return db.execute((ConnectionCallback<Map<Integer, Double>>) conexion -> {
            String sql = """
                SELECT id, 1 - (vector <=> ?::vector) AS similitud
                FROM embedding
                WHERE modelo = ? AND id = ANY (?)
                ORDER BY vector <=> ?::vector
                """;
            try (PreparedStatement sentencia = conexion.prepareStatement(sql)) {
                sentencia.setString(1, vector);
                sentencia.setString(2, modelo);
                sentencia.setArray(3, conexion.createArrayOf("integer", ids.toArray(Integer[]::new)));
                sentencia.setString(4, vector);
                Map<Integer, Double> puntuaciones = new HashMap<>();
                try (var filas = sentencia.executeQuery()) {
                    while (filas.next()) puntuaciones.put(filas.getInt("id"), filas.getDouble("similitud"));
                }
                return puntuaciones;
            }
        });
    }

    public void guardar(String modelo, List<EmbeddingPrenda> embeddings) throws JsonProcessingException {
        var filas = new ArrayList<Object[]>();
        for (EmbeddingPrenda embedding : embeddings) {
            filas.add(new Object[]{embedding.id(), modelo, embedding.descripcion(), json.writeValueAsString(embedding.vector())});
        }
        db.batchUpdate("""
            INSERT INTO embedding (id,modelo,descripcion,vector) VALUES (?,?,?,?::vector)
            ON CONFLICT (id, modelo) DO UPDATE SET
                descripcion = EXCLUDED.descripcion,
                vector = EXCLUDED.vector
            """, filas);
    }

    private String jsonVector(double[] vector) {
        try {
            return json.writeValueAsString(vector);
        } catch (JsonProcessingException e) {
            throw new IllegalArgumentException("No se pudo convertir la consulta a vector", e);
        }
    }
}
