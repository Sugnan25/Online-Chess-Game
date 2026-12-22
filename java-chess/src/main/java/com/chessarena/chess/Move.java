package com.chessarena.chess;

public class Move {

    private final int from;
    private final int to;
    private final PieceType piece;
    private final Color color;
    private final PieceType captured;
    private final PieceType promotion;
    private final String flags;
    private String san;

    public Move(
            int from,
            int to,
            PieceType piece,
            Color color,
            PieceType captured,
            PieceType promotion,
            String flags
    ) {
        this.from = from;
        this.to = to;
        this.piece = piece;
        this.color = color;
        this.captured = captured;
        this.promotion = promotion;
        this.flags = flags == null ? "n" : flags;
        this.san = "";
    }

    public int getFrom() {
        return from;
    }

    public int getTo() {
        return to;
    }

    public PieceType getPiece() {
        return piece;
    }

    public Color getColor() {
        return color;
    }

    public PieceType getCaptured() {
        return captured;
    }

    public PieceType getPromotion() {
        return promotion;
    }

    public String getFlags() {
        return flags;
    }

    public String getSan() {
        return san;
    }

    public void setSan(String san) {
        this.san = san;
    }

    public String getFromSquare() {
        return ChessBoard.indexToSquare(from);
    }

    public String getToSquare() {
        return ChessBoard.indexToSquare(to);
    }

    public boolean isCapture() {
        return captured != null || flags.contains("e");
    }

    public boolean isCastleKingside() {
        return flags.contains("k");
    }

    public boolean isCastleQueenside() {
        return flags.contains("q");
    }

    public boolean isEnPassant() {
        return flags.contains("e");
    }

    public boolean isPromotion() {
        return promotion != null;
    }
}
