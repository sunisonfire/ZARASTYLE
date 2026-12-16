package stylist.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import stylist.dto.request.PerfilCuentaDtoRequest;

import java.sql.Array;
import java.sql.PreparedStatement;
import java.util.Arrays;
import java.util.List;

@Repository
public class UsuarioRepository {
    private final JdbcTemplate db;

    public UsuarioRepository(JdbcTemplate db) {
        this.db = db;
    }

    public boolean existe(String email) {
        return Boolean.TRUE.equals(db.queryForObject(
            "SELECT EXISTS(SELECT 1 FROM app_user WHERE email=?)", Boolean.class, email));
    }

    public void crear(String email, String passwordHash) {
        db.update("INSERT INTO app_user(email,password_hash,role) VALUES(?,?,'USER')", email, passwordHash);
    }

    public PerfilCuentaDtoRequest obtenerPerfil(String email) {
        return db.query("""
            SELECT p.height_cm,p.bust_cm,p.waist_cm,p.hip_cm,p.usual_top_size,p.usual_bottom_size,
                   p.size_system,p.skin_tone,p.body_type,p.undertone,p.color_season,p.preferred_colors,
                   p.avoided_colors,p.favorite_styles,p.avoided_garments,p.budget_min,p.budget_max,p.budget_currency,
                   p.preferred_fit,p.profile_notes
            FROM app_user u LEFT JOIN user_profile p ON p.user_id=u.id
            WHERE u.email=?
            """, rs -> {
                if (!rs.next()) throw new IllegalArgumentException("No existe la cuenta.");
                return new PerfilCuentaDtoRequest(
                    rs.getBigDecimal("height_cm"), rs.getBigDecimal("bust_cm"),
                    rs.getBigDecimal("waist_cm"), rs.getBigDecimal("hip_cm"),
                    rs.getString("usual_top_size"), rs.getString("usual_bottom_size"),
                    rs.getString("size_system"), rs.getString("skin_tone"), rs.getString("body_type"), rs.getString("undertone"),
                    rs.getString("color_season"), strings(rs.getArray("preferred_colors")),
                    strings(rs.getArray("avoided_colors")), strings(rs.getArray("favorite_styles")),
                    strings(rs.getArray("avoided_garments")), rs.getBigDecimal("budget_min"),
                    rs.getBigDecimal("budget_max"), rs.getString("budget_currency"), rs.getString("preferred_fit"), rs.getString("profile_notes"));
            }, email);
    }

    public void guardarPerfil(String email, PerfilCuentaDtoRequest p) {
        db.execute((org.springframework.jdbc.core.ConnectionCallback<Void>) connection -> {
            try (PreparedStatement ps = connection.prepareStatement("""
                INSERT INTO user_profile (
                    user_id,height_cm,bust_cm,waist_cm,hip_cm,usual_top_size,usual_bottom_size,
                    size_system,skin_tone,body_type,undertone,color_season,preferred_colors,avoided_colors,
                    favorite_styles,avoided_garments,budget_min,budget_max,budget_currency,preferred_fit,profile_notes,updated_at
                )
                SELECT id,?,?,?,?,?,?,?,?,?,?,?,?::text[],?::text[],?::text[],?::text[],?,?,?,?, ?,CURRENT_TIMESTAMP
                FROM app_user WHERE email=?
                ON CONFLICT (user_id) DO UPDATE SET
                    height_cm=EXCLUDED.height_cm,bust_cm=EXCLUDED.bust_cm,waist_cm=EXCLUDED.waist_cm,
                    hip_cm=EXCLUDED.hip_cm,usual_top_size=EXCLUDED.usual_top_size,
                    usual_bottom_size=EXCLUDED.usual_bottom_size,size_system=EXCLUDED.size_system,
                    skin_tone=EXCLUDED.skin_tone,body_type=EXCLUDED.body_type,
                    undertone=EXCLUDED.undertone,color_season=EXCLUDED.color_season,
                    preferred_colors=EXCLUDED.preferred_colors,avoided_colors=EXCLUDED.avoided_colors,
                    favorite_styles=EXCLUDED.favorite_styles,avoided_garments=EXCLUDED.avoided_garments,
                    budget_min=EXCLUDED.budget_min,budget_max=EXCLUDED.budget_max,
                    budget_currency=EXCLUDED.budget_currency,preferred_fit=EXCLUDED.preferred_fit,profile_notes=EXCLUDED.profile_notes,
                    updated_at=CURRENT_TIMESTAMP
                """)) {
                int i=1;
                ps.setBigDecimal(i++,p.estatura()); ps.setBigDecimal(i++,p.pecho());
                ps.setBigDecimal(i++,p.cintura()); ps.setBigDecimal(i++,p.cadera());
                ps.setString(i++,p.tallaSuperior()); ps.setString(i++,p.tallaInferior());
                ps.setString(i++,p.sistemaTalla()); ps.setString(i++,p.tonoPiel());
                ps.setString(i++,p.tipoCuerpo()); ps.setString(i++,p.subtono()); ps.setString(i++,p.colorimetria());
                ps.setArray(i++, connection.createArrayOf("text", safe(p.coloresPreferidos())));
                ps.setArray(i++, connection.createArrayOf("text", safe(p.coloresEvitados())));
                ps.setArray(i++, connection.createArrayOf("text", safe(p.estilosPreferidos())));
                ps.setArray(i++, connection.createArrayOf("text", safe(p.prendasEvitadas())));
                ps.setBigDecimal(i++,p.presupuestoMinimo()); ps.setBigDecimal(i++,p.presupuestoMaximo());
                ps.setString(i++,p.monedaPresupuesto() == null ? "COP" : p.monedaPresupuesto());
                ps.setString(i++,p.ajuste()); ps.setString(i++,p.notas()); ps.setString(i,pEmail(email));
                if (ps.executeUpdate() == 0) throw new IllegalArgumentException("No existe la cuenta.");
            }
            return null;
        });
    }

    private String pEmail(String email) { return email; }
    private String[] safe(List<String> values) { return values == null ? new String[0] : values.stream()
        .filter(v -> v != null && !v.isBlank()).map(String::strip).distinct().toArray(String[]::new); }
    private List<String> strings(Array array) throws java.sql.SQLException {
        if (array == null) return List.of();
        Object value = array.getArray();
        return value instanceof String[] values ? Arrays.asList(values) : List.of();
    }
}
