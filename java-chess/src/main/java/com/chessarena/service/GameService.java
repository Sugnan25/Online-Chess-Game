package com.chessarena.service;

import com.chessarena.chess.*;
import com.chessarena.model.*;
import jakarta.annotation.PreDestroy;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.concurrent.*;

@Service
public class GameService {

    public static final List<Level> LEVELS = List.of(
            new Level("simple", "Beginner (800)", "Fast casual moves. Relaxed & fun.", 1, 250, 200),
            new Level("medium", "Intermediate (1400)", "Plays solid tactical chess with quick responses.", 2, 450, 350),
            new Level("hard", "Master (2000)", "Deep tactical search with snappy execution.", 3, 600, 450)
    );

    private final ConcurrentHashMap<String, GameRoom> rooms = new ConcurrentHashMap<>();
    private final ScheduledExecutorService aiExecutor = Executors.newScheduledThreadPool(2, r -> {
        Thread t = new Thread(r, "chess-ai-worker");
        t.setDaemon(true);
        return t;
    });

    private final ChessEngine chessEngine;
    private final SessionService sessionService;
    private final AuthService authService;

    public GameService(ChessEngine chessEngine, SessionService sessionService, AuthService authService) {
        this.chessEngine = chessEngine;
        this.sessionService = sessionService;
        this.authService = authService;
    }

    @PreDestroy
    public void shutdown() {
        aiExecutor.shutdownNow();
    }

    public List<Level> getLevels() {
        return LEVELS;
    }

    public GameRoom getRoom(String code) {
        return code == null ? null : rooms.get(code);
    }

    public String cleanName(String name, String fallback) {
        if (name == null || name.isBlank()) {
            return fallback != null && !fallback.isBlank() ? fallback : "Player";
        }
        String trimmed = name.trim();
        return trimmed.length() > 20 ? trimmed.substring(0, 20) : trimmed;
    }

    private String generateRoomCode() {
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        String code;
        do {
            code = String.valueOf(1000 + rng.nextInt(9000));
        } while (rooms.containsKey(code));
        return code;
    }

    private Level findLevel(String id) {
        for (Level l : LEVELS) {
            if (l.id().equalsIgnoreCase(id)) return l;
        }
        return LEVELS.get(1);
    }

    public Map<String, Object> startSinglePlayer(PlayerSession session, String level, String colour, String name) {
        session.setPlayerName(cleanName(name, session.getPlayerName()));
        session.setMode("single_player");
        session.setRoomCode("");
        session.setError("");
        session.setPending("");

        String humanSide = "black".equalsIgnoreCase(colour) ? "black" : "white";
        Level chosen = findLevel(level);
        SinglePlayerState sp = new SinglePlayerState(chosen.id(), humanSide, new ChessBoard());
        session.setSinglePlayer(sp);

        if ("black".equals(humanSide)) {
            scheduleComputerMove(session, sp);
        }

        Map<String, Object> state = buildStateJson(session);
        broadcastUpdate(session);
        return state;
    }

    public Map<String, Object> hostRoom(PlayerSession session, String name) {
        session.setPlayerName(cleanName(name, session.getPlayerName()));
        String code = generateRoomCode();
        GameRoom room = new GameRoom(code, session.getSessionId(), session.getPlayerName(), "Opponent");
        rooms.put(code, room);

        session.setMode("hosting");
        session.setRoomCode(code);
        session.setSinglePlayer(null);
        session.setError("");
        session.setPending("");

        Map<String, Object> state = buildStateJson(session);
        broadcastUpdate(session);
        return state;
    }

    public Map<String, Object> createChallengeRoom(PlayerSession session, String name) {
        session.setPlayerName(cleanName(name, session.getPlayerName()));
        String code = generateRoomCode();
        GameRoom room = new GameRoom(code, session.getSessionId(), session.getPlayerName(), "Friend");
        rooms.put(code, room);

        session.setMode("hosting");
        session.setRoomCode(code);
        session.setSinglePlayer(null);
        session.setError("");
        session.setPending("");

        broadcastUpdate(session);
        return Map.of("ok", true, "roomCode", code, "link", "/game/" + code);
    }

