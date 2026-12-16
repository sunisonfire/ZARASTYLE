package stylist.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import stylist.model.Prenda;

import java.util.List;

@Repository
public class CatalogoRepository {
    private final JdbcTemplate db;

    public CatalogoRepository(JdbcTemplate db) {
        this.db = db;
    }

    public boolean estaVacio() {
        return db.queryForObject("SELECT COUNT(*) FROM inventario", Integer.class) == 0;
    }

    public void importar(List<Prenda> prendas) {
        var filas = prendas.stream().map(p -> new Object[] {
            p.id(), p.sku(), p.nombre(), p.seccion(), p.categoria(), p.color(), p.talla(), p.sistema(),
            p.material(), p.pecho(), p.cintura(), p.cadera(), p.largo(), p.entrepierna(), p.ancho(),
            p.fondo(), p.precio(), p.moneda(), p.stock()
        }).toList();
        db.batchUpdate("""
            INSERT INTO inventario (id,sku,nombre,seccion,categoria,color,talla,sistema,material,
                pecho,cintura,cadera,largo,entrepierna,ancho,fondo,precio,moneda,stock)
            VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)
            ON CONFLICT (id) DO NOTHING
            """, filas);
    }

    public List<Prenda> listar() {
        var prendas = db.query("SELECT * FROM inventario ORDER BY id", (r, n) -> new Prenda(
            r.getInt("id"), r.getString("sku"), r.getString("nombre"), r.getString("seccion"),
            r.getString("categoria"), r.getString("color"), r.getString("talla"), r.getString("sistema"),
            r.getString("material"), r.getObject("pecho", Integer.class), r.getObject("cintura", Integer.class),
            r.getObject("cadera", Integer.class), r.getObject("largo", Integer.class),
            r.getObject("entrepierna", Integer.class), r.getObject("ancho", Integer.class),
            r.getObject("fondo", Integer.class), r.getBigDecimal("precio"), r.getString("moneda"), r.getInt("stock"), null, null, null
        ));

        var normalizadas = db.query("""
            SELECT (-v.id)::INTEGER AS id, v.sku, p.name AS nombre, p.section AS seccion,
                   p.category AS categoria, c.color_name AS color, v.size_label AS talla,
                   v.size_system AS sistema, COALESCE(p.material, '') AS material,
                   ROUND(m.bust_cm)::INTEGER AS pecho, ROUND(m.waist_cm)::INTEGER AS cintura,
                   ROUND(m.hip_cm)::INTEGER AS cadera, ROUND(m.length_cm)::INTEGER AS largo,
                   ROUND(m.inseam_cm)::INTEGER AS entrepierna, ROUND(m.width_cm)::INTEGER AS ancho,
                   ROUND(m.depth_cm)::INTEGER AS fondo, v.price AS precio, v.currency AS moneda, v.stock,
                   p.garment_type AS tipo_prenda, image.url AS imagen_url, attributes.text AS atributos
            FROM products p
            JOIN product_colorways c ON c.product_id = p.id
            JOIN product_variants v ON v.colorway_id = c.id
            LEFT JOIN variant_measurements m ON m.variant_id = v.id
            LEFT JOIN LATERAL (
                SELECT '/media/' || pi.id AS url
                FROM product_images pi
                WHERE pi.product_id = p.id
                ORDER BY pi.is_primary DESC, pi.display_order, pi.id
                LIMIT 1
            ) image ON TRUE
            LEFT JOIN LATERAL (
                SELECT concat_ws(' ',
                        p.garment_type, p.material, p.garment_cut, p.pattern, p.style, p.description,
                        c.color_family, c.color_temperature, c.pattern, c.description,
                        string_agg(t.tag, ' ')
                    ) AS text
                FROM product_tags t
                WHERE t.product_id = p.id
            ) attributes ON TRUE
            WHERE p.active = TRUE AND c.active = TRUE AND v.active = TRUE
            ORDER BY p.id, c.id, v.id
            """, (r, n) -> new Prenda(
                r.getInt("id"), r.getString("sku"), r.getString("nombre"), r.getString("seccion"),
                r.getString("categoria"), r.getString("color"), r.getString("talla"), r.getString("sistema"),
                r.getString("material"), r.getObject("pecho", Integer.class), r.getObject("cintura", Integer.class),
                r.getObject("cadera", Integer.class), r.getObject("largo", Integer.class),
                r.getObject("entrepierna", Integer.class), r.getObject("ancho", Integer.class),
                r.getObject("fondo", Integer.class), r.getBigDecimal("precio"), r.getString("moneda"),
                r.getInt("stock"), r.getString("tipo_prenda"), r.getString("imagen_url"), r.getString("atributos")
            ));
        // El inventario CSV solo sirve como respaldo mientras no existan productos administrados.
        // Si el catálogo administrado existe pero todos sus productos están inactivos, devuelve vacío:
        // nunca vuelve a mostrar existencias de demostración como si fueran reales.
        boolean hayCatalogoAdministrado = Boolean.TRUE.equals(
            db.queryForObject("SELECT EXISTS(SELECT 1 FROM products)", Boolean.class));
        return hayCatalogoAdministrado ? List.copyOf(normalizadas) : List.copyOf(prendas);
    }

}
