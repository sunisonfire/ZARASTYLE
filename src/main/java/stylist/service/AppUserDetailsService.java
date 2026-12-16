package stylist.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AppUserDetailsService implements UserDetailsService {
    private final JdbcTemplate db;
    private final PasswordEncoder encoder;
    private final String adminUsername;
    private final String adminPassword;

    public AppUserDetailsService(JdbcTemplate db, PasswordEncoder encoder,
            @Value("${stylist.admin.username:admin}") String adminUsername,
            @Value("${stylist.admin.password:}") String adminPassword) {
        this.db = db;
        this.encoder = encoder;
        this.adminUsername = adminUsername;
        this.adminPassword = adminPassword;
    }

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        if (adminPassword != null && !adminPassword.isBlank() && adminUsername.equals(username)) {
            return User.withUsername(adminUsername).password(encoder.encode(adminPassword))
                .roles("ADMIN").build();
        }
        try {
            return db.queryForObject("""
                SELECT email,password_hash,role,enabled FROM app_user WHERE email=?
                """, (rs, row) -> User.withUsername(rs.getString("email"))
                    .password(rs.getString("password_hash"))
                    .roles(rs.getString("role"))
                    .disabled(!rs.getBoolean("enabled"))
                    .build(), username);
        } catch (EmptyResultDataAccessException error) {
            throw new UsernameNotFoundException("No existe una cuenta con esas credenciales.");
        }
    }
}