    public Map<String, Object> joinRoom(PlayerSession session, String code, String name) {
        session.setPlayerName(cleanName(name, session.getPlayerName()));
        String trimmed = code == null ? "" : code.replaceAll("\\D", "");
        if (trimmed.length() != 4) {
            session.setError("That room code is not four digits.");
            return buildStateJson(session);
        }

        GameRoom room = rooms.get(trimmed);
        if (room == null) {
            session.setError("No room " + trimmed + " found. Check the code.");
            return buildStateJson(session);
        }

        synchronized (room) {
            if (room.getGuestSessionId() != null && !room.getGuestSessionId().equals(session.getSessionId())) {
                session.setError("That room already has two players.");
                return buildStateJson(session);
            }
            room.setGuestSessionId(session.getSessionId());
            room.setGuestName(session.getPlayerName());
        }

        session.setMode("joining");
        session.setRoomCode(trimmed);
        session.setSinglePlayer(null);
        session.setError("");
        session.setPending("");

        Map<String, Object> state = buildStateJson(session);
        broadcastUpdate(session);
        return state;
    }

    public Map<String, Object> selectSquare(PlayerSession session, int sqIdx) {
        if ("single_player".equals(session.getMode()) && session.getSinglePlayer() != null) {
            SinglePlayerState sp = session.getSinglePlayer();
            synchronized (sp) {
                if (sqIdx < 0 || sqIdx == sp.getSelected()) {
                    sp.setSelected(-1);
                } else {
                    Piece p = sp.getBoard().pieceAt(sqIdx);
                    Color humanColor = "white".equals(sp.getHumanSide()) ? Color.WHITE : Color.BLACK;
                    sp.setSelected(p != null && p.color() == humanColor ? sqIdx : -1);
                }
            }
        } else if (!session.getRoomCode().isBlank()) {
            GameRoom room = rooms.get(session.getRoomCode());
            if (room != null) {
                synchronized (room) {
                    boolean isHost = room.getHostSessionId().equals(session.getSessionId());
                    Color localColor = isHost ? Color.WHITE : Color.BLACK;
                    int current = room.getSelected().getOrDefault(session.getSessionId(), -1);
                    if (sqIdx < 0 || sqIdx == current) {
                        room.getSelected().put(session.getSessionId(), -1);
                    } else {
                        Piece p = room.getBoard().pieceAt(sqIdx);
                        room.getSelected().put(session.getSessionId(), p != null && p.color() == localColor ? sqIdx : -1);
                    }
                }
            }
        }
        return buildStateJson(session);
    }

