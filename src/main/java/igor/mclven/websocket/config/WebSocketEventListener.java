package igor.mclven.websocket.config;

import igor.mclven.websocket.model.ChatMessage;
import igor.mclven.websocket.service.ChatHistoryService;
import igor.mclven.websocket.service.ChatService;
import igor.mclven.websocket.service.PresenceService;
import java.security.Principal;
import org.springframework.context.event.EventListener;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

@Component
public class WebSocketEventListener {

    private final PresenceService presence;
    private final ChatService chatService;
    private final ChatHistoryService history;
    private final SimpMessagingTemplate messagingTemplate;

    public WebSocketEventListener(
            PresenceService presence,
            ChatService chatService,
            ChatHistoryService history,
            SimpMessagingTemplate messagingTemplate) {
        this.presence = presence;
        this.chatService = chatService;
        this.history = history;
        this.messagingTemplate = messagingTemplate;
    }

    @EventListener
    public void onDisconnect(SessionDisconnectEvent event) {
        StompHeaderAccessor accessor = StompHeaderAccessor.wrap(event.getMessage());
        String username = presence.leave(accessor.getSessionId());
        if (username != null) {
            ChatMessage leave = chatService.leaveMessage(username);
            history.add(leave);
            messagingTemplate.convertAndSend("/topic/public", leave);
            messagingTemplate.convertAndSend("/topic/presence", presence.participants());
        }
    }
}
