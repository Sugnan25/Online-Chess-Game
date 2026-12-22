package com.chessarena.model;

public class FriendRequest {
    private final String id;
    private final String fromUserId;
    private final String fromUsername;
    private final int fromRating;
    private final String toUserId;
    private final String type;
    private final String roomCode;
    private volatile String status;
    private final long createdAt;

    public FriendRequest(String id, String fromUserId, String fromUsername, int fromRating,
                         String toUserId, String type, String roomCode, String status, long createdAt) {
        this.id = id;
        this.fromUserId = fromUserId;
        this.fromUsername = fromUsername;
        this.fromRating = fromRating;
        this.toUserId = toUserId;
        this.type = type;
        this.roomCode = roomCode;
        this.status = status;
        this.createdAt = createdAt;
    }

    public String getId() { return id; }
    public String getFromUserId() { return fromUserId; }
    public String getFromUsername() { return fromUsername; }
    public int getFromRating() { return fromRating; }
    public String getToUserId() { return toUserId; }
    public String getType() { return type; }
    public String getRoomCode() { return roomCode; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public long getCreatedAt() { return createdAt; }
}