    public Map<String, Object> makeMove(PlayerSession session, int fromIdx, int toIdx, String promotion) {
        if (fromIdx < 0 || toIdx < 0 || fromIdx == toIdx) {
            throw new IllegalArgumentException("Invalid move coordinates");
        }
        PieceType promo = PieceType.fromString(promotion);

        if ("single_player".equals(session.getMode()) && session.getSinglePlayer() != null) {
            SinglePlayerState sp = session.getSinglePlayer();
            synchronized (sp) {
                ChessBoard board = sp.getBoard();
                Color humanColor = "white".equals(sp.getHumanSide()) ? Color.WHITE : Color.BLACK;
                if (board.getTurn() != humanColor || sp.isGameOver() || sp.isThinking()) {
                    throw new IllegalArgumentException("Not your turn");
                }
                Move result = board.makeMove(fromIdx, toIdx, promo);
                if (result == null) {
                    throw new IllegalArgumentException("Illegal move");
                }
                sp.setSelected(-1);
                sp.setLastMove(Map.of("from", fromIdx, "to", toIdx));
                sp.setMoved(board.getRelocations(result));

                if (board.isGameOver()) {
                    applySinglePlayerGameOver(sp, true);
                } else {
                    scheduleComputerMove(session, sp);
                }
            }
            Map<String, Object> state = buildStateJson(session);
            broadcastUpdate(session);
            return state;
        }

        if (!session.getRoomCode().isBlank()) {
            GameRoom room = rooms.get(session.getRoomCode());
            if (room == null) {
                throw new IllegalArgumentException("No active game");
            }
            synchronized (room) {
                boolean isHost = room.getHostSessionId().equals(session.getSessionId());
                boolean isGuest = session.getSessionId().equals(room.getGuestSessionId());
                if (!isHost && !isGuest) {
                    throw new IllegalArgumentException("Not in room");
                }
                Color localColor = isHost ? Color.WHITE : Color.BLACK;
                ChessBoard board = room.getBoard();
                if (board.getTurn() != localColor || room.isGameOver() || room.getGuestSessionId() == null) {
                    throw new IllegalArgumentException("Not your turn");
                }
                Move result = board.makeMove(fromIdx, toIdx, promo);
                if (result == null) {
                    throw new IllegalArgumentException("Illegal move");
                }
                room.getSelected().put(session.getSessionId(), -1);
                room.setLastMove(Map.of("from", fromIdx, "to", toIdx));
                room.setMoved(board.getRelocations(result));

                if (board.isGameOver()) {
                    applyRoomGameOver(room, localColor, isHost);
                }
            }
            broadcastUpdate(session);
            return buildStateJson(session);
        }

        throw new IllegalArgumentException("No active game");
    }

    public Map<String, Object> undo(PlayerSession session) {
        if ("single_player".equals(session.getMode()) && session.getSinglePlayer() != null) {
            SinglePlayerState sp = session.getSinglePlayer();
            synchronized (sp) {
                if (!sp.isGameOver()) {
                    ChessBoard board = sp.getBoard();
                    Color humanColor = "white".equals(sp.getHumanSide()) ? Color.WHITE : Color.BLACK;
                    if (board.getTurn() == humanColor) {
                        board.undo(); // undo bot move
                        board.undo(); // undo human move
                    } else {
                        board.undo();
                    }
                    Move last = board.getLastMove();
                    sp.setLastMove(last == null ? null : Map.of("from", last.getFrom(), "to", last.getTo()));
                    sp.setMoved(List.of());
                    sp.setThinking(false);
                }
            }
            broadcastUpdate(session);
        }
        return buildStateJson(session);
    }

    public Map<String, Object> getHint(PlayerSession session) {
        ChessBoard board = null;
        if ("single_player".equals(session.getMode()) && session.getSinglePlayer() != null) {
            synchronized (session.getSinglePlayer()) {
                board = session.getSinglePlayer().getBoard().copy();
            }
        } else if (!session.getRoomCode().isBlank()) {
            GameRoom room = rooms.get(session.getRoomCode());
            if (room != null) {
                synchronized (room) {
                    board = room.getBoard().copy();
                }
            }
        }
        if (board == null || board.isGameOver()) {
            return Collections.singletonMap("hint", null);
        }
        Move best = chessEngine.chooseMove(board, "hard");
        if (best == null) {
            return Collections.singletonMap("hint", null);
        }
        // Compute SAN for display
        Move played = board.makeMove(best.getFrom(), best.getTo(), best.getPromotion());
        Map<String, Object> hint = new LinkedHashMap<>();
        hint.put("from", best.getFromSquare());
        hint.put("to", best.getToSquare());
        hint.put("fromIdx", best.getFrom());
        hint.put("toIdx", best.getTo());
        hint.put("san", played != null ? played.getSan() : best.getFromSquare() + best.getToSquare());
        return Map.of("hint", hint);
    }

    public void sendReaction(PlayerSession session, String emoji, String text) {
        if (!session.getRoomCode().isBlank()) {
            GameRoom room = rooms.get(session.getRoomCode());
            if (room != null) {
                room.setLatestReaction(new Reaction(
                        emoji != null && !emoji.isBlank() ? emoji : "♟️",
                        text,
                        session.getPlayerName(),
                        System.currentTimeMillis()
                ));
                broadcastUpdate(session);
            }
        }
    }

