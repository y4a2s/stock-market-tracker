package com.stocktracker.auth;

import jakarta.servlet.http.HttpSession;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private static final String SESSION_USER = "AUTH_USER";
    private final AuthService auth;

    public AuthController(AuthService auth) {
        this.auth = auth;
    }

    @PostMapping("/register")
    public ResponseEntity<?> register(@RequestBody Credentials body, HttpSession session) {
        try {
            AuthService.User user = auth.register(body.name(), body.email(), body.password());
            session.setAttribute(SESSION_USER, user.email());
            return ResponseEntity.ok(Map.of("name", user.name(), "email", user.email()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody LoginBody body, HttpSession session) {
        try {
            AuthService.User user = auth.authenticate(body.email(), body.password());
            session.setAttribute(SESSION_USER, user.email());
            session.setMaxInactiveInterval(60 * 60 * 12);
            return ResponseEntity.ok(Map.of("name", user.name(), "email", user.email()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(401).body(Map.of("error", e.getMessage()));
        }
    }

    @GetMapping("/me")
    public ResponseEntity<?> me(HttpSession session) {
        Object email = session.getAttribute(SESSION_USER);
        if (email == null) return ResponseEntity.status(401).body(Map.of("error", "Not logged in."));
        AuthService.User user = auth.findByEmail(email.toString());
        if (user == null) {
            session.invalidate();
            return ResponseEntity.status(401).body(Map.of("error", "Session expired."));
        }
        return ResponseEntity.ok(Map.of("name", user.name(), "email", user.email()));
    }

    @PostMapping("/logout")
    public ResponseEntity<?> logout(HttpSession session) {
        session.invalidate();
        return ResponseEntity.ok(Map.of("message", "Logged out."));
    }

    public record Credentials(String name, String email, String password) {}
    public record LoginBody(String email, String password) {}
}
