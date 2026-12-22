package com.chessarena.controller;

import com.chessarena.model.Level;
import com.chessarena.model.PlayerSession;
import com.chessarena.service.GameService;
import com.chessarena.service.SessionService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class GameController {

    private final GameService gameService;
    private final SessionService sessionService;

    public GameController(GameService gameService, SessionService sessionService) {
        this.gameService = gameService;
        this.sessionService = sessionService;
    }

    private PlayerSession currentSession(HttpServletRequest req) {
        return sessionService.getSession(sessionService.extractSessionId(req));
    }

    @GetMapping("/levels")
    public List<Level> levels() {
        return gameService.getLevels();
    }

    @GetMapping("/state")
    public Map<String, Object> state(HttpServletRequest req) {
        return gameService.buildStateJson(currentSession(req));
    }

    @GetMapping(value = "/events", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter events(HttpServletRequest req) {
        PlayerSession session = currentSession(req);
        return sessionService.registerEmitter(session.getSessionId(), gameService.buildStateJson(session));
    }

    @PostMapping("/single-player")
    public Map<String, Object> startSinglePlayer(@RequestBody(required = false) Map<String, Object> body,
                                                 HttpServletRequest req) {
        PlayerSession session = currentSession(req);
        String level = body == null ? "medium" : String.valueOf(body.getOrDefault("level", "medium"));
        String colour = body == null ? "white" : String.valueOf(body.getOrDefault("colour", "white"));
        String name = body == null ? null : (String) body.get("name");
        return gameService.startSinglePlayer(session, level, colour, name);
    }

    @PostMapping("/host")
    public Map<String, Object> host(@RequestBody(required = false) Map<String, Object> body,
                                    HttpServletRequest req) {
        PlayerSession session = currentSession(req);
        String name = body == null ? null : (String) body.get("name");
        return gameService.hostRoom(session, name);
    }

    @PostMapping("/join")
    public Map<String, Object> join(@RequestBody(required = false) Map<String, Object> body,
                                    HttpServletRequest req) {
        PlayerSession session = currentSession(req);
        String code = body == null ? "" : String.valueOf(body.getOrDefault("code", ""));
        String name = body == null ? null : (String) body.get("name");
        return gameService.joinRoom(session, code, name);
    }

    @PostMapping("/join-direct")
    public Map<String, Object> joinDirect(@RequestBody(required = false) Map<String, Object> body,
                                          HttpServletRequest req) {
        PlayerSession session = currentSession(req);
        String code = body == null ? "" : String.valueOf(
                body.containsKey("code") ? body.get("code") : body.getOrDefault("host", ""));
        String name = body == null ? null : (String) body.get("name");
        return gameService.joinRoom(session, code, name);
    }

    @PostMapping("/select")
    public Map<String, Object> select(@RequestBody(required = false) Map<String, Object> body,
                                      HttpServletRequest req) {
        PlayerSession session = currentSession(req);
        int square = -1;
        if (body != null && body.get("square") instanceof Number n) {
            square = n.intValue();
        }
        return gameService.selectSquare(session, square);
    }

    @PostMapping("/move")
    public ResponseEntity<?> move(@RequestBody(required = false) Map<String, Object> body,
                                  HttpServletRequest req) {
        PlayerSession session = currentSession(req);
        int from = (body != null && body.get("from") instanceof Number n) ? n.intValue() : -1;
        int to = (body != null && body.get("to") instanceof Number n) ? n.intValue() : -1;
        String promotion = (body != null && body.get("promotion") != null) ? String.valueOf(body.get("promotion")) : null;
        try {
            return ResponseEntity.ok(gameService.makeMove(session, from, to, promotion));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(Map.of("error", ex.getMessage()));
        }
    }

    @PostMapping("/undo")
    public Map<String, Object> undo(HttpServletRequest req) {
        return gameService.undo(currentSession(req));
    }

    @GetMapping("/hint")
    public Map<String, Object> hint(HttpServletRequest req) {
        return gameService.getHint(currentSession(req));
    }

    @PostMapping("/reaction")
    public Map<String, Object> reaction(@RequestBody(required = false) Map<String, Object> body,
                                        HttpServletRequest req) {
        PlayerSession session = currentSession(req);
        String emoji = body == null ? "♟️" : String.valueOf(body.getOrDefault("emoji", "♟️"));
        String text = (body != null && body.get("text") != null) ? String.valueOf(body.get("text")) : null;
        gameService.sendReaction(session, emoji, text);
        return Map.of("ok", true);
    }

    @PostMapping("/resign")
    public Map<String, Object> resign(HttpServletRequest req) {
        return gameService.resign(currentSession(req));
    }

    @PostMapping("/rematch")
    public Map<String, Object> rematch(HttpServletRequest req) {
        return gameService.rematch(currentSession(req));
    }

    @PostMapping("/leave")
    public Map<String, Object> leave(HttpServletRequest req) {
        return gameService.leave(currentSession(req));
    }
}