    public Map<String, Object> resign(PlayerSession session) {
        if ("single_player".equals(session.getMode()) && session.getSinglePlayer() != null) {
            SinglePlayerState sp = session.getSinglePlayer();
            synchronized (sp) {
                sp.setGameOver(true);
                sp.setLocalWon(false);
                sp.setGameOverHeadline("You resigned");
                sp.setGameOverDetail("white".equals(sp.getHumanSide()) ? "Black wins." : "White wins.");
            }
        } else if (!session.getRoomCode().isBlank()) {
            GameRoom room = rooms.get(session.getRoomCode());
            if (room != null) {
                synchronized (room) {
                    boolean isHost = room.getHostSessionId().equals(session.getSessionId());
                    room.setGameOver(true);
                    room.setWinnerSide(isHost ? "black" : "white");
                    room.setGameOverHeadline((isHost ? room.getHostName() : room.getGuestName()) + " resigned");
                    room.setGameOverDetail((isHost ? room.getGuestName() : room.getHostName()) + " wins by resignation.");
                }
            }
        }
        broadcastUpdate(session);
        return buildStateJson(session);
    }

    public Map<String, Object> rematch(PlayerSession session) {
        if ("single_player".equals(session.getMode()) && session.getSinglePlayer() != null) {
            SinglePlayerState old = session.getSinglePlayer();
            String newSide = "white".equals(old.getHumanSide()) ? "black" : "white";
            SinglePlayerState fresh = new SinglePlayerState(old.getLevel(), newSide, new ChessBoard());
            session.setSinglePlayer(fresh);
            if ("black".equals(newSide)) {
                scheduleComputerMove(session, fresh);
            }
        } else if (!session.getRoomCode().isBlank()) {
            GameRoom room = rooms.get(session.getRoomCode());
            if (room != null) {
                synchronized (room) {
                    room.getRematchOffers().add(session.getSessionId());
                    if (room.getGuestSessionId() != null
                            && room.getRematchOffers().contains(room.getHostSessionId())
                            && room.getRematchOffers().contains(room.getGuestSessionId())) {
                        // Swap White and Black sides for fairness
                        String oldHost = room.getHostSessionId();
                        String oldGuest = room.getGuestSessionId();
                        String oldHostName = room.getHostName();
                        String oldGuestName = room.getGuestName();

                        room.setHostSessionId(oldGuest);
                        room.setGuestSessionId(oldHost);
                        room.setHostName(oldGuestName);
                        room.setGuestName(oldHostName);

                        room.setBoard(new ChessBoard());
                        room.setLastMove(null);
                        room.setMoved(List.of());
                        room.setGameOver(false);
                        room.setGameOverHeadline("");
                        room.setGameOverDetail("");
                        room.setWinnerSide(null);
                        room.getRematchOffers().clear();
                        room.getSelected().clear();
                    }
                }
            }
        }
        broadcastUpdate(session);
        return buildStateJson(session);
    }

    public Map<String, Object> leave(PlayerSession session) {
        String code = session.getRoomCode();
        if (code != null && !code.isBlank()) {
            GameRoom room = rooms.get(code);
            if (room != null) {
                synchronized (room) {
                    if (room.getHostSessionId().equals(session.getSessionId())) {
                        if (room.getGuestSessionId() != null) {
                            room.setGameOver(true);
                            room.setGameOverHeadline("Host left the room");
                            room.setGameOverDetail("The host left the game.");
                        } else {
                            rooms.remove(code);
                        }
                    } else if (session.getSessionId().equals(room.getGuestSessionId())) {
                        room.setGuestSessionId(null);
                        room.setGameOver(true);
                        room.setGameOverHeadline("Opponent left");
                        room.setGameOverDetail("Your opponent disconnected.");
                    }
                }
            }
        }

        session.setMode("idle");
        session.setRoomCode("");
        session.setSinglePlayer(null);
        session.setError("");
        session.setPending("");

        broadcastUpdate(session);
        return buildStateJson(session);
    }

