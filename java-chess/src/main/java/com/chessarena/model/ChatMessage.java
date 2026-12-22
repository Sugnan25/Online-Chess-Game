package com.chessarena.model;

public record ChatMessage(
        String id,
        String roomId,
        String senderId,
        String senderName,
        String text,
        long timestamp
) {}
