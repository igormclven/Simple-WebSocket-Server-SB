package igor.mclven.websocket.model;

import java.time.Instant;

public record ChatMessage(String id, String content, String sender, Instant timestamp, MessageType type) {

    public static ChatMessage chat(String id, String content, String sender, Instant timestamp) {
        return new ChatMessage(id, content, sender, timestamp, MessageType.CHAT);
    }

    public static ChatMessage event(String id, String content, String sender, Instant timestamp, MessageType type) {
        return new ChatMessage(id, content, sender, timestamp, type);
    }
}
