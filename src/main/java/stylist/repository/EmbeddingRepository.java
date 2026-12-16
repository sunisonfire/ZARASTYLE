package stylist.repository;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import stylist.model.EmbeddingPrenda;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

@Repository
public class EmbeddingRepository {
    private final JdbcTemplate db;
    private final ObjectMapper json;

    public EmbeddingRepository(JdbcTemplate db, ObjectMapper json) {
        this.db = db;
        this.json = json;
    }

    public List<EmbeddingPrenda> listar(String modelo) {
        return db.query("SELECT id, descripcion, vector::text AS vector FROM embedding WHERE modelo = ?", (fila, numero) -> {
            try {
                var valor = json.readTree(fila.getString("vector"));
                // H2 guarda un parámetro JDBC de texto como una cadena dentro de la columna JSON.
                if (valor.isTextual()) valor = json.readTree(valor.textValue());
                return new EmbeddingPrenda(fila.getInt("id"), fila.getString("descripcion"),
                    json.treeToValue(valor, double[].class));
            } catch (JsonProcessingException e) {
                throw new SQLException("Embedding almacenado inválido", e);
            }
        }, modelo);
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
}