    public void broadcastUpdate(PlayerSession session) {
        sessionService.pushState(session.getSessionId(), buildStateJson(session));

        String code = session.getRoomCode();
        if (code != null && !code.isBlank()) {
            GameRoom room = rooms.get(code);
            if (room != null) {
                String hostId = room.getHostSessionId();
                String guestId = room.getGuestSessionId();
                if (!hostId.equals(session.getSessionId())) {
                    PlayerSession hostSess = sessionService.getSession(hostId);
                    sessionService.pushState(hostId, buildStateJson(hostSess));
                }
                if (guestId != null && !guestId.equals(session.getSessionId())) {
                    PlayerSession guestSess = sessionService.getSession(guestId);
                    sessionService.pushState(guestId, buildStateJson(guestSess));
                }
            }
        }
    }

    private void scheduleComputerMove(PlayerSession session, SinglePlayerState sp) {
        Level level = findLevel(sp.getLevel());
        sp.setThinking(true);
        long delayMs = level.minimumThinkMillis() + ThreadLocalRandom.current().nextInt(50);

        aiExecutor.schedule(() -> {
            if (session.getSinglePlayer() != sp || sp.isGameOver()) {
                return;
            }
            Move best;
            synchronized (sp) {
                if (sp.isGameOver()) return;
                best = chessEngine.chooseMove(sp.getBoard(), sp.getLevel());
                if (best != null) {
                    Move played = sp.getBoard().makeMove(best.getFrom(), best.getTo(), best.getPromotion());
                    if (played != null) {
                        sp.setLastMove(Map.of("from", played.getFrom(), "to", played.getTo()));
                        sp.setMoved(sp.getBoard().getRelocations(played));
                    }
                }
                sp.setThinking(false);
                if (sp.getBoard().isGameOver()) {
                    applySinglePlayerGameOver(sp, false);
                }
            }
            broadcastUpdate(session);
        }, delayMs, TimeUnit.MILLISECONDS);
    }

    private void applySinglePlayerGameOver(SinglePlayerState sp, boolean humanJustMoved) {
        ChessBoard board = sp.getBoard();
        Level level = findLevel(sp.getLevel());
        sp.setGameOver(true);

        if (board.isCheckmate()) {
            sp.setLocalWon(humanJustMoved);
            sp.setGameOverHeadline(humanJustMoved ? "Checkmate — You Won! 🏆" : "Checkmate — Defeat");
            sp.setGameOverDetail(humanJustMoved
                    ? "Computer (" + level.label() + ") is checkmated."
                    : "You are checkmated.");
        } else if (board.isStalemate()) {
            sp.setLocalWon(false);
            sp.setGameOverHeadline("Draw by stalemate");
            sp.setGameOverDetail("Stalemate — no legal moves available.");
        } else if (board.isInsufficientMaterial()) {
            sp.setLocalWon(false);
            sp.setGameOverHeadline("Draw — Insufficient Material");
            sp.setGameOverDetail("Neither side can deliver checkmate.");
        } else {
            sp.setLocalWon(false);
            sp.setGameOverHeadline("Draw");
            sp.setGameOverDetail("Game drawn by repetition or 50-move rule.");
        }
    }

    private void applyRoomGameOver(GameRoom room, Color moverColor, boolean isHost) {
        ChessBoard board = room.getBoard();
        room.setGameOver(true);

        if (board.isCheckmate()) {
            room.setWinnerSide(moverColor.getLabel());
            String winner = isHost ? room.getHostName() : room.getGuestName();
            String loser = isHost ? room.getGuestName() : room.getHostName();
            room.setGameOverHeadline(winner + " won by checkmate! 🏆");
            room.setGameOverDetail("Checkmate! " + loser + " is checkmated.");
        } else if (board.isStalemate()) {
            room.setWinnerSide("draw");
            room.setGameOverHeadline("Draw by stalemate");
            room.setGameOverDetail("Stalemate — no legal moves available.");
        } else if (board.isInsufficientMaterial()) {
            room.setWinnerSide("draw");
            room.setGameOverHeadline("Draw — Insufficient Material");
            room.setGameOverDetail("Neither side can deliver checkmate.");
        } else {
            room.setWinnerSide("draw");
            room.setGameOverHeadline("Draw");
            room.setGameOverDetail("Game drawn by repetition or 50-move rule.");
        }
    }

