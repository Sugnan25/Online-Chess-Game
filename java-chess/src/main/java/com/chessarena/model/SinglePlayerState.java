package com.chessarena.model;

import com.chessarena.chess.ChessBoard;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class SinglePlayerState {
    private final String level;
    private final String humanSide; // "white" or "black"
    private final ChessBoard board;
    private int selected = -1;
    private Map<String, Integer> lastMove;
    private List<Map<String, Object>> moved = new ArrayList<>();
    private volatile boolean thinking;
    private volatile boolean gameOver;
    private String gameOverHeadline = "";
    private String gameOverDetail = "";
    private boolean localWon;
    private boolean rematchOffered;

    public SinglePlayerState(String level, String humanSide, ChessBoard board) {
        this.level = level;
        this.humanSide = humanSide;
        this.board = board;
    }

    public String getLevel() { return level; }
    public String getHumanSide() { return humanSide; }
    public ChessBoard getBoard() { return board; }
    public int getSelected() { return selected; }
    public void setSelected(int selected) { this.selected = selected; }
    public Map<String, Integer> getLastMove() { return lastMove; }
    public void setLastMove(Map<String, Integer> lastMove) { this.lastMove = lastMove; }
    public List<Map<String, Object>> getMoved() { return moved; }
    public void setMoved(List<Map<String, Object>> moved) { this.moved = moved; }
    public boolean isThinking() { return thinking; }
    public void setThinking(boolean thinking) { this.thinking = thinking; }
    public boolean isGameOver() { return gameOver; }
    public void setGameOver(boolean gameOver) { this.gameOver = gameOver; }
    public String getGameOverHeadline() { return gameOverHeadline; }
    public void setGameOverHeadline(String gameOverHeadline) { this.gameOverHeadline = gameOverHeadline; }
    public String getGameOverDetail() { return gameOverDetail; }
    public void setGameOverDetail(String gameOverDetail) { this.gameOverDetail = gameOverDetail; }
    public boolean isLocalWon() { return localWon; }
    public void setLocalWon(boolean localWon) { this.localWon = localWon; }
    public boolean isRematchOffered() { return rematchOffered; }
    public void setRematchOffered(boolean rematchOffered) { this.rematchOffered = rematchOffered; }
}
