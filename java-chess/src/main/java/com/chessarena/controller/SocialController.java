package com.chessarena.controller;

import com.chessarena.model.PlayerSession;
import com.chessarena.service.GameService;
import com.chessarena.service.SessionService;
import com.chessarena.service.SocialService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.NoSuchElementException;

@RestController
@RequestMapping("/api")
public class SocialController {

    private final SocialService socialService;
    private final SessionService sessionService;
    private final GameService gameService;

    public SocialController(SocialService socialService, SessionService sessionService, GameService gameService) {
        this.socialService = socialService;
        this.sessionService = sessionService;
        this.gameService = gameService;
    }

    private PlayerSession currentSession(HttpServletRequest req) {
        return sessionService.getSession(sessionService.extractSessionId(req));
    }

    @GetMapping("/friends")
    public Map<String, Object> friends(HttpServletRequest req) {
        return Map.of("friends", socialService.getFriends(currentSession(req)));
    }

    @GetMapping("/notifications")
    public Map<String, Object> notifications(HttpServletRequest req) {
        return Map.of("notifications", socialService.getNotifications(currentSession(req)));
    }

    @PostMapping("/friends/request")
    public ResponseEntity<?> request(@RequestBody(required = false) Map<String, Object> body, HttpServletRequest req) {
        try {
            String username = body == null ? "" : String.valueOf(body.getOrDefault("username", ""));
            String msg = socialService.sendFriendRequest(currentSession(req), username);
            return ResponseEntity.ok(Map.of("ok", true, "message", msg));
        } catch (NoSuchElementException ex) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", ex.getMessage()));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(Map.of("error", ex.getMessage()));
        }
    }

    @PostMapping("/friends/respond")
    public Map<String, Object> respond(@RequestBody(required = false) Map<String, Object> body, HttpServletRequest req) {
        String requestId = body == null ? null : (String) body.get("requestId");
        String action = body == null ? "" : String.valueOf(body.getOrDefault("action", "decline"));
        String status = socialService.respondToRequest(currentSession(req), requestId, action);
        return Map.of("ok", true, "status", status);
    }

    @PostMapping("/friends/challenge")
    public Map<String, Object> challenge(@RequestBody(required = false) Map<String, Object> body, HttpServletRequest req) {
        String name = body == null ? null : (String) body.get("name");
        return gameService.createChallengeRoom(currentSession(req), name);
    }
}