    public Map<String, Object> buildStateJson(PlayerSession session) {
        UserAccount user = authService.getCurrentUser(session.getSessionId());
        String displayName = user != null ? user.getUsername() : session.getPlayerName();

        if ("single_player".equals(session.getMode()) && session.getSinglePlayer() != null) {
            SinglePlayerState sp = session.getSinglePlayer();
            synchronized (sp) {
                ChessBoard board = sp.getBoard();
                Color humanColor = "white".equals(sp.getHumanSide()) ? Color.WHITE : Color.BLACK;
                boolean isHumanTurn = board.getTurn() == humanColor;
                Level level = findLevel(sp.getLevel());
                String remoteName = "Computer (" + level.label() + ")";

                List<Integer> legalTargets = new ArrayList<>();
                if (sp.getSelected() >= 0 && isHumanTurn && !sp.isGameOver()) {
                    Set<Integer> targets = new LinkedHashSet<>();
                    for (Move m : board.generateLegalMoves(sp.getSelected())) {
                        targets.add(m.getTo());
                    }
                    legalTargets.addAll(targets);
                }

                String status = sp.isGameOver() ? sp.getGameOverDetail()
                        : (isHumanTurn ? "Your move  -  you play " + sp.getHumanSide()
                        : "Waiting for " + remoteName + " to move");

                int rawEval = chessEngine.evaluate(board);
                double evalScore = Math.round((board.getTurn() == Color.WHITE ? rawEval / 100.0 : -rawEval / 100.0) * 10.0) / 10.0;

                Map<String, Object> out = baseState(displayName, user, session);
                out.put("mode", "single_player");
                out.put("screen", "game");
                out.put("connected", true);
                out.put("status", status);
                out.put("finished", sp.isGameOver());
                out.put("localSide", sp.getHumanSide());
                out.put("remoteName", remoteName);
                out.put("singlePlayer", true);
                out.put("thinking", sp.isThinking());
                out.put("yourTurn", isHumanTurn && !sp.isGameOver());
                out.put("gameOver", sp.isGameOver());
                out.put("gameOverHeadline", sp.getGameOverHeadline());
                out.put("gameOverDetail", sp.getGameOverDetail());
                out.put("localWon", sp.isLocalWon());
                out.put("rematchOffered", sp.isRematchOffered());
                out.put("checkSquare", board.inCheck() ? board.findKingSquare(board.getTurn()) : -1);
                out.put("kingSafety", computeKingSafety(board));
                out.put("selected", sp.getSelected());
                out.put("fen", board.fen());
                out.put("squares", buildSquares(board));
                out.put("legalTargets", legalTargets);
                out.put("lastMove", sp.getLastMove());
                out.put("moved", sp.getMoved());
                out.put("history", board.getSanHistory());
                out.put("material", computeMaterial(board));
                out.put("evalScore", evalScore);
                return out;
            }
        }

        if (!session.getRoomCode().isBlank()) {
            GameRoom room = rooms.get(session.getRoomCode());
            if (room != null) {
                synchronized (room) {
                    boolean isHost = room.getHostSessionId().equals(session.getSessionId());
                    String localSide = isHost ? "white" : "black";
                    Color localColor = isHost ? Color.WHITE : Color.BLACK;
                    boolean connected = room.getGuestSessionId() != null;
                    String remoteName = isHost
                            ? (connected ? room.getGuestName() : "Waiting for friend...")
                            : room.getHostName();

                    ChessBoard board = room.getBoard();
                    boolean isLocalTurn = connected && !room.isGameOver() && board.getTurn() == localColor;
                    int sel = room.getSelected().getOrDefault(session.getSessionId(), -1);

                    List<Integer> legalTargets = new ArrayList<>();
                    if (sel >= 0 && isLocalTurn) {
                        Set<Integer> targets = new LinkedHashSet<>();
                        for (Move m : board.generateLegalMoves(sel)) {
                            targets.add(m.getTo());
                        }
                        legalTargets.addAll(targets);
                    }

                    String status = !connected ? "Room #" + room.getCode() + " opened. Share link or code with a friend!"
                            : (room.isGameOver() ? room.getGameOverDetail()
                            : (isLocalTurn ? "Your move  -  you play " + localSide
                            : "Waiting for " + remoteName + " to move"));

                    String otherId = isHost ? room.getGuestSessionId() : room.getHostSessionId();
                    boolean rematchOffered = otherId != null && room.getRematchOffers().contains(otherId);
                    int rawEval = chessEngine.evaluate(board);
                    double evalScore = Math.round((board.getTurn() == Color.WHITE ? rawEval / 100.0 : -rawEval / 100.0) * 10.0) / 10.0;

                    Map<String, Object> out = baseState(displayName, user, session);
                    out.put("mode", session.getMode());
                    out.put("screen", "game");
                    out.put("connected", connected);
                    out.put("roomCode", room.getCode());
                    out.put("localAddress", "Online Room");
                    out.put("status", status);
                    out.put("finished", room.isGameOver());
                    out.put("localSide", localSide);
                    out.put("remoteName", remoteName);
                    out.put("singlePlayer", false);
                    out.put("thinking", false);
                    out.put("yourTurn", isLocalTurn);
                    out.put("gameOver", room.isGameOver());
                    out.put("gameOverHeadline", room.getGameOverHeadline());
                    out.put("gameOverDetail", room.getGameOverDetail());
                    out.put("localWon", localSide.equals(room.getWinnerSide()));
                    out.put("rematchOffered", rematchOffered);
                    out.put("checkSquare", board.inCheck() ? board.findKingSquare(board.getTurn()) : -1);
                    out.put("kingSafety", computeKingSafety(board));
                    out.put("selected", sel);
                    out.put("fen", board.fen());
                    out.put("squares", buildSquares(board));
                    out.put("legalTargets", legalTargets);
                    out.put("lastMove", room.getLastMove());
                    out.put("moved", room.getMoved());
                    out.put("history", board.getSanHistory());
                    out.put("material", computeMaterial(board));
                    out.put("evalScore", evalScore);
                    out.put("reaction", room.getLatestReaction());
                    return out;
                }
            }
        }

        // Idle home screen
        ChessBoard start = new ChessBoard();
        Map<String, Object> out = baseState(displayName, user, session);
        out.put("mode", "idle");
        out.put("screen", "home");
        out.put("connected", false);
        out.put("status", "");
        out.put("finished", false);
        out.put("localSide", "white");
        out.put("remoteName", "Opponent");
        out.put("singlePlayer", false);
        out.put("thinking", false);
        out.put("yourTurn", false);
        out.put("gameOver", false);
        out.put("gameOverHeadline", "");
        out.put("gameOverDetail", "");
        out.put("localWon", false);
        out.put("rematchOffered", false);
        out.put("checkSquare", -1);
        out.put("kingSafety", computeKingSafety(start));
        out.put("selected", -1);
        out.put("fen", start.fen());
        out.put("squares", buildSquares(start));
        out.put("legalTargets", List.of());
        out.put("lastMove", null);
        out.put("moved", List.of());
        out.put("history", List.of());
        out.put("material", computeMaterial(start));
        out.put("evalScore", 0.0);
        return out;
    }

