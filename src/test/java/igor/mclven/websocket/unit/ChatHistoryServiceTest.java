package igor.mclven.websocket.unit;

import static org.assertj.core.api.Assertions.assertThat;

import igor.mclven.websocket.config.ChatProperties;
import igor.mclven.websocket.model.ChatMessage;
import igor.mclven.websocket.service.ChatHistoryService;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class ChatHistoryServiceTest {

    private static ChatMessage message(String content) {
        return ChatMessage.chat(content, content, "alice", Instant.now());
    }

    @Test
    void keepsOnlyMostRecentMessages() {
        ChatProperties properties = new ChatProperties();
        properties.getChat().setHistorySize(3);
        ChatHistoryService history = new ChatHistoryService(properties);

        for (int i = 1; i <= 5; i++) {
            history.add(message("m" + i));
        }

        assertThat(history.recent()).extracting(ChatMessage::content).containsExactly("m3", "m4", "m5");
        assertThat(history.size()).isEqualTo(3);
    }

    @Test
    void returnsImmutableSnapshotAndCanBeCleared() {
        ChatHistoryService history = new ChatHistoryService(new ChatProperties());
        history.add(message("one"));
        var snapshot = history.recent();
        history.add(message("two"));
        assertThat(snapshot).hasSize(1);
        history.clear();
        assertThat(history.recent()).isEmpty();
    }
}
