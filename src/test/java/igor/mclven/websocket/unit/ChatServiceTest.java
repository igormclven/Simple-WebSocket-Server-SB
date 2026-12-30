package igor.mclven.websocket.unit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import igor.mclven.websocket.config.ChatProperties;
import igor.mclven.websocket.model.ChatMessage;
import igor.mclven.websocket.model.InboundMessage;
import igor.mclven.websocket.model.MessageType;
import igor.mclven.websocket.service.ChatService;
import igor.mclven.websocket.service.InvalidMessageException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ChatServiceTest {

    private ChatProperties properties;
    private ChatService chatService;

    @BeforeEach
    void setUp() {
        properties = new ChatProperties();
        properties.getChat().setMaxContentLength(20);
        chatService = new ChatService(properties);
    }

    @Test
    void sanitizeRemovesControlCharactersAndCollapsesWhitespace() {
        assertThat(chatService.sanitize("  hello\u0000   world\n\tagain  ")).isEqualTo("hello world again");
    }

    @Test
    void sanitizeKeepsAccentsPunctuationAndEmoji() {
        assertThat(chatService.sanitize("¿Qué tal, niño? 😀 <script>")).isEqualTo("¿Qué tal, niño? 😀 <script>");
    }

    @Test
    void sanitizeHandlesNull() {
        assertThat(chatService.sanitize(null)).isEmpty();
    }

    @Test
    void rejectsBlankMessages() {
        assertThatThrownBy(() -> chatService.validateAndSanitize(new InboundMessage("   \u0001 ")))
                .isInstanceOf(InvalidMessageException.class)
                .hasMessageContaining("blank")
                .extracting("code")
                .isEqualTo("EMPTY_MESSAGE");
    }

    @Test
    void rejectsMessagesLongerThanLimit() {
        String longMessage = "a".repeat(21);
        assertThatThrownBy(() -> chatService.validateAndSanitize(new InboundMessage(longMessage)))
                .isInstanceOf(InvalidMessageException.class)
                .hasMessageContaining("20")
                .extracting("code")
                .isEqualTo("MESSAGE_TOO_LONG");
    }

    @Test
    void acceptsMessageAtLimitAfterTrimming() {
        assertThat(chatService.validateAndSanitize(new InboundMessage("  " + "a".repeat(20) + "  ")))
                .hasSize(20);
    }

    @Test
    void chatMessageAssignsIdTimestampSenderAndType() {
        ChatMessage message = chatService.chatMessage(new InboundMessage("  hi there  "), "alice");
        assertThat(message.id()).isNotBlank();
        assertThat(message.content()).isEqualTo("hi there");
        assertThat(message.sender()).isEqualTo("alice");
        assertThat(message.timestamp()).isNotNull();
        assertThat(message.type()).isEqualTo(MessageType.CHAT);
    }

    @Test
    void joinAndLeaveMessagesUseEventTypes() {
        ChatMessage join = chatService.joinMessage("alice");
        ChatMessage leave = chatService.leaveMessage("alice");
        assertThat(join.type()).isEqualTo(MessageType.JOIN);
        assertThat(join.content()).isEqualTo("alice joined the chat");
        assertThat(leave.type()).isEqualTo(MessageType.LEAVE);
        assertThat(leave.content()).isEqualTo("alice left the chat");
    }
}
