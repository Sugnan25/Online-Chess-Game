package com.chessarena.chess;

public enum PieceType {
    PAWN('p', "pawn", 100, 1),
    KNIGHT('n', "knight", 320, 3),
    BISHOP('b', "bishop", 335, 3),
    ROOK('r', "rook", 500, 5),
    QUEEN('q', "queen", 950, 9),
    KING('k', "king", 20000, 0);

    private final char code;
    private final String name;
    private final int engineValue;
    private final int materialValue;

    PieceType(char code, String name, int engineValue, int materialValue) {
        this.code = code;
        this.name = name;
        this.engineValue = engineValue;
        this.materialValue = materialValue;
    }

    public char getCode() {
        return code;
    }

    public char getUpperCode() {
        return Character.toUpperCase(code);
    }

    public String getDisplayName() {
        return name;
    }

    public int getEngineValue() {
        return engineValue;
    }

    public int getMaterialValue() {
        return materialValue;
    }

    public static PieceType fromCode(char code) {
        return switch (Character.toLowerCase(code)) {
            case 'p' -> PAWN;
            case 'n' -> KNIGHT;
            case 'b' -> BISHOP;
            case 'r' -> ROOK;
            case 'q' -> QUEEN;
            case 'k' -> KING;
            default -> null;
        };
    }

    public static PieceType fromString(String s) {
        if (s == null || s.isBlank()) {
            return null;
        }
        return fromCode(s.trim().charAt(0));
    }
}
