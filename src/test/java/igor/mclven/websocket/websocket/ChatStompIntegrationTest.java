package igor.mclven.websocket.websocket;

import static org.assertj.core.api.Assertions.assertThat;

import igor.mclven.websocket.model.ChatError;
import igor.mclven.websocket.model.ChatMessage;
import igor.mclven.websocket.model.InboundMessage;
import igor.mclven.websocket.model.MessageType;
import java.lang.reflect.Type;
import java.util.List;
import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import igor.mclven.websocket.service.ChatHistoryService;
import igor.mclven.websocket.service.PresenceService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.messaging.converter.JacksonJsonMessageConverter;
import org.springframework.messaging.simp.stomp.StompFrameHandler;
import org.springframework.messaging.simp.stomp.StompHeaders;
import org.springframework.messaging.simp.stomp.StompSession;
import org.springframework.messaging.simp.stomp.StompSessionHandlerAdapter;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ChatStompIntegrationTest {

    @LocalServerPort int port;

    @Autowired ChatHistoryService history;
    @Autowired PresenceService presence;

    private WebSocketStompClient client;

    @BeforeEach
    void setUp() {
        history.clear();
        presence.clear();
        client = new WebSocketStompClient(new StandardWebSocketClient());
        client.setMessageConverter(new JacksonJsonMessageConverter());
    }

    @AfterEach
    void tearDown() {
        client.stop();
    }

    private StompSession connect(String user) throws Exception {
        return client.connectAsync(
                        "ws://localhost:" + port + "/ws?user=" + user, new StompSessionHandlerAdapter() {})
                .get(5, TimeUnit.SECONDS);
    }

    private static <T> BlockingQueue<T> subscribe(StompSession session, String destination, Class<T> type) {
        BlockingQueue<T> queue = new LinkedBlockingQueue<>();
        session.subscribe(destination, new StompFrameHandler() {
            @Override
            public Type getPayloadType(StompHeaders headers) {
                return type;
            }

            @Override
            public void handleFrame(StompHeaders headers, Object payload) {
                queue.add(type.cast(payload));
            }
        });
        return queue;
    }

    @Test
    void broadcastsChatMessagesWithServerAssignedSenderAndTimestamp() throws Exception {
        StompSession alice = connect("alice");
        BlockingQueue<ChatMessage> publicMessages = subscribe(alice, "/topic/public", ChatMessage.class);
        Thread.sleep(200);

        alice.send("/app/chat.sendMessage", new InboundMessage("hello world"));

        ChatMessage received = publicMessages.poll(5, TimeUnit.SECONDS);
        assertThat(received).isNotNull();
        assertThat(received.content()).isEqualTo("hello world");
        assertThat(received.sender()).isEqualTo("alice");
        assertThat(received.timestamp()).isNotNull();
        assertThat(received.type()).isEqualTo(MessageType.CHAT);
        alice.disconnect();
    }

    @Test
    void twoClientsSeeJoinMessageAndPresence() throws Exception {
        StompSession alice = connect("alice");
        BlockingQueue<ChatMessage> alicePublic = subscribe(alice, "/topic/public", ChatMessage.class);
        alice.send("/app/chat.addUser", new InboundMessage(null));
        ChatMessage join = alicePublic.poll(5, TimeUnit.SECONDS);
        assertThat(join).isNotNull();
        assertThat(join.type()).isEqualTo(MessageType.JOIN);
        assertThat(join.content()).isEqualTo("alice joined the chat");

        StompSession bob = connect("bob");
        BlockingQueue<List> presence = subscribe(bob, "/topic/presence", List.class);
        bob.send("/app/chat.addUser", new InboundMessage(null));
        List<?> participants = presence.poll(5, TimeUnit.SECONDS);
        assertThat(participants.stream().map(Object::toString).toList()).contains("alice", "bob");

        String status = java.net.http.HttpClient.newHttpClient().send(
                        java.net.http.HttpRequest.newBuilder(java.net.URI.create("http://localhost:" + port + "/api/chat/status")).GET().build(),
                        java.net.http.HttpResponse.BodyHandlers.ofString())
                .body();
        assertThat(status).contains("alice").contains("bob").contains("\"sessions\":2");
        alice.disconnect();
        bob.disconnect();
    }

    @Test
    void returnsHistoryOnlyToRequester() throws Exception {
        StompSession alice = connect("alice");
        BlockingQueue<ChatMessage> publicMessages = subscribe(alice, "/topic/public", ChatMessage.class);
        Thread.sleep(200);
        alice.send("/app/chat.sendMessage", new InboundMessage("first"));
        alice.send("/app/chat.sendMessage", new InboundMessage("second"));
        publicMessages.poll(5, TimeUnit.SECONDS);
        publicMessages.poll(5, TimeUnit.SECONDS);

        BlockingQueue<List> history = subscribe(alice, "/user/queue/history", List.class);
        alice.send("/app/chat.history", new InboundMessage(null));
        List<?> received = history.poll(5, TimeUnit.SECONDS);
        assertThat(received).isNotNull();
        assertThat(received).hasSize(2);
        alice.disconnect();
    }

    @Test
    void invalidMessagesGoToSenderErrorQueueWithoutBroadcast() throws Exception {
        StompSession alice = connect("alice");
        BlockingQueue<ChatMessage> publicMessages = subscribe(alice, "/topic/public", ChatMessage.class);
        BlockingQueue<ChatError> errors = subscribe(alice, "/user/queue/errors", ChatError.class);
        Thread.sleep(200);

        alice.send("/app/chat.sendMessage", new InboundMessage("   "));
        ChatError empty = errors.poll(5, TimeUnit.SECONDS);
        assertThat(empty).isNotNull();
        assertThat(empty.code()).isEqualTo("EMPTY_MESSAGE");

        alice.send("/app/chat.sendMessage", new InboundMessage("x".repeat(501)));
        ChatError tooLong = errors.poll(5, TimeUnit.SECONDS);
        assertThat(tooLong).isNotNull();
        assertThat(tooLong.code()).isEqualTo("MESSAGE_TOO_LONG");

        assertThat(publicMessages.poll(500, TimeUnit.MILLISECONDS)).isNull();
        alice.disconnect();
    }

    @Test
    void disconnectBroadcastsLeaveAndUpdatesPresence() throws Exception {
        StompSession alice = connect("alice");
        BlockingQueue<ChatMessage> publicMessages = subscribe(alice, "/topic/public", ChatMessage.class);
        alice.send("/app/chat.addUser", new InboundMessage(null));
        publicMessages.poll(5, TimeUnit.SECONDS);

        StompSession bob = connect("bob");
        BlockingQueue<ChatMessage> bobPublic = subscribe(bob, "/topic/public", ChatMessage.class);
        Thread.sleep(200);
        alice.disconnect();

        ChatMessage leave = bobPublic.poll(5, TimeUnit.SECONDS);
        assertThat(leave).isNotNull();
        assertThat(leave.type()).isEqualTo(MessageType.LEAVE);
        assertThat(leave.sender()).isEqualTo("alice");
        bob.disconnect();
    }

    @Test
    void missingUserQueryParamGetsGeneratedGuestPrincipal() throws Exception {
        StompSession guest = client.connectAsync(
                        "ws://localhost:" + port + "/ws", new StompSessionHandlerAdapter() {})
                .get(5, TimeUnit.SECONDS);
        BlockingQueue<ChatMessage> publicMessages = subscribe(guest, "/topic/public", ChatMessage.class);
        Thread.sleep(200);
        guest.send("/app/chat.sendMessage", new InboundMessage("anonymous hello"));
        ChatMessage received = publicMessages.poll(5, TimeUnit.SECONDS);
        assertThat(received).isNotNull();
        assertThat(received.sender()).startsWith("guest-");
        guest.disconnect();
    }
}
