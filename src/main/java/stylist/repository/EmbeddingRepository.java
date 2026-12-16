package stylist.repository;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import stylist.model.EmbeddingPrenda;
import stylist.model.EmbeddingColorway;

import java.sql.PreparedStatement;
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


    public Map<Long, String> listarDescripcionesColorways(String modelo) {
        return db.query("SELECT colorway_id, description FROM product_embeddings WHERE model = ?", filas -> {
            Map<Long, String> documentos = new HashMap<>();
            while (filas.next()) documentos.put(filas.getLong("colorway_id"), filas.getString("description"));
            return documentos;
        }, modelo);
    }

    public List<EmbeddingColorway> listarColorways(List<Long> variantIds) {
        if (variantIds == null || variantIds.isEmpty()) return List.of();
        return db.execute((ConnectionCallback<List<EmbeddingColorway>>) conexion -> {
            String sql = """
                SELECT DISTINCT c.id AS colorway_id,
                    concat_ws(' · ', p.name, p.category, p.garment_type, c.color_name, c.color_family,
                              c.color_temperature, p.material, p.section, p.style, p.garment_cut,
                              p.pattern, c.pattern, p.description, c.description, tags.etiquetas) AS descripcion
                FROM product_variants v
                JOIN product_colorways c ON c.id = v.colorway_id
                JOIN products p ON p.id = c.product_id
                LEFT JOIN LATERAL (
                    SELECT string_agg(t.tag, ' ') AS etiquetas
                    FROM product_tags t
                    WHERE t.product_id = p.id
                ) tags ON TRUE
                WHERE v.id = ANY (?) AND p.active = TRUE AND c.active = TRUE AND v.active = TRUE
                ORDER BY c.id
                """;
            try (PreparedStatement sentencia = conexion.prepareStatement(sql)) {
                sentencia.setArray(1, conexion.createArrayOf("bigint", variantIds.toArray(Long[]::new)));
                var resultados = new ArrayList<EmbeddingColorway>();
                try (var filas = sentencia.executeQuery()) {
                    while (filas.next()) {
                        String descripcion = filas.getString("descripcion");
                        resultados.add(new EmbeddingColorway(
                            filas.getLong("colorway_id"), descripcion, new double[0], hash(descripcion)));
                    }
                }
                return resultados;
            }
        });
    }

    public void guardarColorways(String modelo, List<EmbeddingColorway> embeddings) throws JsonProcessingException {
        var filas = new ArrayList<Object[]>();
        for (EmbeddingColorway embedding : embeddings) {
            filas.add(new Object[]{embedding.id(), modelo, embedding.contentHash(),
                embedding.descripcion(), json.writeValueAsString(embedding.vector())});
        }
        db.batchUpdate("""
            INSERT INTO product_embeddings (colorway_id, model, content_hash, description, embedding)
            VALUES (?, ?, ?, ?, ?::vector)
            ON CONFLICT (colorway_id, model) DO UPDATE SET
                content_hash = EXCLUDED.content_hash,
                description = EXCLUDED.description,
                embedding = EXCLUDED.embedding,
                updated_at = CURRENT_TIMESTAMP
            """, filas);
    }

    public Map<Integer, Double> buscarPorSimilitudColorways(
            String modelo, double[] consulta, List<Long> variantIds) {
        if (variantIds == null || variantIds.isEmpty()) return Map.of();
        String vector = jsonVector(consulta);
        return db.execute((ConnectionCallback<Map<Integer, Double>>) conexion -> {
            String sql = """
                SELECT (-v.id)::INTEGER AS id, 1 - (pe.embedding <=> ?::vector) AS similitud
                FROM product_variants v
                JOIN product_colorways c ON c.id = v.colorway_id
                JOIN product_embeddings pe ON pe.colorway_id = c.id AND pe.model = ?
                WHERE v.id = ANY (?) AND v.active = TRUE
                ORDER BY pe.embedding <=> ?::vector
                """;
            try (PreparedStatement sentencia = conexion.prepareStatement(sql)) {
                sentencia.setString(1, vector);
                sentencia.setString(2, modelo);
                sentencia.setArray(3, conexion.createArrayOf("bigint", variantIds.toArray(Long[]::new)));
                sentencia.setString(4, vector);
                Map<Integer, Double> puntuaciones = new HashMap<>();
                try (var filas = sentencia.executeQuery()) {
                    while (filas.next()) puntuaciones.put(filas.getInt("id"), filas.getDouble("similitud"));
                }
                return puntuaciones;
            }
        });
    }

    private String hash(String text) {
        try {
            var digest = java.security.MessageDigest.getInstance("SHA-256");
            return java.util.HexFormat.of().formatHex(digest.digest(text.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        } catch (java.security.NoSuchAlgorithmException error) {
            throw new IllegalStateException("No fue posible calcular la huella del producto.", error);
        }
    }

    private String jsonVector(double[] vector) {
        try {
            return json.writeValueAsString(vector);
        } catch (JsonProcessingException e) {
            throw new IllegalArgumentException("No se pudo convertir la consulta a vector", e);
        }
    }
}
