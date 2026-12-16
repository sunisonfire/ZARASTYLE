package stylist.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;
import stylist.dto.request.ProductoAdminDtoRequest;
import stylist.dto.response.ProductoAdminDtoResponse;

import java.sql.Statement;
import java.util.List;
import java.util.Optional;

@Repository
public class ProductoAdminRepository {
    private final JdbcTemplate db;

    public ProductoAdminRepository(JdbcTemplate db) {
        this.db = db;
    }

    public List<ProductoAdminDtoResponse> listar() {
        return db.query("""
            SELECT id, name, section, category, garment_type, material, garment_cut,
                   pattern, style, description, active
            FROM products ORDER BY updated_at DESC, id DESC
            """, (rs, row) -> cargarProducto(
                rs.getLong("id"), rs.getString("name"), rs.getString("section"),
                rs.getString("category"), rs.getString("garment_type"), rs.getString("material"),
                rs.getString("garment_cut"), rs.getString("pattern"), rs.getString("style"),
                rs.getString("description"), rs.getBoolean("active")
            ));
    }

    public Optional<ProductoAdminDtoResponse> buscar(Long id) {
        var productos = db.query("""
            SELECT id, name, section, category, garment_type, material, garment_cut,
                   pattern, style, description, active
            FROM products WHERE id = ?
            """, (rs, row) -> cargarProducto(
                rs.getLong("id"), rs.getString("name"), rs.getString("section"),
                rs.getString("category"), rs.getString("garment_type"), rs.getString("material"),
                rs.getString("garment_cut"), rs.getString("pattern"), rs.getString("style"),
                rs.getString("description"), rs.getBoolean("active")
            ), id);
        return productos.stream().findFirst();
    }

    public Long crear(ProductoAdminDtoRequest request) {
        return insertarProducto(request);
    }

    public void actualizar(Long id, ProductoAdminDtoRequest request) {
        db.update("""
            UPDATE products SET name=?, section=?, category=?, garment_type=?, material=?,
                garment_cut=?, pattern=?, style=?, description=?, active=?, updated_at=CURRENT_TIMESTAMP
            WHERE id=?
            """, request.nombre(), request.seccion(), request.categoria(), request.tipoPrenda(),
            request.material(), request.corte(), request.patron(), request.estilo(),
            request.descripcion(), activo(request.activo()), id);
        db.update("DELETE FROM product_colorways WHERE product_id=?", id);
        db.update("DELETE FROM product_tags WHERE product_id=?", id);
        insertarDetalles(id, request);
    }

    public void eliminar(Long id) {
        db.update("DELETE FROM products WHERE id=?", id);
    }

    private Long insertarProducto(ProductoAdminDtoRequest request) {
        KeyHolder keys = new GeneratedKeyHolder();
        db.update(connection -> {
            var ps = connection.prepareStatement("""
                INSERT INTO products (name, section, category, garment_type, material, garment_cut,
                    pattern, style, description, active)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """, Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, request.nombre());
            ps.setString(2, request.seccion());
            ps.setString(3, request.categoria());
            ps.setString(4, request.tipoPrenda());
            ps.setString(5, request.material());
            ps.setString(6, request.corte());
            ps.setString(7, request.patron());
            ps.setString(8, request.estilo());
            ps.setString(9, request.descripcion());
            ps.setBoolean(10, activo(request.activo()));
            return ps;
        }, keys);
        Number key = keys.getKey();
        if (key == null) throw new IllegalStateException("No fue posible crear el producto.");
        return key.longValue();
    }

    private void insertarDetalles(Long productId, ProductoAdminDtoRequest request) {
        if (request.etiquetas() != null) {
            for (String tag : request.etiquetas()) {
                if (tag != null && !tag.isBlank()) {
                    db.update("INSERT INTO product_tags(product_id, tag) VALUES (?, ?)",
                        productId, tag.trim());
                }
            }
        }

        if (request.colores() == null) return;
        for (var color : request.colores()) {
            Long colorwayId = insertarColorway(productId, color);
            if (color.variantes() == null) continue;
            for (var variant : color.variantes()) {
                Long variantId = insertarVariante(colorwayId, variant);
                insertarMedidas(variantId, variant.medidas());
            }
        }
    }

    private Long insertarColorway(Long productId, ProductoAdminDtoRequest.ColorwayDto color) {
        KeyHolder keys = new GeneratedKeyHolder();
        db.update(connection -> {
            var ps = connection.prepareStatement("""
                INSERT INTO product_colorways
                    (product_id, color_name, color_family, color_hex, color_temperature, pattern, description, active)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """, Statement.RETURN_GENERATED_KEYS);
            ps.setLong(1, productId);
            ps.setString(2, color.color());
            ps.setString(3, color.familiaColor());
            ps.setString(4, color.hexadecimal());
            ps.setString(5, color.temperatura());
            ps.setString(6, color.patron());
            ps.setString(7, color.descripcion());
            ps.setBoolean(8, activo(color.activo()));
            return ps;
        }, keys);
        Number key = keys.getKey();
        if (key == null) throw new IllegalStateException("No fue posible crear la variación de color.");
        return key.longValue();
    }

