package igor.mclven.websocket.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class HttpSurfaceTest {

    @LocalServerPort int port;

    private HttpResponse<String> get(String path) throws Exception {
        return HttpClient.newHttpClient().send(
                HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).GET().build(),
                HttpResponse.BodyHandlers.ofString());
    }

    @Test
    void servesDemoPageAndStaticAssets() throws Exception {
        HttpResponse<String> page = get("/index.html");
        assertThat(page.statusCode()).isEqualTo(200);
        assertThat(page.body()).contains("STOMP Chat").contains("/js/chat.js").contains("/css/app.css");

        assertThat(get("/js/stomp-client.js").statusCode()).isEqualTo(200);
        assertThat(get("/js/chat.js").statusCode()).isEqualTo(200);
        assertThat(get("/css/app.css").statusCode()).isEqualTo(200);
    }

    @Test
    void exposesChatStatusAndHistoryRestEndpoints() throws Exception {
        HttpResponse<String> status = get("/api/chat/status");
        assertThat(status.statusCode()).isEqualTo(200);
        assertThat(status.body()).contains("participants").contains("historySize");

        assertThat(get("/api/chat/history").statusCode()).isEqualTo(200);
    }
}
