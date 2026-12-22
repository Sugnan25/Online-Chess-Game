package com.chessarena.service;

import com.chessarena.model.PlayerSession;
import com.chessarena.model.UserAccount;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class AuthService {

    private static final String[] AVATARS = {"🦁", "🦊", "🦅", "🐺", "👑", "⚡", "🐉", "🎯"};
    private final SecureRandom random = new SecureRandom();
    private final ConcurrentHashMap<String, UserAccount> users = new ConcurrentHashMap<>();
    private final SessionService sessionService;

    public AuthService(SessionService sessionService) {
        this.sessionService = sessionService;
    }

    public Map<String, Object> register(String username, String email, String password) {
        String cleanUser = username == null ? "" : username.trim();
        String cleanEmail = email == null ? "" : email.trim().toLowerCase();
        String cleanPass = password == null ? "" : password;

        if (cleanUser.length() < 3 || cleanUser.length() > 20) {
            throw new IllegalArgumentException("Username must be between 3 and 20 characters.");
        }
        if (!cleanEmail.contains("@") || !cleanEmail.contains(".")) {
            throw new IllegalArgumentException("Please enter a valid email address.");
        }
        if (cleanPass.length() < 4) {
            throw new IllegalArgumentException("Password must be at least 4 characters.");
        }

        for (UserAccount existing : users.values()) {
            if (existing.getUsername().equalsIgnoreCase(cleanUser)) {
                throw new IllegalArgumentException("That username is already taken. Try another.");
            }
            if (existing.getEmail().equalsIgnoreCase(cleanEmail)) {
                throw new IllegalArgumentException("An account with that email already exists. Please log in.");
            }
        }

        String salt = randomHex(16);
        String hash = hashPassword(cleanPass, salt);
        String verificationCode = String.valueOf(100000 + random.nextInt(900000));
        String userId = "usr_" + UUID.randomUUID().toString().substring(0, 8);
        String avatar = AVATARS[random.nextInt(AVATARS.length)];

        UserAccount user = new UserAccount(
                userId, cleanUser, cleanEmail, salt, hash, false, verificationCode,
                1200, 0, 0, 0, avatar, System.currentTimeMillis()
        );
        users.put(userId, user);

        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("ok", true);
        resp.put("requiresVerification", true);
        resp.put("email", cleanEmail);
        resp.put("username", cleanUser);
        resp.put("verificationCode", verificationCode);
        resp.put("message", "Verification code sent to " + cleanEmail + ". Enter the 6-digit code below to activate your account.");
        return resp;
    }

    public Map<String, Object> verify(PlayerSession session, String email, String username, String code) {
        String inputCode = code == null ? "" : code.replaceAll("\\D", "");
        if (inputCode.length() != 6) {
            throw new IllegalArgumentException("Please enter a valid 6-digit verification code.");
        }

        UserAccount found = null;
        for (UserAccount u : users.values()) {
            boolean emailMatch = email != null && !email.isBlank() && u.getEmail().equalsIgnoreCase(email.trim());
            boolean userMatch = username != null && !username.isBlank() && u.getUsername().equalsIgnoreCase(username.trim());
            if (emailMatch || userMatch) {
                found = u;
                break;
            }
        }

        if (found == null) {
            throw new NoSuchElementException("User account not found.");
        }
        if (!found.getVerificationCode().equals(inputCode)) {
            throw new IllegalArgumentException("Invalid verification code. Please check your code and try again.");
        }

        found.setVerified(true);
        sessionService.bindUser(session.getSessionId(), found.getId());
        session.setPlayerName(found.getUsername());

        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("ok", true);
        resp.put("user", toSafeUser(found));
        resp.put("message", "Account verified successfully! Welcome to Chess Arena.");
        return resp;
    }

    public Map<String, Object> login(PlayerSession session, String usernameOrEmail, String password) {
        String query = usernameOrEmail == null ? "" : usernameOrEmail.trim().toLowerCase();
        String inputPass = password == null ? "" : password;

        UserAccount found = null;
        for (UserAccount u : users.values()) {
            if (u.getUsername().equalsIgnoreCase(query) || u.getEmail().equalsIgnoreCase(query)) {
                found = u;
                break;
            }
        }
        if (found == null) {
            throw new NoSuchElementException("No account found with that username or email.");
        }

        String candidateHash = hashPassword(inputPass, found.getPasswordSalt());
        if (!MessageDigest.isEqual(
                candidateHash.getBytes(StandardCharsets.UTF_8),
                found.getPasswordHash().getBytes(StandardCharsets.UTF_8))) {
            throw new IllegalArgumentException("Incorrect password. Please try again.");
        }

        if (!found.isVerified()) {
            Map<String, Object> resp = new LinkedHashMap<>();
            resp.put("ok", false);
            resp.put("requiresVerification", true);
            resp.put("email", found.getEmail());
            resp.put("username", found.getUsername());
            resp.put("verificationCode", found.getVerificationCode());
            resp.put("message", "Your account requires email verification. Please enter your 6-digit code.");
            return resp;
        }

        sessionService.bindUser(session.getSessionId(), found.getId());
        session.setPlayerName(found.getUsername());

        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("ok", true);
        resp.put("user", toSafeUser(found));
        resp.put("message", "Welcome back, " + found.getUsername() + "!");
        return resp;
    }

    public void logout(PlayerSession session) {
        sessionService.unbindUser(session.getSessionId());
        session.setPlayerName("Player");
    }

    public UserAccount getCurrentUser(String sessionId) {
        String uid = sessionService.getUserId(sessionId);
        return uid == null ? null : users.get(uid);
    }

    public UserAccount findById(String userId) {
        return userId == null ? null : users.get(userId);
    }

    public Optional<UserAccount> findByUsername(String username) {
        if (username == null) return Optional.empty();
        for (UserAccount u : users.values()) {
            if (u.getUsername().equalsIgnoreCase(username.trim())) {
                return Optional.of(u);
            }
        }
        return Optional.empty();
    }

    public Map<String, Object> toSafeUser(UserAccount u) {
        if (u == null) return null;
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", u.getId());
        map.put("username", u.getUsername());
        map.put("email", u.getEmail());
        map.put("verified", u.isVerified());
        map.put("rating", u.getRating());
        map.put("wins", u.getWins());
        map.put("losses", u.getLosses());
        map.put("draws", u.getDraws());
        map.put("avatar", u.getAvatar());
        return map;
    }

    private String randomHex(int bytes) {
        byte[] buf = new byte[bytes];
        random.nextBytes(buf);
        return HexFormat.of().formatHex(buf);
    }

    private String hashPassword(String password, String salt) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest((salt + ":" + password).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (Exception ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }
}
