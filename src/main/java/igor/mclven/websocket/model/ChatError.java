package igor.mclven.websocket.model;

import java.time.Instant;

public record ChatError(String code, String message, Instant timestamp) {

    public static ChatError of(String code, String message) {
        return new ChatError(code, message, Instant.now());
    }
}
