package com.chessarena.model;

public class PlayerSession {
    private final String sessionId;
    private volatile String playerName = "Player";
    private volatile String mode = "idle"; // "idle", "single_player", "hosting", "joining"
    private volatile String roomCode = "";
    private volatile SinglePlayerState singlePlayer;
    private volatile String error = "";
    private volatile String pending = "";

    public PlayerSession(String sessionId) {
        this.sessionId = sessionId;
    }

    public String getSessionId() { return sessionId; }
    public String getPlayerName() { return playerName; }
    public void setPlayerName(String playerName) { this.playerName = playerName; }
    public String getMode() { return mode; }
    public void setMode(String mode) { this.mode = mode; }
    public String getRoomCode() { return roomCode; }
    public void setRoomCode(String roomCode) { this.roomCode = roomCode; }
    public SinglePlayerState getSinglePlayer() { return singlePlayer; }
    public void setSinglePlayer(SinglePlayerState singlePlayer) { this.singlePlayer = singlePlayer; }
    public String getError() { return error; }
    public void setError(String error) { this.error = error; }
    public String getPending() { return pending; }
    public void setPending(String pending) { this.pending = pending; }
}
