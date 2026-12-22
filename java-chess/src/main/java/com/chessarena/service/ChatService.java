package com.chessarena.service;

import com.chessarena.model.ChatMessage;
import com.chessarena.model.PlayerSession;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

@Service
public class ChatService {

    private final ConcurrentHashMap<String, List<ChatMessage>> roomMessages = new ConcurrentHashMap<>();

    public Map<String, Object> sendMessage(PlayerSession session, String roomId, String text) {
        String clean = text == null ? "" : text.trim();
        if (clean.isEmpty()) {
            throw new IllegalArgumentException("Message cannot be empty.");
        }
        if (clean.length() > 200) {
            clean = clean.substring(0, 200);
        }

        String roomKey = (roomId != null && !roomId.isBlank()) ? roomId
                : (!session.getRoomCode().isBlank() ? session.getRoomCode() : "global_room");

        List<ChatMessage> list = roomMessages.computeIfAbsent(roomKey, k -> new CopyOnWriteArrayList<>());
        ChatMessage msg = new ChatMessage(
                "msg_" + System.currentTimeMillis() + "_" + UUID.randomUUID().toString().substring(0, 4),
                roomKey,
                session.getSessionId(),
                session.getPlayerName(),
                clean,
                System.currentTimeMillis()
        );
        list.add(msg);
        while (list.size() > 50) {
            list.remove(0);
        }

        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("ok", true);
        resp.put("message", msg);
        resp.put("messages", new ArrayList<>(list));
        return resp;
    }

    public List<ChatMessage> getMessages(PlayerSession session, String roomId) {
        String roomKey = (roomId != null && !roomId.isBlank()) ? roomId
                : (!session.getRoomCode().isBlank() ? session.getRoomCode() : "global_room");
        List<ChatMessage> list = roomMessages.get(roomKey);
        return list == null ? List.of() : new ArrayList<>(list);
    }
}
