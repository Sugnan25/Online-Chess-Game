package com.chessarena.chess;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ChessBoardTest {

    @Test
    void initialPositionHasTwentyLegalMoves() {
        ChessBoard board = new ChessBoard();
        List<Move> moves = board.generateLegalMoves();
        assertEquals(20, moves.size());
        assertFalse(board.inCheck());
        assertFalse(board.isGameOver());
    }

    @Test
    void foolsMateIsCheckmate() {
        ChessBoard board = new ChessBoard();
        assertNotNull(board.makeMove(ChessBoard.squareToIndex("f2"), ChessBoard.squareToIndex("f3"), null));
        assertNotNull(board.makeMove(ChessBoard.squareToIndex("e7"), ChessBoard.squareToIndex("e5"), null));
        assertNotNull(board.makeMove(ChessBoard.squareToIndex("g2"), ChessBoard.squareToIndex("g4"), null));
        Move mate = board.makeMove(ChessBoard.squareToIndex("d8"), ChessBoard.squareToIndex("h4"), null);
        assertNotNull(mate);
        assertEquals("Qh4#", mate.getSan());
        assertTrue(board.isCheckmate());
        assertTrue(board.isGameOver());
    }

    @Test
    void castlingMovesBothKingAndRook() {
        ChessBoard board = new ChessBoard("r3k2r/pppppppp/8/8/8/8/PPPPPPPP/R3K2R w KQkq - 0 1");
        Move castle = board.makeMove(ChessBoard.squareToIndex("e1"), ChessBoard.squareToIndex("g1"), null);
        assertNotNull(castle);
        assertEquals("O-O", castle.getSan());
        assertEquals(PieceType.KING, board.pieceAt(ChessBoard.squareToIndex("g1")).type());
        assertEquals(PieceType.ROOK, board.pieceAt(ChessBoard.squareToIndex("f1")).type());
        assertNull(board.pieceAt(ChessBoard.squareToIndex("e1")));
        assertNull(board.pieceAt(ChessBoard.squareToIndex("h1")));
    }

    @Test
    void enPassantCapturesPassingPawn() {
        ChessBoard board = new ChessBoard();
        board.makeMove(ChessBoard.squareToIndex("e2"), ChessBoard.squareToIndex("e4"), null);
        board.makeMove(ChessBoard.squareToIndex("a7"), ChessBoard.squareToIndex("a6"), null);
        board.makeMove(ChessBoard.squareToIndex("e4"), ChessBoard.squareToIndex("e5"), null);
        board.makeMove(ChessBoard.squareToIndex("d7"), ChessBoard.squareToIndex("d5"), null);

        Move ep = board.makeMove(ChessBoard.squareToIndex("e5"), ChessBoard.squareToIndex("d6"), null);
        assertNotNull(ep);
        assertTrue(ep.isEnPassant());
        assertNull(board.pieceAt(ChessBoard.squareToIndex("d5")));
        assertEquals(PieceType.PAWN, board.pieceAt(ChessBoard.squareToIndex("d6")).type());
    }

    @Test
    void promotionCreatesChosenPiece() {
        ChessBoard board = new ChessBoard("4k3/P7/8/8/8/8/8/4K3 w - - 0 1");
        Move promo = board.makeMove(ChessBoard.squareToIndex("a7"), ChessBoard.squareToIndex("a8"), PieceType.QUEEN);
        assertNotNull(promo);
        assertTrue(promo.isPromotion());
        assertEquals(PieceType.QUEEN, board.pieceAt(ChessBoard.squareToIndex("a8")).type());
        assertTrue(promo.getSan().startsWith("a8=Q"));
    }

    @Test
    void undoRestoresExactPosition() {
        ChessBoard board = new ChessBoard();
        String initialFen = board.fen();
        board.makeMove(ChessBoard.squareToIndex("e2"), ChessBoard.squareToIndex("e4"), null);
        board.makeMove(ChessBoard.squareToIndex("c7"), ChessBoard.squareToIndex("c5"), null);
        board.undo();
        board.undo();
        assertEquals(initialFen, board.fen());
    }

    @Test
    void stalemateAndInsufficientMaterialDetected() {
        ChessBoard stalemate = new ChessBoard("7k/5Q2/6K1/8/8/8/8/8 b - - 0 1");
        assertTrue(stalemate.isStalemate());
        assertTrue(stalemate.isDraw());

        ChessBoard insufficient = new ChessBoard("4k3/8/8/8/8/8/4B3/4K3 w - - 0 1");
        assertTrue(insufficient.isInsufficientMaterial());
    }

    @Test
    void engineAlwaysReturnsLegalMove() {
        ChessBoard board = new ChessBoard();
        ChessEngine engine = new ChessEngine();
        for (String level : List.of("simple", "medium", "hard")) {
            Move move = engine.chooseMove(board, level);
            assertNotNull(move);
            ChessBoard clone = board.copy();
            assertNotNull(clone.makeMove(move.getFrom(), move.getTo(), move.getPromotion()));
        }
    }
}
