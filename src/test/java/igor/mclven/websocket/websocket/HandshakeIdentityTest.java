package igor.mclven.websocket.websocket;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.web.socket.server.HandshakeInterceptor;

class HandshakeIdentityTest {

    private final UserHandshakeInterceptor interceptor = new UserHandshakeInterceptor();
    private final UserHandshakeHandler handler = new UserHandshakeHandler();

    @Test
    void readsUserQueryParameter() {
        assertThat(UserHandshakeInterceptor.queryParam(URI.create("ws://localhost/ws?user=alice"), "user"))
                .isEqualTo("alice");
        assertThat(UserHandshakeInterceptor.queryParam(URI.create("ws://localhost/ws?user=alice%20b"), "user"))
                .isEqualTo("alice b");
        assertThat(UserHandshakeInterceptor.queryParam(URI.create("ws://localhost/ws"), "user"))
                .isNull();
    }

    @Test
    void normalizesUserNames() {
        assertThat(UserHandshakeInterceptor.normalize("  alice  ")).isEqualTo("alice");
        assertThat(UserHandshakeInterceptor.normalize("alice<script>")).isEqualTo("alicescript");
        assertThat(UserHandshakeInterceptor.normalize("a".repeat(80))).hasSize(40);
        assertThat(UserHandshakeInterceptor.normalize("   ")).startsWith("guest-").hasSize(14);
        assertThat(UserHandshakeInterceptor.normalize(null)).startsWith("guest-");
    }

    private static ServerHttpRequest request(String uri) {
        return (ServerHttpRequest) java.lang.reflect.Proxy.newProxyInstance(
                ServerHttpRequest.class.getClassLoader(),
                new Class<?>[] {ServerHttpRequest.class},
                (proxy, method, args) -> {
                    if (method.getName().equals("getURI")) {
                        return URI.create(uri);
                    }
                    if (method.getName().equals("getMethod")) {
                        return HttpMethod.GET;
                    }
                    if (method.getName().equals("toString")) {
                        return "GET " + uri;
                    }
                    return null;
                });
    }

    @Test
    void storesNormalizedUserInSessionAttributes() {
        Map<String, Object> attributes = new HashMap<>();

        boolean accepted = interceptor.beforeHandshake(request("ws://localhost/ws?user=alice"), null, null, attributes);

        assertThat(accepted).isTrue();
        assertThat(attributes).containsEntry(UserHandshakeInterceptor.USER_ATTRIBUTE, "alice");
    }

    @Test
    void handshakeHandlerBuildsPrincipalFromAttributes() {
        var principal = handler.determineUser(
                request("ws://localhost/ws"), null, Map.of(UserHandshakeInterceptor.USER_ATTRIBUTE, "alice"));
        assertThat(principal).isNotNull();
        assertThat(principal.getName()).isEqualTo("alice");

        var generated = handler.determineUser(request("ws://localhost/ws"), null, Map.of());
        assertThat(generated.getName()).startsWith("guest-");
    }

    @Test
    void interceptorImplementsSpringContract() {
        assertThat(interceptor).isInstanceOf(HandshakeInterceptor.class);
    }
}
