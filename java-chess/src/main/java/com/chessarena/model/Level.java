package com.chessarena.model;

public record Level(
        String id,
        String label,
        String blurb,
        int depth,
        int thinkingMillis,
        int minimumThinkMillis
) {}
