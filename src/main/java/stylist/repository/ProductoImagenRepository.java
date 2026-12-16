package stylist.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import stylist.dto.response.ProductoImagenDtoResponse;

import java.sql.Statement;
import java.util.Optional;

@Repository
public class ProductoImagenRepository {
    private final JdbcTemplate db;

    public ProductoImagenRepository(JdbcTemplate db) {
        this.db = db;
    }

    @Transactional
    public Long guardar(Long productId, String path, String originalName, String contentType,
                        long size, boolean primary) {
        if (primary) db.update("UPDATE product_images SET is_primary=FALSE WHERE product_id=?", productId);
        KeyHolder keys = new GeneratedKeyHolder();
        db.update(connection -> {
            var ps = connection.prepareStatement("""
                INSERT INTO product_images
                    (product_id, storage_path, original_filename, content_type, file_size_bytes, is_primary)
                VALUES (?, ?, ?, ?, ?, ?)
                """, Statement.RETURN_GENERATED_KEYS);
            ps.setLong(1, productId);
            ps.setString(2, path);
            ps.setString(3, originalName);
            ps.setString(4, contentType);
            ps.setLong(5, size);
            ps.setBoolean(6, primary);
            return ps;
        }, keys);
        Number key = keys.getKey();
        if (key == null) throw new IllegalStateException("No fue posible registrar la imagen.");
        return key.longValue();
    }

    public java.util.List<ProductoImagenDtoResponse> listar(Long productId) {
        return db.query("""
            SELECT id, original_filename, content_type, file_size_bytes, is_primary
            FROM product_images WHERE product_id=? ORDER BY display_order, id
            """, (rs, row) -> new ProductoImagenDtoResponse(
                rs.getLong("id"), "/media/" + rs.getLong("id"), rs.getString("original_filename"),
                rs.getString("content_type"), rs.getLong("file_size_bytes"), rs.getBoolean("is_primary")
            ), productId);
    }

    public java.util.List<ImagenGuardada> listarGuardadas(Long productId) {
        return db.query("""
            SELECT id, product_id, storage_path, original_filename, content_type, file_size_bytes, is_primary
            FROM product_images WHERE product_id=? ORDER BY id
            """, (rs, row) -> new ImagenGuardada(
                rs.getLong("id"), rs.getLong("product_id"), rs.getString("storage_path"),
                rs.getString("original_filename"), rs.getString("content_type"),
                rs.getLong("file_size_bytes"), rs.getBoolean("is_primary")
            ), productId);
    }

    public Optional<ImagenGuardada> buscar(Long imageId) {
        var rows = db.query("""
            SELECT id, product_id, storage_path, original_filename, content_type, file_size_bytes, is_primary
            FROM product_images WHERE id=?
            """, (rs, row) -> new ImagenGuardada(
                rs.getLong("id"), rs.getLong("product_id"), rs.getString("storage_path"),
                rs.getString("original_filename"), rs.getString("content_type"),
                rs.getLong("file_size_bytes"), rs.getBoolean("is_primary")
            ), imageId);
        return rows.stream().findFirst();
    }

    public void eliminar(Long imageId) {
        db.update("DELETE FROM product_images WHERE id=?", imageId);
    }

    public record ImagenGuardada(Long id, Long productId, String storagePath,
                                  String originalName, String contentType, long size, boolean primary) {}
}