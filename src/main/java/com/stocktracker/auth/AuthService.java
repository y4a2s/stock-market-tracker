package com.stocktracker.auth;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.Locale;
import java.util.regex.Pattern;

@Service
public class AuthService {
    private static final Pattern EMAIL = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    private final JdbcTemplate jdbc;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

    public AuthService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public User register(String name, String email, String password) {
        String cleanName = name == null ? "" : name.trim();
        String cleanEmail = normalizeEmail(email);
        if (cleanName.length() < 2 || cleanName.length() > 80) {
            throw new IllegalArgumentException("Name must be between 2 and 80 characters.");
        }
        if (!EMAIL.matcher(cleanEmail).matches()) {
            throw new IllegalArgumentException("Enter a valid email address.");
        }
        if (password == null || password.length() < 8 || password.length() > 72) {
            throw new IllegalArgumentException("Password must be 8–72 characters.");
        }
        if (exists(cleanEmail)) throw new IllegalArgumentException("An account with this email already exists.");

        jdbc.update("INSERT INTO app_users(name,email,password_hash) VALUES(?,?,?)",
                cleanName, cleanEmail, encoder.encode(password));
        return findByEmail(cleanEmail);
    }

    public User authenticate(String email, String password) {
        User user = findByEmail(normalizeEmail(email));
        if (user == null || password == null || !encoder.matches(password, user.passwordHash())) {
            throw new IllegalArgumentException("Invalid email or password.");
        }
        return user;
    }

    public User findByEmail(String email) {
        var rows = jdbc.query("SELECT id,name,email,password_hash FROM app_users WHERE email=?",
                (rs, row) -> new User(rs.getLong("id"), rs.getString("name"), rs.getString("email"), rs.getString("password_hash")),
                normalizeEmail(email));
        return rows.isEmpty() ? null : rows.get(0);
    }

    private boolean exists(String email) {
        Integer count = jdbc.queryForObject("SELECT COUNT(*) FROM app_users WHERE email=?", Integer.class, email);
        return count != null && count > 0;
    }

    private String normalizeEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }

    public record User(long id, String name, String email, String passwordHash) {}
}
