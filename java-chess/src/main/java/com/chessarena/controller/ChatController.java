package com.chessarena.controller;

import com.chessarena.model.PlayerSession;
import com.chessarena.service.ChatService;
import com.chessarena.service.GameService;
import com.chessarena.service.SessionService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/chat")
public class ChatController {

    private final ChatService chatService;
    private final SessionService sessionService;
    private final GameService gameService;

    public ChatController(ChatService chatService, SessionService sessionService, GameService gameService) {
        this.chatService = chatService;
        this.sessionService = sessionService;
        this.gameService = gameService;
    }

    private PlayerSession currentSession(HttpServletRequest req) {
        return sessionService.getSession(sessionService.extractSessionId(req));
    }

    @PostMapping("/send")
    public ResponseEntity<?> send(@RequestBody(required = false) Map<String, Object> body, HttpServletRequest req) {
        try {
            PlayerSession session = currentSession(req);
            String roomId = body == null ? null : (String) body.get("roomId");
            String text = body == null ? "" : String.valueOf(body.getOrDefault("text", ""));
            Map<String, Object> res = chatService.sendMessage(session, roomId, text);
            if (!session.getRoomCode().isBlank()) {
                gameService.sendReaction(session, "💬", text.trim());
            }
            return ResponseEntity.ok(res);
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(Map.of("error", ex.getMessage()));
        }
    }

    @GetMapping("/messages")
    public Map<String, Object> messages(@RequestParam(required = false) String roomId, HttpServletRequest req) {
        return Map.of("messages", chatService.getMessages(currentSession(req), roomId));
    }
}
