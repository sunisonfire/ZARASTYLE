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
            ON DUPLICATE KEY UPDATE id=inventario.id
            """, filas);
    }

    public List<Prenda> listar() {
        return db.query("SELECT * FROM inventario ORDER BY id", (r, n) -> new Prenda(
            r.getInt("id"), r.getString("sku"), r.getString("nombre"), r.getString("seccion"),
            r.getString("categoria"), r.getString("color"), r.getString("talla"), r.getString("sistema"),
            r.getString("material"), r.getObject("pecho", Integer.class), r.getObject("cintura", Integer.class),
            r.getObject("cadera", Integer.class), r.getObject("largo", Integer.class),
            r.getObject("entrepierna", Integer.class), r.getObject("ancho", Integer.class),
            r.getObject("fondo", Integer.class), r.getBigDecimal("precio"), r.getString("moneda"), r.getInt("stock")
        ));
    }

}
