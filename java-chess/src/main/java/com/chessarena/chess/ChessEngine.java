package com.chessarena.chess;

import org.springframework.stereotype.Component;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Fast Negamax + Alpha-Beta chess engine with MVV-LVA move ordering,
 * piece-square tables, opening book, and strict time guard.
 */
@Component
public class ChessEngine {

    private static final int[] PAWN_TABLE = {
            0, 0, 0, 0, 0, 0, 0, 0,
            50, 50, 50, 50, 50, 50, 50, 50,
            10, 10, 20, 30, 30, 20, 10, 10,
            5, 5, 10, 27, 27, 10, 5, 5,
            0, 0, 0, 25, 25, 0, 0, 0,
            5, -5, -10, 0, 0, -10, -5, 5,
            5, 10, 10, -25, -25, 10, 10, 5,
            0, 0, 0, 0, 0, 0, 0, 0
    };

    private static final int[] KNIGHT_TABLE = {
            -50, -40, -30, -30, -30, -30, -40, -50,
            -40, -20, 0, 0, 0, 0, -20, -40,
            -30, 0, 10, 15, 15, 10, 0, -30,
            -30, 5, 15, 20, 20, 15, 5, -30,
            -30, 0, 15, 20, 20, 15, 0, -30,
            -30, 5, 10, 15, 15, 10, 5, -30,
            -40, -20, 0, 5, 5, 0, -20, -40,
            -50, -40, -30, -30, -30, -30, -40, -50
    };

    private static final int[] BISHOP_TABLE = {
            -20, -10, -10, -10, -10, -10, -10, -20,
            -10, 0, 0, 0, 0, 0, 0, -10,
            -10, 0, 5, 10, 10, 5, 0, -10,
            -10, 5, 5, 10, 10, 5, 5, -10,
            -10, 0, 10, 10, 10, 10, 0, -10,
            -10, 10, 10, 10, 10, 10, 10, -10,
            -10, 5, 0, 0, 0, 0, 5, -10,
            -20, -10, -10, -10, -10, -10, -10, -20
    };

    private static final int[] ROOK_TABLE = {
            0, 0, 0, 0, 0, 0, 0, 0,
            5, 10, 10, 10, 10, 10, 10, 5,
            -5, 0, 0, 0, 0, 0, 0, -5,
            -5, 0, 0, 0, 0, 0, 0, -5,
            -5, 0, 0, 0, 0, 0, 0, -5,
            -5, 0, 0, 0, 0, 0, 0, -5,
            -5, 0, 0, 0, 0, 0, 0, -5,
            0, 0, 0, 5, 5, 0, 0, 0
    };

    private static final int[] QUEEN_TABLE = {
            -20, -10, -10, -5, -5, -10, -10, -20,
            -10, 0, 0, 0, 0, 0, 0, -10,
            -10, 0, 5, 5, 5, 5, 0, -10,
            -5, 0, 5, 5, 5, 5, 0, -5,
            0, 0, 5, 5, 5, 5, 0, -5,
            -10, 5, 5, 5, 5, 5, 0, -10,
            -10, 0, 5, 0, 0, 0, 0, -10,
            -20, -10, -10, -5, -5, -10, -10, -20
    };

    private static final Map<String, List<String>> BOOK_MOVES = Map.of(
            "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1", List.of("e2e4", "d2d4", "g1f3", "c2c4"),
            "rnbqkbnr/pppppppp/8/8/4P3/8/PPPP1PPP/RNBQKBNR b KQkq e3 0 1", List.of("e7e5", "c7c5", "e7e6", "c7c6", "g8f6"),
            "rnbqkbnr/pppppppp/8/8/3P4/8/PPP1PPPP/RNBQKBNR b KQkq d3 0 1", List.of("d7d5", "g8f6", "e7e6", "g7g6"),
            "rnbqkbnr/pppp1ppp/8/4p3/4P3/8/PPPP1PPP/RNBQKBNR w KQkq e6 0 2", List.of("g1f3", "f1c4", "b1c3"),
            "rnbqkbnr/pp1ppppp/8/2p5/4P3/8/PPPP1PPP/RNBQKBNR w KQkq c6 0 2", List.of("g1f3", "b1c3", "c2c3")
    );

