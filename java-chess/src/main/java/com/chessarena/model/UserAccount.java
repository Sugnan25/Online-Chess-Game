package com.chessarena.model;

public class UserAccount {
    private final String id;
    private final String username;
    private final String email;
    private final String passwordSalt;
    private final String passwordHash;
    private volatile boolean verified;
    private final String verificationCode;
    private int rating;
    private int wins;
    private int losses;
    private int draws;
    private final String avatar;
    private final long createdAt;

    public UserAccount(String id, String username, String email, String passwordSalt,
                       String passwordHash, boolean verified, String verificationCode,
                       int rating, int wins, int losses, int draws, String avatar, long createdAt) {
        this.id = id;
        this.username = username;
        this.email = email;
        this.passwordSalt = passwordSalt;
        this.passwordHash = passwordHash;
        this.verified = verified;
        this.verificationCode = verificationCode;
        this.rating = rating;
        this.wins = wins;
        this.losses = losses;
        this.draws = draws;
        this.avatar = avatar;
        this.createdAt = createdAt;
    }

    public String getId() { return id; }
    public String getUsername() { return username; }
    public String getEmail() { return email; }
    public String getPasswordSalt() { return passwordSalt; }
    public String getPasswordHash() { return passwordHash; }
    public boolean isVerified() { return verified; }
    public void setVerified(boolean verified) { this.verified = verified; }
    public String getVerificationCode() { return verificationCode; }
    public int getRating() { return rating; }
    public void setRating(int rating) { this.rating = rating; }
    public int getWins() { return wins; }
    public void setWins(int wins) { this.wins = wins; }
    public int getLosses() { return losses; }
    public void setLosses(int losses) { this.losses = losses; }
    public int getDraws() { return draws; }
    public void setDraws(int draws) { this.draws = draws; }
    public String getAvatar() { return avatar; }
    public long getCreatedAt() { return createdAt; }
}
