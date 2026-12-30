package igor.mclven.websocket.websocket;

import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;

/**
 * Resolves the chat identity from the {@code ?user=} query parameter during the
 * WebSocket handshake. Without Spring Security there is no authenticated
 * Principal, so the server assigns one here and stores it in the session.
 */
public class UserHandshakeInterceptor implements HandshakeInterceptor {

    public static final String USER_ATTRIBUTE = "chat.user";
    private static final Pattern ALLOWED = Pattern.compile("[^A-Za-z0-9_.-]");
    private static final int MAX_LENGTH = 40;

    @Override
    public boolean beforeHandshake(
            ServerHttpRequest request,
            ServerHttpResponse response,
            WebSocketHandler wsHandler,
            Map<String, Object> attributes) {
        String requested = queryParam(request.getURI(), "user");
        attributes.put(USER_ATTRIBUTE, normalize(requested));
        return true;
    }

    @Override
    public void afterHandshake(
            ServerHttpRequest request,
            ServerHttpResponse response,
            WebSocketHandler wsHandler,
            Exception exception) {}

    public static String normalize(String raw) {
        if (raw != null) {
            String cleaned = ALLOWED.matcher(raw.trim()).replaceAll("");
            if (cleaned.length() > MAX_LENGTH) {
                cleaned = cleaned.substring(0, MAX_LENGTH);
            }
            if (!cleaned.isEmpty()) {
                return cleaned;
            }
        }
        return "guest-" + UUID.randomUUID().toString().substring(0, 8).toLowerCase(Locale.ROOT);
    }

    static String queryParam(URI uri, String name) {
        if (uri == null || uri.getQuery() == null) {
            return null;
        }
        for (String pair : uri.getQuery().split("&")) {
            int idx = pair.indexOf('=');
            String key = idx >= 0 ? pair.substring(0, idx) : pair;
            if (key.equals(name)) {
                String value = idx >= 0 ? pair.substring(idx + 1) : "";
                return URLDecoder.decode(value, StandardCharsets.UTF_8);
            }
        }
        return null;
    }
}