    private Long insertarVariante(Long colorwayId, ProductoAdminDtoRequest.VarianteDto variant) {
        KeyHolder keys = new GeneratedKeyHolder();
        db.update(connection -> {
            var ps = connection.prepareStatement("""
                INSERT INTO product_variants
                    (colorway_id, sku, size_label, size_system, price, currency, stock, active)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """, Statement.RETURN_GENERATED_KEYS);
            ps.setLong(1, colorwayId);
            ps.setString(2, variant.sku());
            ps.setString(3, variant.talla());
            ps.setString(4, valor(variant.sistemaTalla(), "EU"));
            ps.setBigDecimal(5, variant.precio());
            ps.setString(6, valor(variant.moneda(), "COP"));
            ps.setInt(7, variant.stock() == null ? 0 : variant.stock());
            ps.setBoolean(8, activo(variant.activo()));
            return ps;
        }, keys);
        Number key = keys.getKey();
        if (key == null) throw new IllegalStateException("No fue posible crear la variante de talla.");
        return key.longValue();
    }

    private void insertarMedidas(Long variantId, ProductoAdminDtoRequest.MedidasDto m) {
        if (m == null) return;
        db.update("""
            INSERT INTO variant_measurements
                (variant_id, bust_cm, waist_cm, hip_cm, length_cm, inseam_cm,
                 shoulder_cm, width_cm, depth_cm, measurement_notes)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """, variantId, m.pecho(), m.cintura(), m.cadera(), m.largo(), m.entrepierna(),
            m.hombros(), m.ancho(), m.fondo(), m.notas());
    }

    private ProductoAdminDtoResponse cargarProducto(
            Long id, String nombre, String seccion, String categoria, String tipo,
            String material, String corte, String patron, String estilo, String descripcion, boolean activo) {
        var colores = db.query("""
            SELECT id, color_name, color_family, color_hex, color_temperature, pattern, description, active
            FROM product_colorways WHERE product_id=? ORDER BY id
            """, (rs, row) -> cargarColorway(
                rs.getLong("id"), rs.getString("color_name"), rs.getString("color_family"),
                rs.getString("color_hex"), rs.getString("color_temperature"), rs.getString("pattern"),
                rs.getString("description"), rs.getBoolean("active")
            ), id);
        var etiquetas = db.query("SELECT tag FROM product_tags WHERE product_id=? ORDER BY tag",
            (rs, row) -> rs.getString("tag"), id);
        return new ProductoAdminDtoResponse(id, nombre, seccion, categoria, tipo, material,
            corte, patron, estilo, descripcion, activo, colores, etiquetas);
    }

    private ProductoAdminDtoResponse.Colorway cargarColorway(
            Long id, String color, String familia, String hex, String temperatura,
            String patron, String descripcion, boolean activo) {
        var variantes = db.query("""
            SELECT v.id, v.sku, v.size_label, v.size_system, v.price, v.currency, v.stock, v.active,
                   m.variant_id AS measurement_variant_id, m.bust_cm, m.waist_cm, m.hip_cm, m.length_cm, m.inseam_cm,
                   m.shoulder_cm, m.width_cm, m.depth_cm, m.measurement_notes
            FROM product_variants v
            LEFT JOIN variant_measurements m ON m.variant_id=v.id
            WHERE v.colorway_id=? ORDER BY v.size_label
            """, (rs, row) -> {
                var medidas = rs.getObject("measurement_variant_id") == null ? null :
                    new ProductoAdminDtoResponse.Medidas(
                        rs.getBigDecimal("bust_cm"), rs.getBigDecimal("waist_cm"),
                        rs.getBigDecimal("hip_cm"), rs.getBigDecimal("length_cm"),
                        rs.getBigDecimal("inseam_cm"), rs.getBigDecimal("shoulder_cm"),
                        rs.getBigDecimal("width_cm"), rs.getBigDecimal("depth_cm"),
                        rs.getString("measurement_notes"));
                return new ProductoAdminDtoResponse.Variante(
                    rs.getLong("id"), rs.getString("sku"), rs.getString("size_label"),
                    rs.getString("size_system"), rs.getBigDecimal("price"), rs.getString("currency"),
                    rs.getInt("stock"), rs.getBoolean("active"), medidas);
            }, id);
        return new ProductoAdminDtoResponse.Colorway(id, color, familia, hex, temperatura,
            patron, descripcion, activo, variantes);
    }

    private boolean activo(Boolean value) {
        return value == null || value;
    }

    private String valor(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
    }
}