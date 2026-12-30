package igor.mclven.websocket.service;

import igor.mclven.websocket.config.ChatProperties;
import igor.mclven.websocket.model.ChatMessage;
import igor.mclven.websocket.model.InboundMessage;
import java.time.Instant;
import java.util.UUID;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Validates and normalizes chat input. HTML is never interpreted here: the web
 * client renders every field with textContent, so sanitizing means removing
 * control characters, trimming, collapsing whitespace and enforcing the length
 * limit without stripping accents or punctuation.
 */
@Service
public class ChatService {

    private static final Logger log = LoggerFactory.getLogger(ChatService.class);
    private static final Pattern CONTROL_CHARS = Pattern.compile("[\\p{Cntrl}&&[^\\n\\t]]");
    private static final Pattern WHITESPACE = Pattern.compile("\\s+");

    private final ChatProperties properties;

    public ChatService(ChatProperties properties) {
        this.properties = properties;
    }

    public String sanitize(String content) {
        if (content == null) {
            return "";
        }
        String cleaned = CONTROL_CHARS.matcher(content).replaceAll("");
        return WHITESPACE.matcher(cleaned).replaceAll(" ").trim();
    }

    public String validateAndSanitize(InboundMessage inbound) {
        String content = sanitize(inbound == null ? null : inbound.content());
        if (content.isEmpty()) {
            throw new InvalidMessageException("EMPTY_MESSAGE", "Message content must not be blank");
        }
        int max = properties.getChat().getMaxContentLength();
        if (content.length() > max) {
            throw new InvalidMessageException(
                    "MESSAGE_TOO_LONG", "Message content must be at most " + max + " characters");
        }
        return content;
    }

    public ChatMessage chatMessage(InboundMessage inbound, String sender) {
        String content = validateAndSanitize(inbound);
        ChatMessage message = ChatMessage.chat(
                UUID.randomUUID().toString(), content, sender, Instant.now());
        log.info("chat message from={} length={}", sender, content.length());
        return message;
    }

    public ChatMessage joinMessage(String sender) {
        ChatMessage message = ChatMessage.event(
                UUID.randomUUID().toString(),
                sender + " joined the chat",
                sender,
                Instant.now(),
                igor.mclven.websocket.model.MessageType.JOIN);
        log.info("chat join user={}", sender);
        return message;
    }

    public ChatMessage leaveMessage(String sender) {
        ChatMessage message = ChatMessage.event(
                UUID.randomUUID().toString(),
                sender + " left the chat",
                sender,
                Instant.now(),
                igor.mclven.websocket.model.MessageType.LEAVE);
        log.info("chat leave user={}", sender);
        return message;
    }
}
