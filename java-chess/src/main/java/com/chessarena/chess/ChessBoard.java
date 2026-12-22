package com.chessarena.chess;

import java.util.*;

/**
 * Pure Java FIDE-compliant chess rules engine.
 * Square indexing: 0 = a8, 7 = h8, 56 = a1, 63 = h1.
 */
public class ChessBoard {

    public static final String STARTING_FEN =
            "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1";

    private static final int WK = 1;
    private static final int WQ = 2;
    private static final int BK = 4;
    private static final int BQ = 8;

    private static final int[][] KNIGHT_OFFSETS = {
            {-2, -1}, {-2, 1}, {-1, -2}, {-1, 2},
            {1, -2}, {1, 2}, {2, -1}, {2, 1}
    };
    private static final int[][] BISHOP_DIRS = {{-1, -1}, {-1, 1}, {1, -1}, {1, 1}};
    private static final int[][] ROOK_DIRS = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};
    private static final int[][] QUEEN_DIRS = {
            {-1, -1}, {-1, 1}, {1, -1}, {1, 1},
            {-1, 0}, {1, 0}, {0, -1}, {0, 1}
    };
    private static final PieceType[] PROMO_TYPES = {
            PieceType.QUEEN, PieceType.ROOK, PieceType.BISHOP, PieceType.KNIGHT
    };

    private static final class Snapshot {
        final Piece[] board;
        final Color turn;
        final int castling;
        final int enPassantSquare;
        final int halfMoveClock;
        final int fullMoveNumber;
        final Move move;
        final String positionKey;

        Snapshot(Piece[] board, Color turn, int castling, int enPassantSquare,
                 int halfMoveClock, int fullMoveNumber, Move move, String positionKey) {
            this.board = board;
            this.turn = turn;
            this.castling = castling;
            this.enPassantSquare = enPassantSquare;
            this.halfMoveClock = halfMoveClock;
            this.fullMoveNumber = fullMoveNumber;
            this.move = move;
            this.positionKey = positionKey;
        }
    }

    private Piece[] board = new Piece[64];
    private Color turn = Color.WHITE;
    private int castling = WK | WQ | BK | BQ;
    private int enPassantSquare = -1;
    private int halfMoveClock = 0;
    private int fullMoveNumber = 1;

    private final Deque<Snapshot> history = new ArrayDeque<>();
    private final Map<String, Integer> repetitionCounts = new HashMap<>();

    public ChessBoard() {
        loadFen(STARTING_FEN);
    }

    public ChessBoard(String fen) {
        loadFen(fen);
    }

    public ChessBoard copy() {
        ChessBoard c = new ChessBoard(this.fen());
        c.repetitionCounts.clear();
        c.repetitionCounts.putAll(this.repetitionCounts);
        return c;
    }

    public static String indexToSquare(int idx) {
        if (idx < 0 || idx > 63) {
            return "";
        }
        char file = (char) ('a' + (idx & 7));
        int rank = 8 - (idx >> 3);
        return "" + file + rank;
    }

    public static int squareToIndex(String sq) {
        if (sq == null || sq.length() < 2) {
            return -1;
        }
        int file = Character.toLowerCase(sq.charAt(0)) - 'a';
        int rank = sq.charAt(1) - '0';
        if (file < 0 || file > 7 || rank < 1 || rank > 8) {
            return -1;
        }
        return (8 - rank) * 8 + file;
    }

    public void loadFen(String fen) {
        if (fen == null || fen.isBlank()) {
            throw new IllegalArgumentException("FEN cannot be empty");
        }
        String[] parts = fen.trim().split("\\s+");
        if (parts.length < 4) {
            throw new IllegalArgumentException("Invalid FEN: " + fen);
        }

        Piece[] nextBoard = new Piece[64];
        String[] ranks = parts[0].split("/");
        if (ranks.length != 8) {
            throw new IllegalArgumentException("Invalid FEN ranks: " + fen);
        }
        for (int r = 0; r < 8; r++) {
            int c = 0;
            for (int i = 0; i < ranks[r].length(); i++) {
                char ch = ranks[r].charAt(i);
                if (Character.isDigit(ch)) {
                    c += ch - '0';
                } else {
                    if (c >= 8) {
                        throw new IllegalArgumentException("FEN rank overflow: " + fen);
                    }
                    Piece p = Piece.fromFenChar(ch);
                    if (p == null) {
                        throw new IllegalArgumentException("Invalid FEN piece '" + ch + "'");
                    }
                    nextBoard[r * 8 + c] = p;
                    c++;
                }
            }
            if (c != 8) {
                throw new IllegalArgumentException("Invalid FEN rank width: " + ranks[r]);
            }
        }

        this.board = nextBoard;
        this.turn = Color.fromCode(parts[1].charAt(0));
        this.castling = 0;
        if (parts[2].contains("K")) this.castling |= WK;
        if (parts[2].contains("Q")) this.castling |= WQ;
        if (parts[2].contains("k")) this.castling |= BK;
        if (parts[2].contains("q")) this.castling |= BQ;

        this.enPassantSquare = "-".equals(parts[3]) ? -1 : squareToIndex(parts[3]);
        this.halfMoveClock = parts.length >= 5 ? parseIntSafe(parts[4], 0) : 0;
        this.fullMoveNumber = parts.length >= 6 ? parseIntSafe(parts[5], 1) : 1;

        this.history.clear();
        this.repetitionCounts.clear();
        String key = positionKey();
        this.repetitionCounts.put(key, 1);
    }

    private int parseIntSafe(String s, int fallback) {
        try {
            return Integer.parseInt(s);
        } catch (NumberFormatException ex) {
            return fallback;
        }
    }

    public String fen() {
        StringBuilder sb = new StringBuilder(64);
        for (int r = 0; r < 8; r++) {
            int empty = 0;
            for (int c = 0; c < 8; c++) {
                Piece p = board[r * 8 + c];
                if (p == null) {
                    empty++;
                } else {
                    if (empty > 0) {
                        sb.append(empty);
                        empty = 0;
                    }
                    sb.append(p.fenChar());
                }
            }
            if (empty > 0) {
                sb.append(empty);
            }
            if (r < 7) {
                sb.append('/');
            }
        }
        sb.append(' ').append(turn.getCode()).append(' ');
        if (castling == 0) {
            sb.append('-');
        } else {
            if ((castling & WK) != 0) sb.append('K');
            if ((castling & WQ) != 0) sb.append('Q');
            if ((castling & BK) != 0) sb.append('k');
            if ((castling & BQ) != 0) sb.append('q');
        }
        sb.append(' ').append(enPassantSquare >= 0 ? indexToSquare(enPassantSquare) : '-');
        sb.append(' ').append(halfMoveClock);
        sb.append(' ').append(fullMoveNumber);
        return sb.toString();
    }

    private String positionKey() {
        StringBuilder sb = new StringBuilder(48);
        for (int i = 0; i < 64; i++) {
            Piece p = board[i];
            sb.append(p == null ? '.' : p.fenChar());
        }
        sb.append('|').append(turn.getCode()).append('|').append(castling).append('|').append(enPassantSquare);
        return sb.toString();
    }

    public Piece pieceAt(int idx) {
        if (idx < 0 || idx > 63) {
            return null;
        }
        return board[idx];
    }

    public Color getTurn() {
        return turn;
    }

    public int findKingSquare(Color color) {
        for (int i = 0; i < 64; i++) {
            Piece p = board[i];
            if (p != null && p.type() == PieceType.KING && p.color() == color) {
                return i;
            }
        }
        return -1;
    }

    public boolean isSquareAttacked(int sq, Color byColor) {
        int r = sq >> 3;
        int c = sq & 7;

        // Pawn attacks
        int pawnRow = byColor == Color.WHITE ? r + 1 : r - 1;
        if (pawnRow >= 0 && pawnRow < 8) {
            if (c - 1 >= 0) {
                Piece p = board[pawnRow * 8 + (c - 1)];
                if (p != null && p.color() == byColor && p.type() == PieceType.PAWN) return true;
            }
            if (c + 1 < 8) {
                Piece p = board[pawnRow * 8 + (c + 1)];
                if (p != null && p.color() == byColor && p.type() == PieceType.PAWN) return true;
            }
        }

        // Knight attacks
        for (int[] off : KNIGHT_OFFSETS) {
            int nr = r + off[0];
            int nc = c + off[1];
            if (nr >= 0 && nr < 8 && nc >= 0 && nc < 8) {
                Piece p = board[nr * 8 + nc];
                if (p != null && p.color() == byColor && p.type() == PieceType.KNIGHT) return true;
            }
        }

        // Bishop / Queen diagonal attacks
        for (int[] dir : BISHOP_DIRS) {
            int nr = r + dir[0];
            int nc = c + dir[1];
            while (nr >= 0 && nr < 8 && nc >= 0 && nc < 8) {
                Piece p = board[nr * 8 + nc];
                if (p != null) {
                    if (p.color() == byColor && (p.type() == PieceType.BISHOP || p.type() == PieceType.QUEEN)) {
                        return true;
                    }
                    break;
                }
                nr += dir[0];
                nc += dir[1];
            }
        }

        // Rook / Queen straight attacks
        for (int[] dir : ROOK_DIRS) {
            int nr = r + dir[0];
            int nc = c + dir[1];
            while (nr >= 0 && nr < 8 && nc >= 0 && nc < 8) {
                Piece p = board[nr * 8 + nc];
                if (p != null) {
                    if (p.color() == byColor && (p.type() == PieceType.ROOK || p.type() == PieceType.QUEEN)) {
                        return true;
                    }
                    break;
                }
                nr += dir[0];
                nc += dir[1];
            }
        }

        // King attacks
        for (int[] dir : QUEEN_DIRS) {
            int nr = r + dir[0];
            int nc = c + dir[1];
            if (nr >= 0 && nr < 8 && nc >= 0 && nc < 8) {
                Piece p = board[nr * 8 + nc];
                if (p != null && p.color() == byColor && p.type() == PieceType.KING) return true;
            }
        }

        return false;
    }

    public boolean inCheck() {
        return isInCheck(turn);
    }

    public boolean isInCheck(Color color) {
        int kingSq = findKingSquare(color);
        if (kingSq < 0) {
            return false;
        }
        return isSquareAttacked(kingSq, color.opposite());
    }

    public List<Move> generateLegalMoves() {
        return generateLegalMoves(-1);
    }

    public List<Move> generateLegalMoves(int onlyFromSquare) {
        List<Move> pseudo = generatePseudoLegalMoves(onlyFromSquare);
        List<Move> legal = new ArrayList<>(pseudo.size());
        Color mover = turn;

        for (Move m : pseudo) {
            applyMoveRaw(m, false);
            boolean leavesKingInCheck = isInCheck(mover);
            undoRaw(false);
            if (!leavesKingInCheck) {
                legal.add(m);
            }
        }
        return legal;
    }

    private List<Move> generatePseudoLegalMoves(int onlyFromSquare) {
        List<Move> moves = new ArrayList<>(40);
        int start = onlyFromSquare >= 0 ? onlyFromSquare : 0;
        int end = onlyFromSquare >= 0 ? onlyFromSquare + 1 : 64;

        for (int idx = start; idx < end; idx++) {
            Piece p = board[idx];
            if (p == null || p.color() != turn) continue;

            int r = idx >> 3;
            int c = idx & 7;

            switch (p.type()) {
                case PAWN -> addPawnMoves(moves, idx, r, c, p.color());
                case KNIGHT -> addJumpMoves(moves, idx, r, c, p, KNIGHT_OFFSETS);
                case BISHOP -> addSlidingMoves(moves, idx, r, c, p, BISHOP_DIRS);
                case ROOK -> addSlidingMoves(moves, idx, r, c, p, ROOK_DIRS);
                case QUEEN -> addSlidingMoves(moves, idx, r, c, p, QUEEN_DIRS);
                case KING -> {
                    addJumpMoves(moves, idx, r, c, p, QUEEN_DIRS);
                    addCastlingMoves(moves, idx, p.color());
                }
            }
        }
        return moves;
    }

    private void addPawnMoves(List<Move> moves, int from, int r, int c, Color color) {
        int dir = color == Color.WHITE ? -1 : 1;
        int startRow = color == Color.WHITE ? 6 : 1;
        int promoRow = color == Color.WHITE ? 0 : 7;
        int nextRow = r + dir;

        if (nextRow < 0 || nextRow >= 8) return;

        // Forward single push
        int oneStep = nextRow * 8 + c;
        if (board[oneStep] == null) {
            if (nextRow == promoRow) {
                for (PieceType pt : PROMO_TYPES) {
                    moves.add(new Move(from, oneStep, PieceType.PAWN, color, null, pt, "np"));
                }
            } else {
                moves.add(new Move(from, oneStep, PieceType.PAWN, color, null, null, "n"));
                // Double push
                if (r == startRow) {
                    int twoStep = (r + 2 * dir) * 8 + c;
                    if (board[twoStep] == null) {
                        moves.add(new Move(from, twoStep, PieceType.PAWN, color, null, null, "b"));
                    }
                }
            }
        }

        // Captures & En Passant
        int[] dcList = {-1, 1};
        for (int dc : dcList) {
            int nc = c + dc;
            if (nc < 0 || nc >= 8) continue;
            int to = nextRow * 8 + nc;
            Piece target = board[to];
            if (target != null && target.color() != color) {
                if (nextRow == promoRow) {
                    for (PieceType pt : PROMO_TYPES) {
                        moves.add(new Move(from, to, PieceType.PAWN, color, target.type(), pt, "cp"));
                    }
                } else {
                    moves.add(new Move(from, to, PieceType.PAWN, color, target.type(), null, "c"));
                }
            } else if (to == enPassantSquare) {
                moves.add(new Move(from, to, PieceType.PAWN, color, PieceType.PAWN, null, "e"));
            }
        }
    }

    private void addJumpMoves(List<Move> moves, int from, int r, int c, Piece p, int[][] offsets) {
        for (int[] off : offsets) {
            int nr = r + off[0];
            int nc = c + off[1];
            if (nr < 0 || nr >= 8 || nc < 0 || nc >= 8) continue;
            int to = nr * 8 + nc;
            Piece target = board[to];
            if (target == null) {
                moves.add(new Move(from, to, p.type(), p.color(), null, null, "n"));
            } else if (target.color() != p.color()) {
                moves.add(new Move(from, to, p.type(), p.color(), target.type(), null, "c"));
            }
        }
    }

    private void addSlidingMoves(List<Move> moves, int from, int r, int c, Piece p, int[][] dirs) {
        for (int[] dir : dirs) {
            int nr = r + dir[0];
            int nc = c + dir[1];
            while (nr >= 0 && nr < 8 && nc >= 0 && nc < 8) {
                int to = nr * 8 + nc;
                Piece target = board[to];
                if (target == null) {
                    moves.add(new Move(from, to, p.type(), p.color(), null, null, "n"));
                } else {
                    if (target.color() != p.color()) {
                        moves.add(new Move(from, to, p.type(), p.color(), target.type(), null, "c"));
                    }
                    break;
                }
                nr += dir[0];
                nc += dir[1];
            }
        }
    }

    private void addCastlingMoves(List<Move> moves, int kingSq, Color color) {
        Color opp = color.opposite();
        if (color == Color.WHITE && kingSq == 60) {
            if ((castling & WK) != 0 && board[61] == null && board[62] == null
                    && board[63] != null && board[63].type() == PieceType.ROOK && board[63].color() == Color.WHITE
                    && !isSquareAttacked(60, opp) && !isSquareAttacked(61, opp) && !isSquareAttacked(62, opp)) {
                moves.add(new Move(60, 62, PieceType.KING, Color.WHITE, null, null, "k"));
            }
            if ((castling & WQ) != 0 && board[59] == null && board[58] == null && board[57] == null
                    && board[56] != null && board[56].type() == PieceType.ROOK && board[56].color() == Color.WHITE
                    && !isSquareAttacked(60, opp) && !isSquareAttacked(59, opp) && !isSquareAttacked(58, opp)) {
                moves.add(new Move(60, 58, PieceType.KING, Color.WHITE, null, null, "q"));
            }
        } else if (color == Color.BLACK && kingSq == 4) {
            if ((castling & BK) != 0 && board[5] == null && board[6] == null
                    && board[7] != null && board[7].type() == PieceType.ROOK && board[7].color() == Color.BLACK
                    && !isSquareAttacked(4, opp) && !isSquareAttacked(5, opp) && !isSquareAttacked(6, opp)) {
                moves.add(new Move(4, 6, PieceType.KING, Color.BLACK, null, null, "k"));
            }
            if ((castling & BQ) != 0 && board[3] == null && board[2] == null && board[1] == null
                    && board[0] != null && board[0].type() == PieceType.ROOK && board[0].color() == Color.BLACK
                    && !isSquareAttacked(4, opp) && !isSquareAttacked(3, opp) && !isSquareAttacked(2, opp)) {
                moves.add(new Move(4, 2, PieceType.KING, Color.BLACK, null, null, "q"));
            }
        }
    }

    /**
     * Plays a legal move from/to with optional promotion. Computes full SAN notation.
     * Returns null if illegal.
     */
    public Move makeMove(int from, int to, PieceType promotion) {
        List<Move> legal = generateLegalMoves(from);
        Move chosen = null;
        for (Move m : legal) {
            if (m.getTo() == to) {
                if (m.getPromotion() != null) {
                    PieceType wanted = promotion != null ? promotion : PieceType.QUEEN;
                    if (m.getPromotion() == wanted) {
                        chosen = m;
                        break;
                    }
                } else {
                    chosen = m;
                    break;
                }
            }
        }
        if (chosen == null) {
            return null;
        }
        String sanBase = buildSanBase(chosen);
        applyMoveRaw(chosen, true);
        if (isCheckmate()) {
            chosen.setSan(sanBase + "#");
        } else if (inCheck()) {
            chosen.setSan(sanBase + "+");
        } else {
            chosen.setSan(sanBase);
        }
        return chosen;
    }

    /**
     * Plays a known legal move during AI search (skips SAN formatting for speed).
     */
    public void makeMoveFast(Move m) {
        applyMoveRaw(m, false);
    }

    public Move undo() {
        return undoRaw(true);
    }

    public void undoFast() {
        undoRaw(false);
    }

    private void applyMoveRaw(Move m, boolean trackRepetition) {
        Piece[] prevBoard = Arrays.copyOf(board, 64);
        String prevKey = trackRepetition ? positionKey() : null;
        history.push(new Snapshot(prevBoard, turn, castling, enPassantSquare,
                halfMoveClock, fullMoveNumber, m, prevKey));

        int from = m.getFrom();
        int to = m.getTo();
        Piece moving = board[from];
        board[from] = null;

        if (m.isEnPassant()) {
            int victim = m.getColor() == Color.WHITE ? to + 8 : to - 8;
            board[victim] = null;
        }

        if (m.isCastleKingside()) {
            if (m.getColor() == Color.WHITE) {
                board[61] = board[63];
                board[63] = null;
            } else {
                board[5] = board[7];
                board[7] = null;
            }
        } else if (m.isCastleQueenside()) {
            if (m.getColor() == Color.WHITE) {
                board[59] = board[56];
                board[56] = null;
            } else {
                board[3] = board[0];
                board[0] = null;
            }
        }

        if (m.getPromotion() != null) {
            board[to] = new Piece(m.getColor(), m.getPromotion());
        } else {
            board[to] = moving;
        }

        // Update castling rights
        if (m.getPiece() == PieceType.KING) {
            if (m.getColor() == Color.WHITE) castling &= ~(WK | WQ);
            else castling &= ~(BK | BQ);
        }
        if (from == 63 || to == 63) castling &= ~WK;
        if (from == 56 || to == 56) castling &= ~WQ;
        if (from == 7 || to == 7) castling &= ~BK;
        if (from == 0 || to == 0) castling &= ~BQ;

        // Update en passant target square
        if (m.getFlags().contains("b")) {
            enPassantSquare = m.getColor() == Color.WHITE ? to + 8 : to - 8;
        } else {
            enPassantSquare = -1;
        }

        // Half-move clock
        if (m.getPiece() == PieceType.PAWN || m.isCapture()) {
            halfMoveClock = 0;
        } else {
            halfMoveClock++;
        }

        if (turn == Color.BLACK) {
            fullMoveNumber++;
        }
        turn = turn.opposite();

        if (trackRepetition) {
            String key = positionKey();
            repetitionCounts.merge(key, 1, Integer::sum);
        }
    }

    private Move undoRaw(boolean trackRepetition) {
        if (history.isEmpty()) {
            return null;
        }
        if (trackRepetition) {
            String curKey = positionKey();
            int count = repetitionCounts.getOrDefault(curKey, 0);
            if (count <= 1) {
                repetitionCounts.remove(curKey);
            } else {
                repetitionCounts.put(curKey, count - 1);
            }
        }
        Snapshot snap = history.pop();
        this.board = snap.board;
        this.turn = snap.turn;
        this.castling = snap.castling;
        this.enPassantSquare = snap.enPassantSquare;
        this.halfMoveClock = snap.halfMoveClock;
        this.fullMoveNumber = snap.fullMoveNumber;
        return snap.move;
    }

    private String buildSanBase(Move move) {
        if (move.isCastleKingside()) return "O-O";
        if (move.isCastleQueenside()) return "O-O-O";

        StringBuilder sb = new StringBuilder(8);
        String toSq = indexToSquare(move.getTo());
        String fromSq = indexToSquare(move.getFrom());

        if (move.getPiece() == PieceType.PAWN) {
            if (move.isCapture()) {
                sb.append(fromSq.charAt(0)).append('x');
            }
            sb.append(toSq);
            if (move.getPromotion() != null) {
                sb.append('=').append(move.getPromotion().getUpperCode());
            }
            return sb.toString();
        }

        sb.append(move.getPiece().getUpperCode());

        // Disambiguation among other legal moves with same piece & destination
        List<Move> allLegal = generateLegalMoves();
        boolean samePieceOther = false;
        boolean sameFile = false;
        boolean sameRank = false;
        int fromFile = move.getFrom() & 7;
        int fromRank = move.getFrom() >> 3;

        for (Move other : allLegal) {
            if (other.getFrom() != move.getFrom()
                    && other.getTo() == move.getTo()
                    && other.getPiece() == move.getPiece()) {
                samePieceOther = true;
                if ((other.getFrom() & 7) == fromFile) sameFile = true;
                if ((other.getFrom() >> 3) == fromRank) sameRank = true;
            }
        }
        if (samePieceOther) {
            if (!sameFile) {
                sb.append(fromSq.charAt(0));
            } else if (!sameRank) {
                sb.append(fromSq.charAt(1));
            } else {
                sb.append(fromSq);
            }
        }

        if (move.isCapture()) {
            sb.append('x');
        }
        sb.append(toSq);
        return sb.toString();
    }

    public boolean isCheckmate() {
        return inCheck() && generateLegalMoves().isEmpty();
    }

    public boolean isStalemate() {
        return !inCheck() && generateLegalMoves().isEmpty();
    }

    public boolean isInsufficientMaterial() {
        int whiteBishops = 0, blackBishops = 0;
        int whiteKnights = 0, blackKnights = 0;
        int whiteBishopColor = -1, blackBishopColor = -1;

        for (int i = 0; i < 64; i++) {
            Piece p = board[i];
            if (p == null || p.type() == PieceType.KING) continue;
            switch (p.type()) {
                case PAWN, ROOK, QUEEN -> {
                    return false;
                }
                case BISHOP -> {
                    int sqColor = ((i >> 3) + (i & 7)) & 1;
                    if (p.color() == Color.WHITE) {
                        whiteBishops++;
                        whiteBishopColor = sqColor;
                    } else {
                        blackBishops++;
                        blackBishopColor = sqColor;
                    }
                }
                case KNIGHT -> {
                    if (p.color() == Color.WHITE) whiteKnights++;
                    else blackKnights++;
                }
                default -> {}
            }
        }

        int totalMinor = whiteBishops + blackBishops + whiteKnights + blackKnights;
        if (totalMinor <= 1) return true; // K vs K, K+B vs K, K+N vs K
        if (totalMinor == 2 && whiteBishops == 1 && blackBishops == 1 && whiteBishopColor == blackBishopColor) {
            return true; // K+B vs K+B same color
        }
        return false;
    }

    public boolean isThreefoldRepetition() {
        return repetitionCounts.getOrDefault(positionKey(), 0) >= 3;
    }

    public boolean isFiftyMoveDraw() {
        return halfMoveClock >= 100;
    }

    public boolean isDraw() {
        return isStalemate() || isInsufficientMaterial() || isThreefoldRepetition() || isFiftyMoveDraw();
    }

    public boolean isGameOver() {
        return generateLegalMoves().isEmpty() || isInsufficientMaterial()
                || isThreefoldRepetition() || isFiftyMoveDraw();
    }

    public List<String> getSanHistory() {
        List<String> list = new ArrayList<>(history.size());
        Iterator<Snapshot> it = history.descendingIterator();
        while (it.hasNext()) {
            list.add(it.next().move.getSan());
        }
        return list;
    }

    public List<Move> getMoveHistory() {
        List<Move> list = new ArrayList<>(history.size());
        Iterator<Snapshot> it = history.descendingIterator();
        while (it.hasNext()) {
            list.add(it.next().move);
        }
        return list;
    }

    public Move getLastMove() {
        return history.isEmpty() ? null : history.peek().move;
    }

    public List<Map<String, Object>> getRelocations(Move m) {
        List<Map<String, Object>> relocs = new ArrayList<>();
        relocs.add(Map.of("from", m.getFrom(), "to", m.getTo()));
        if (m.isCastleKingside()) {
            relocs.add(m.getColor() == Color.WHITE
                    ? Map.of("from", 63, "to", 61)
                    : Map.of("from", 7, "to", 5));
        } else if (m.isCastleQueenside()) {
            relocs.add(m.getColor() == Color.WHITE
                    ? Map.of("from", 56, "to", 59)
                    : Map.of("from", 0, "to", 3));
        } else if (m.isEnPassant()) {
            int victimIdx = m.getTo() + (m.getColor() == Color.WHITE ? 8 : -8);
            relocs.add(Map.of("from", victimIdx, "to", m.getTo()));
        }
        return relocs;
    }
}
