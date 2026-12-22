package com.chessarena.chess;

public record Piece(Color color, PieceType type) {

    public char fenChar() {
        char c = type.getCode();
        return color == Color.WHITE ? Character.toUpperCase(c) : c;
    }

    public static Piece fromFenChar(char c) {
        PieceType type = PieceType.fromCode(c);
        if (type == null) {
            return null;
        }
        Color color = Character.isUpperCase(c) ? Color.WHITE : Color.BLACK;
        return new Piece(color, type);
    }
}
