package igor.mclven.websocket.controller;

import igor.mclven.websocket.model.ChatMessage;
import igor.mclven.websocket.model.InboundMessage;
import igor.mclven.websocket.service.ChatHistoryService;
import igor.mclven.websocket.service.ChatService;
import igor.mclven.websocket.service.InvalidMessageException;
import igor.mclven.websocket.service.PresenceService;
import java.security.Principal;
import java.util.List;
import org.springframework.messaging.handler.annotation.MessageExceptionHandler;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.SendTo;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.messaging.simp.annotation.SendToUser;
import org.springframework.stereotype.Controller;

@Controller
public class ChatController {

    private final ChatService chatService;
    private final ChatHistoryService history;
    private final PresenceService presence;
    private final SimpMessagingTemplate messagingTemplate;

    public ChatController(
            ChatService chatService,
            ChatHistoryService history,
            PresenceService presence,
            SimpMessagingTemplate messagingTemplate) {
        this.chatService = chatService;
        this.history = history;
        this.presence = presence;
        this.messagingTemplate = messagingTemplate;
    }

    @MessageMapping("/chat.sendMessage")
    @SendTo("/topic/public")
    public ChatMessage sendMessage(InboundMessage inbound, Principal principal) {
        ChatMessage message = chatService.chatMessage(inbound, principal.getName());
        history.add(message);
        return message;
    }

    @MessageMapping("/chat.addUser")
    @SendTo("/topic/public")
    public ChatMessage addUser(
            InboundMessage inbound, SimpMessageHeaderAccessor headers, Principal principal) {
        presence.join(headers.getSessionId(), principal.getName());
        ChatMessage join = chatService.joinMessage(principal.getName());
        history.add(join);
        messagingTemplate.convertAndSend("/topic/presence", presence.participants());
        return join;
    }

    @MessageMapping("/chat.history")
    @SendToUser("/queue/history")
    public List<ChatMessage> history() {
        return history.recent();
    }

    @MessageExceptionHandler(InvalidMessageException.class)
    @SendToUser("/queue/errors")
    public igor.mclven.websocket.model.ChatError handleInvalid(InvalidMessageException ex) {
        return igor.mclven.websocket.model.ChatError.of(ex.getCode(), ex.getMessage());
    }

    @MessageExceptionHandler(Exception.class)
    @SendToUser("/queue/errors")
    public igor.mclven.websocket.model.ChatError handleUnexpected(Exception ex) {
        return igor.mclven.websocket.model.ChatError.of("INTERNAL_ERROR", "Unexpected server error");
    }
}
