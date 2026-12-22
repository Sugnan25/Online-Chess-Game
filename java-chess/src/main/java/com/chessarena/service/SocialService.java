package com.chessarena.service;

import com.chessarena.model.FriendRequest;
import com.chessarena.model.PlayerSession;
import com.chessarena.model.UserAccount;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

@Service
public class SocialService {

    private final ConcurrentHashMap<String, FriendRequest> friendRequests = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Set<String>> userFriendIds = new ConcurrentHashMap<>();

    private final SessionService sessionService;
    private final AuthService authService;

    public SocialService(SessionService sessionService, AuthService authService) {
        this.sessionService = sessionService;
        this.authService = authService;
    }

    public List<Map<String, Object>> getFriends(PlayerSession session) {
        String uid = sessionService.getUserId(session.getSessionId());
        String key = uid != null ? uid : session.getSessionId();
        Set<String> ids = userFriendIds.getOrDefault(key, Set.of());
        Set<String> activeSessions = sessionService.getActiveSessionIds();

        List<Map<String, Object>> list = new ArrayList<>();
        for (String fid : ids) {
            UserAccount acc = authService.findById(fid);
            Map<String, Object> row = new LinkedHashMap<>();
            if (acc != null) {
                boolean online = sessionService.isUserOnline(acc.getId());
                row.put("id", acc.getId());
                row.put("username", acc.getUsername());
                row.put("rating", acc.getRating());
                row.put("avatar", acc.getAvatar());
                row.put("online", online);
                row.put("status", online ? "Online - Ready to play" : "Offline");
            } else {
                boolean online = activeSessions.contains(fid);
                PlayerSession friendSess = sessionService.findSession(fid);
                row.put("id", fid);
                row.put("username", friendSess != null ? friendSess.getPlayerName() : "Friend");
                row.put("rating", 1200);
                row.put("avatar", "♟️");
                row.put("online", online);
                row.put("status", online ? "Online" : "Offline");
            }
            list.add(row);
        }
        return list;
    }

    public List<FriendRequest> getNotifications(PlayerSession session) {
        UserAccount currentUser = authService.getCurrentUser(session.getSessionId());
        List<FriendRequest> result = new ArrayList<>();

        for (FriendRequest r : friendRequests.values()) {
            if (!"pending".equals(r.getStatus())) continue;
            if (currentUser != null) {
                if (r.getToUserId().equalsIgnoreCase(currentUser.getId())
                        || r.getToUserId().equalsIgnoreCase(currentUser.getUsername())) {
                    result.add(r);
                }
            } else {
                if (r.getToUserId().equals(session.getSessionId())
                        || r.getToUserId().equalsIgnoreCase(session.getPlayerName())) {
                    result.add(r);
                }
            }
        }
        return result;
    }

    public String sendFriendRequest(PlayerSession session, String targetName) {
        String target = targetName == null ? "" : targetName.trim();
        if (target.isEmpty()) {
            throw new IllegalArgumentException("Please enter the username of the friend to add.");
        }

        Optional<UserAccount> targetUser = authService.findByUsername(target);
        Optional<PlayerSession> targetSess = sessionService.findSessionByName(target, session.getSessionId());

        if (targetUser.isEmpty() && targetSess.isEmpty()) {
            throw new NoSuchElementException("User \"" + target + "\" was not found. Please ensure they are registered or enter their exact username.");
        }

        UserAccount sender = authService.getCurrentUser(session.getSessionId());
        String fromId = sender != null ? sender.getId() : session.getSessionId();
        String fromName = sender != null ? sender.getUsername() : session.getPlayerName();
        int fromRating = sender != null ? sender.getRating() : 1200;
        String toId = targetUser.map(UserAccount::getId).orElseGet(() -> targetSess.get().getSessionId());

        String reqId = "req_" + System.currentTimeMillis() + "_" + ThreadLocalRandom.current().nextInt(1000);
        FriendRequest req = new FriendRequest(
                reqId, fromId, fromName, fromRating, toId, "friend", null, "pending", System.currentTimeMillis()
        );
        friendRequests.put(reqId, req);
        return "Friend request sent to " + target + "!";
    }

    public String respondToRequest(PlayerSession session, String requestId, String action) {
        FriendRequest req = requestId == null ? null : friendRequests.get(requestId);
        if (req == null) {
            return "not_found";
        }
        boolean accept = "accept".equalsIgnoreCase(action);
        req.setStatus(accept ? "accepted" : "declined");
        if (accept) {
            String myId = sessionService.getUserId(session.getSessionId());
            if (myId == null) myId = session.getSessionId();
            String otherId = req.getFromUserId();

            userFriendIds.computeIfAbsent(myId, k -> ConcurrentHashMap.newKeySet()).add(otherId);
            userFriendIds.computeIfAbsent(otherId, k -> ConcurrentHashMap.newKeySet()).add(myId);
        }
        return req.getStatus();
    }
}