    private Map<String, Object> baseState(String displayName, UserAccount user, PlayerSession session) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("playerName", displayName);
        map.put("localName", displayName);
        map.put("user", authService.toSafeUser(user));
        map.put("roomCode", "");
        map.put("localAddress", "");
        map.put("pending", session.getPending());
        map.put("error", session.getError());
        return map;
    }

    private List<Map<String, Object>> buildSquares(ChessBoard board) {
        List<Map<String, Object>> squares = new ArrayList<>(64);
        for (int r = 0; r < 8; r++) {
            for (int c = 0; c < 8; c++) {
                int idx = r * 8 + c;
                char file = (char) ('a' + c);
                int rank = 8 - r;
                Piece p = board.pieceAt(idx);
                Map<String, Object> sq = new LinkedHashMap<>();
                sq.put("index", idx);
                sq.put("name", "" + file + rank);
                sq.put("dark", (c + r) % 2 != 0);
                sq.put("file", String.valueOf(file));
                sq.put("rank", rank);
                sq.put("piece", p != null ? p.type().getDisplayName() : null);
                sq.put("side", p != null ? p.color().getLabel() : null);
                squares.add(sq);
            }
        }
        return squares;
    }

    private Map<String, Object> computeKingSafety(ChessBoard board) {
        boolean inCheck = board.inCheck();
        int kingSq = board.findKingSquare(board.getTurn());
        List<Integer> safeEscapes = new ArrayList<>();
        List<Integer> defenders = new ArrayList<>();

        if (inCheck && kingSq >= 0) {
            for (Move m : board.generateLegalMoves(kingSq)) {
                safeEscapes.add(m.getTo());
            }
            Set<Integer> defSet = new LinkedHashSet<>();
            for (Move m : board.generateLegalMoves()) {
                if (m.getFrom() != kingSq) {
                    defSet.add(m.getFrom());
                }
            }
            defenders.addAll(defSet);
        }

        Map<String, Object> ks = new LinkedHashMap<>();
        ks.put("inCheck", inCheck);
        ks.put("kingSquare", kingSq);
        ks.put("kingTurn", board.getTurn().getLabel());
        ks.put("safeEscapes", safeEscapes);
        ks.put("defenders", defenders);
        return ks;
    }

    private Map<String, Object> computeMaterial(ChessBoard board) {
        Map<PieceType, Integer> wCount = new EnumMap<>(PieceType.class);
        Map<PieceType, Integer> bCount = new EnumMap<>(PieceType.class);
        for (PieceType t : PieceType.values()) {
            wCount.put(t, 0);
            bCount.put(t, 0);
        }
        for (int i = 0; i < 64; i++) {
            Piece p = board.pieceAt(i);
            if (p == null) continue;
            if (p.color() == Color.WHITE) wCount.merge(p.type(), 1, Integer::sum);
            else bCount.merge(p.type(), 1, Integer::sum);
        }

        Map<PieceType, Integer> start = Map.of(
                PieceType.QUEEN, 1, PieceType.ROOK, 2,
                PieceType.BISHOP, 2, PieceType.KNIGHT, 2, PieceType.PAWN, 8
        );
        PieceType[] order = {PieceType.QUEEN, PieceType.ROOK, PieceType.BISHOP, PieceType.KNIGHT, PieceType.PAWN};

        List<String> whiteCaptured = new ArrayList<>();
        List<String> blackCaptured = new ArrayList<>();
        for (PieceType t : order) {
            int missingBlack = Math.max(0, start.get(t) - bCount.get(t));
            for (int i = 0; i < missingBlack; i++) whiteCaptured.add(String.valueOf(t.getCode()));
            int missingWhite = Math.max(0, start.get(t) - wCount.get(t));
            for (int i = 0; i < missingWhite; i++) blackCaptured.add(String.valueOf(t.getCode()));
        }

        int whiteVal = 0, blackVal = 0;
        for (PieceType t : order) {
            whiteVal += wCount.get(t) * t.getMaterialValue();
            blackVal += bCount.get(t) * t.getMaterialValue();
        }
        int diff = whiteVal - blackVal;

        Map<String, Object> mat = new LinkedHashMap<>();
        mat.put("whiteCaptured", whiteCaptured);
        mat.put("blackCaptured", blackCaptured);
        mat.put("advantage", diff != 0
                ? Map.of("side", diff > 0 ? "white" : "black", "score", Math.abs(diff))
                : null);
        mat.put("whiteVal", whiteVal);
        mat.put("blackVal", blackVal);
        return mat;
    }
}
