package com.chessarena.chess;

public enum Color {
    WHITE('w', "white"),
    BLACK('b', "black");

    private final char code;
    private final String label;

    Color(char code, String label) {
        this.code = code;
        this.label = label;
    }

    public char getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    public Color opposite() {
        return this == WHITE ? BLACK : WHITE;
    }

    public static Color fromCode(char code) {
        return (code == 'b' || code == 'B') ? BLACK : WHITE;
    }
}
