package igor.mclven.websocket.service;

import igor.mclven.websocket.config.ChatProperties;
import igor.mclven.websocket.model.ChatMessage;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import org.springframework.stereotype.Service;

/** In-memory ring buffer with the most recent messages (single node demo). */
@Service
public class ChatHistoryService {

    private final Deque<ChatMessage> messages = new ArrayDeque<>();
    private final ChatProperties properties;

    public ChatHistoryService(ChatProperties properties) {
        this.properties = properties;
    }

    public synchronized void add(ChatMessage message) {
        int max = Math.max(1, properties.getChat().getHistorySize());
        messages.addLast(message);
        while (messages.size() > max) {
            messages.removeFirst();
        }
    }

    public synchronized List<ChatMessage> recent() {
        return List.copyOf(new ArrayList<>(messages));
    }

    public synchronized int size() {
        return messages.size();
    }

    public synchronized void clear() {
        messages.clear();
    }
}
