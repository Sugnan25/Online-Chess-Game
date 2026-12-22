package com.chessarena.model;

public record Reaction(
        String emoji,
        String text,
        String from,
        long id
) {}
