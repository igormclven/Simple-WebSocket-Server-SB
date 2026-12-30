package igor.mclven.websocket.service;

import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Service;

/** Tracks connected users by STOMP session id. */
@Service
public class PresenceService {

    private final Map<String, String> sessions = new ConcurrentHashMap<>();

    public void join(String sessionId, String username) {
        if (sessionId != null && username != null) {
            sessions.put(sessionId, username);
        }
    }

    public String leave(String sessionId) {
        return sessionId == null ? null : sessions.remove(sessionId);
    }

    public List<String> participants() {
        return List.copyOf(new TreeSet<>(sessions.values()));
    }

    public int sessionCount() {
        return sessions.size();
    }

    public void clear() {
        sessions.clear();
    }
}
