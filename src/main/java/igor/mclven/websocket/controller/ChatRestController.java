package igor.mclven.websocket.controller;

import igor.mclven.websocket.service.ChatHistoryService;
import igor.mclven.websocket.service.PresenceService;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/chat")
public class ChatRestController {

    private final PresenceService presence;
    private final ChatHistoryService history;

    public ChatRestController(PresenceService presence, ChatHistoryService history) {
        this.presence = presence;
        this.history = history;
    }

    @GetMapping("/status")
    public Map<String, Object> status() {
        return Map.of(
                "participants", presence.participants(),
                "sessions", presence.sessionCount(),
                "historySize", history.size());
    }

    @GetMapping("/history")
    public List<igor.mclven.websocket.model.ChatMessage> history() {
        return history.recent();
    }
}
