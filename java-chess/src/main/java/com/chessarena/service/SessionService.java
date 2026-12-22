package com.chessarena.service;

import com.chessarena.model.PlayerSession;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PreDestroy;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.*;
import java.util.concurrent.*;

@Service
public class SessionService {

    private final ConcurrentHashMap<String, PlayerSession> sessions = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Set<SseEmitter>> sseEmitters = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, String> sessionToUser = new ConcurrentHashMap<>();
    private final ObjectMapper objectMapper = new ObjectMapper();

    private final ScheduledExecutorService heartbeatExecutor = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "sse-heartbeat");
        t.setDaemon(true);
        return t;
    });

    public SessionService() {
        // Send keepalive comments every 20 seconds so idle multiplayer rooms never drop
        heartbeatExecutor.scheduleAtFixedRate(this::sendHeartbeats, 20, 20, TimeUnit.SECONDS);
    }

    @PreDestroy
    public void shutdown() {
        heartbeatExecutor.shutdownNow();
    }

    public String extractSessionId(HttpServletRequest req) {
        String sid = req.getHeader("x-session-id");
        if (isValid(sid)) return sid;

        sid = req.getParameter("sessionId");
        if (isValid(sid)) return sid;

        Cookie[] cookies = req.getCookies();
        if (cookies != null) {
            for (Cookie c : cookies) {
                if ("sessionId".equals(c.getName()) && isValid(c.getValue())) {
                    return c.getValue();
                }
            }
        }
        return "default_player";
    }

    private boolean isValid(String s) {
        return s != null && !s.isBlank() && !"undefined".equals(s) && !"null".equals(s);
    }

    public PlayerSession getSession(String sessionId) {
        return sessions.computeIfAbsent(sessionId, PlayerSession::new);
    }

    public PlayerSession findSession(String sessionId) {
        return sessionId == null ? null : sessions.get(sessionId);
    }

    public Set<String> getActiveSessionIds() {
        return sessions.keySet();
    }

    public Optional<PlayerSession> findSessionByName(String name, String excludeSessionId) {
        if (name == null) return Optional.empty();
        for (PlayerSession s : sessions.values()) {
            if (!s.getSessionId().equals(excludeSessionId) && s.getPlayerName().equalsIgnoreCase(name.trim())) {
                return Optional.of(s);
            }
        }
        return Optional.empty();
    }

    public void bindUser(String sessionId, String userId) {
        sessionToUser.put(sessionId, userId);
    }

    public void unbindUser(String sessionId) {
        sessionToUser.remove(sessionId);
    }

    public String getUserId(String sessionId) {
        return sessionToUser.get(sessionId);
    }

    public boolean isUserOnline(String userId) {
        for (Map.Entry<String, String> entry : sessionToUser.entrySet()) {
            if (userId.equals(entry.getValue()) && sessions.containsKey(entry.getKey())) {
                return true;
            }
        }
        return false;
    }

    public SseEmitter registerEmitter(String sessionId, Object initialState) {
        SseEmitter emitter = new SseEmitter(0L); // no timeout
        sseEmitters.computeIfAbsent(sessionId, k -> ConcurrentHashMap.newKeySet()).add(emitter);

        Runnable cleanup = () -> {
            Set<SseEmitter> set = sseEmitters.get(sessionId);
            if (set != null) {
                set.remove(emitter);
                if (set.isEmpty()) sseEmitters.remove(sessionId);
            }
        };
        emitter.onCompletion(cleanup);
        emitter.onTimeout(cleanup);
        emitter.onError(ex -> cleanup.run());

        try {
            String json = objectMapper.writeValueAsString(initialState);
            emitter.send(SseEmitter.event().data(json));
        } catch (IOException ex) {
            cleanup.run();
        }
        return emitter;
    }

    public void pushState(String sessionId, Object statePayload) {
        Set<SseEmitter> set = sseEmitters.get(sessionId);
        if (set == null || set.isEmpty()) return;

        String json;
        try {
            json = objectMapper.writeValueAsString(statePayload);
        } catch (IOException ex) {
            return;
        }

        for (SseEmitter emitter : set) {
            try {
                emitter.send(SseEmitter.event().data(json));
            } catch (IOException ex) {
                set.remove(emitter);
            }
        }
    }

    private void sendHeartbeats() {
        for (Map.Entry<String, Set<SseEmitter>> entry : sseEmitters.entrySet()) {
            Set<SseEmitter> set = entry.getValue();
            for (SseEmitter emitter : set) {
                try {
                    emitter.send(SseEmitter.event().comment("keepalive"));
                } catch (IOException ex) {
                    set.remove(emitter);
                }
            }
        }
    }
}
