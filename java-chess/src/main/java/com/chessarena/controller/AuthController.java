package com.chessarena.controller;

import com.chessarena.model.PlayerSession;
import com.chessarena.model.UserAccount;
import com.chessarena.service.AuthService;
import com.chessarena.service.GameService;
import com.chessarena.service.SessionService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final SessionService sessionService;
    private final GameService gameService;

    public AuthController(AuthService authService, SessionService sessionService, GameService gameService) {
        this.authService = authService;
        this.sessionService = sessionService;
        this.gameService = gameService;
    }

    private PlayerSession currentSession(HttpServletRequest req) {
        return sessionService.getSession(sessionService.extractSessionId(req));
    }

    @PostMapping("/register")
    public ResponseEntity<?> register(@RequestBody(required = false) Map<String, Object> body) {
        try {
            String username = body == null ? "" : String.valueOf(body.getOrDefault("username", ""));
            String email = body == null ? "" : String.valueOf(body.getOrDefault("email", ""));
            String password = body == null ? "" : String.valueOf(body.getOrDefault("password", ""));
            return ResponseEntity.ok(authService.register(username, email, password));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(Map.of("error", ex.getMessage()));
        }
    }

    @PostMapping("/verify")
    public ResponseEntity<?> verify(@RequestBody(required = false) Map<String, Object> body, HttpServletRequest req) {
        try {
            PlayerSession session = currentSession(req);
            String email = body == null ? "" : String.valueOf(body.getOrDefault("email", ""));
            String username = body == null ? "" : String.valueOf(body.getOrDefault("username", ""));
            String code = body == null ? "" : String.valueOf(body.getOrDefault("code", ""));
            Map<String, Object> res = authService.verify(session, email, username, code);
            gameService.broadcastUpdate(session);
            return ResponseEntity.ok(res);
        } catch (NoSuchElementException ex) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", ex.getMessage()));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(Map.of("error", ex.getMessage()));
        }
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody(required = false) Map<String, Object> body, HttpServletRequest req) {
        try {
            PlayerSession session = currentSession(req);
            String query = body == null ? "" : String.valueOf(body.getOrDefault("usernameOrEmail", ""));
            String password = body == null ? "" : String.valueOf(body.getOrDefault("password", ""));
            Map<String, Object> res = authService.login(session, query, password);
            if (Boolean.TRUE.equals(res.get("ok"))) {
                gameService.broadcastUpdate(session);
            }
            return ResponseEntity.ok(res);
        } catch (NoSuchElementException ex) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", ex.getMessage()));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(Map.of("error", ex.getMessage()));
        }
    }

    @GetMapping("/me")
    public Map<String, Object> me(HttpServletRequest req) {
        PlayerSession session = currentSession(req);
        UserAccount user = authService.getCurrentUser(session.getSessionId());
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("ok", true);
        res.put("user", authService.toSafeUser(user));
        return res;
    }

    @PostMapping("/logout")
    public Map<String, Object> logout(HttpServletRequest req) {
        PlayerSession session = currentSession(req);
        authService.logout(session);
        gameService.broadcastUpdate(session);
        return Map.of("ok", true);
    }
}
