package com.chessarena.model;

import com.chessarena.chess.ChessBoard;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class GameRoom {
    private final String code;
    private volatile String hostSessionId;
    private volatile String guestSessionId;
    private volatile String hostName;
    private volatile String guestName;
    private ChessBoard board;
    private Map<String, Integer> lastMove;
    private List<Map<String, Object>> moved = new ArrayList<>();
    private volatile boolean gameOver;
    private String gameOverHeadline = "";
    private String gameOverDetail = "";
    private String winnerSide; // "white", "black", "draw", or null
    private final Set<String> rematchOffers = ConcurrentHashMap.newKeySet();
    private final Map<String, Integer> selected = new ConcurrentHashMap<>();
    private volatile Reaction latestReaction;

    public GameRoom(String code, String hostSessionId, String hostName, String guestName) {
        this.code = code;
        this.hostSessionId = hostSessionId;
        this.hostName = hostName;
        this.guestName = guestName;
        this.board = new ChessBoard();
    }

    public String getCode() { return code; }
    public String getHostSessionId() { return hostSessionId; }
    public void setHostSessionId(String hostSessionId) { this.hostSessionId = hostSessionId; }
    public String getGuestSessionId() { return guestSessionId; }
    public void setGuestSessionId(String guestSessionId) { this.guestSessionId = guestSessionId; }
    public String getHostName() { return hostName; }
    public void setHostName(String hostName) { this.hostName = hostName; }
    public String getGuestName() { return guestName; }
    public void setGuestName(String guestName) { this.guestName = guestName; }
    public ChessBoard getBoard() { return board; }
    public void setBoard(ChessBoard board) { this.board = board; }
    public Map<String, Integer> getLastMove() { return lastMove; }
    public void setLastMove(Map<String, Integer> lastMove) { this.lastMove = lastMove; }
    public List<Map<String, Object>> getMoved() { return moved; }
    public void setMoved(List<Map<String, Object>> moved) { this.moved = moved; }
    public boolean isGameOver() { return gameOver; }
    public void setGameOver(boolean gameOver) { this.gameOver = gameOver; }
    public String getGameOverHeadline() { return gameOverHeadline; }
    public void setGameOverHeadline(String gameOverHeadline) { this.gameOverHeadline = gameOverHeadline; }
    public String getGameOverDetail() { return gameOverDetail; }
    public void setGameOverDetail(String gameOverDetail) { this.gameOverDetail = gameOverDetail; }
    public String getWinnerSide() { return winnerSide; }
    public void setWinnerSide(String winnerSide) { this.winnerSide = winnerSide; }
    public Set<String> getRematchOffers() { return rematchOffers; }
    public Map<String, Integer> getSelected() { return selected; }
    public Reaction getLatestReaction() { return latestReaction; }
    public void setLatestReaction(Reaction latestReaction) { this.latestReaction = latestReaction; }
}