    public int evaluate(ChessBoard board) {
        if (board.isCheckmate()) {
            return -99999;
        }
        if (board.isDraw()) {
            return 0;
        }

        int score = 0;
        for (int i = 0; i < 64; i++) {
            Piece p = board.pieceAt(i);
            if (p == null) continue;
            int r = i >> 3;
            int c = i & 7;
            int tableIdx = p.color() == Color.WHITE ? i : (7 - r) * 8 + c;
            int pieceVal = p.type().getEngineValue() + tableValue(p.type(), tableIdx);
            score += p.color() == Color.WHITE ? pieceVal : -pieceVal;
        }
        return board.getTurn() == Color.WHITE ? score : -score;
    }

    private int tableValue(PieceType type, int idx) {
        return switch (type) {
            case PAWN -> PAWN_TABLE[idx];
            case KNIGHT -> KNIGHT_TABLE[idx];
            case BISHOP -> BISHOP_TABLE[idx];
            case ROOK -> ROOK_TABLE[idx];
            case QUEEN -> QUEEN_TABLE[idx];
            case KING -> 0;
        };
    }

    public Move chooseMove(ChessBoard sourceBoard, String level) {
        ChessBoard board = sourceBoard.copy();
        List<Move> legalMoves = board.generateLegalMoves();
        if (legalMoves.isEmpty()) return null;
        if (legalMoves.size() == 1) return legalMoves.get(0);

        ThreadLocalRandom rng = ThreadLocalRandom.current();

        // 1. Opening book instant response
        List<String> book = BOOK_MOVES.get(board.fen());
        if (book != null && !book.isEmpty()) {
            List<Move> matches = new ArrayList<>();
            for (Move m : legalMoves) {
                String uci = m.getFromSquare() + m.getToSquare();
                if (book.contains(uci)) {
                    matches.add(m);
                }
            }
            if (!matches.isEmpty()) {
                return matches.get(rng.nextInt(matches.size()));
            }
        }

        // 2. Casual randomness for Beginner level
        if ("simple".equalsIgnoreCase(level) && rng.nextDouble() < 0.35) {
            return legalMoves.get(rng.nextInt(legalMoves.size()));
        }

        int depth = switch (level == null ? "medium" : level.toLowerCase()) {
            case "hard" -> 3;
            case "simple" -> 1;
            default -> 2;
        };

        long startMs = System.currentTimeMillis();
        long budgetMs = "hard".equalsIgnoreCase(level) ? 350L : 220L;

        orderMoves(legalMoves);

        Move bestMove = legalMoves.get(0);
        int bestScore = Integer.MIN_VALUE / 2;
        int alpha = Integer.MIN_VALUE / 2;
        int beta = Integer.MAX_VALUE / 2;

        for (Move m : legalMoves) {
            if (System.currentTimeMillis() - startMs > budgetMs) {
                break;
            }
            board.makeMoveFast(m);
            int score = -negamax(board, depth - 1, -beta, -alpha, startMs, budgetMs);
            board.undoFast();

            int noise = switch (level == null ? "medium" : level.toLowerCase()) {
                case "simple" -> rng.nextInt(-20, 21);
                case "medium" -> rng.nextInt(-6, 7);
                default -> 0;
            };
            int adjusted = score + noise;
            if (adjusted > bestScore) {
                bestScore = adjusted;
                bestMove = m;
            }
            if (score > alpha) {
                alpha = score;
            }
        }
        return bestMove;
    }

    private int negamax(ChessBoard board, int depth, int alpha, int beta, long startMs, long budgetMs) {
        if (depth <= 0 || board.isGameOver() || (System.currentTimeMillis() - startMs > budgetMs)) {
            return evaluate(board);
        }

        List<Move> moves = board.generateLegalMoves();
        if (moves.isEmpty()) {
            return board.inCheck() ? -(99999 + depth) : 0;
        }
        orderMoves(moves);

        int max = Integer.MIN_VALUE / 2;
        for (Move m : moves) {
            board.makeMoveFast(m);
            int score = -negamax(board, depth - 1, -beta, -alpha, startMs, budgetMs);
            board.undoFast();

            if (score > max) max = score;
            if (score > alpha) alpha = score;
            if (alpha >= beta) break;
        }
        return max;
    }

    private void orderMoves(List<Move> moves) {
        moves.sort((a, b) -> Integer.compare(moveScore(b), moveScore(a)));
    }

    private int moveScore(Move m) {
        int score = 0;
        if (m.getCaptured() != null) {
            score += m.getCaptured().getEngineValue() * 10 - m.getPiece().getEngineValue();
        }
        if (m.getPromotion() != null) {
            score += 800;
        }
        return score;
    }
}
