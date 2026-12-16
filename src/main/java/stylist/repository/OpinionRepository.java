package stylist.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class OpinionRepository {
    private final JdbcTemplate db;

    public OpinionRepository(JdbcTemplate db) {
        this.db = db;
    }

    public void guardar(boolean util) {
        db.update("INSERT INTO opinion (util) VALUES (?)", util);
    }
}
