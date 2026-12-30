package igor.mclven.websocket.config;

import java.util.ArrayList;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app")
public class ChatProperties {

    private final Chat chat = new Chat();
    private final Cors cors = new Cors();

    public Chat getChat() {
        return chat;
    }

    public Cors getCors() {
        return cors;
    }

    public static class Chat {
        private int historySize = 50;
        private int maxContentLength = 500;
        private long heartbeatMs = 10_000;

        public int getHistorySize() {
            return historySize;
        }

        public void setHistorySize(int historySize) {
            this.historySize = historySize;
        }

        public int getMaxContentLength() {
            return maxContentLength;
        }

        public void setMaxContentLength(int maxContentLength) {
            this.maxContentLength = maxContentLength;
        }

        public long getHeartbeatMs() {
            return heartbeatMs;
        }

        public void setHeartbeatMs(long heartbeatMs) {
            this.heartbeatMs = heartbeatMs;
        }
    }

    public static class Cors {
        private List<String> allowedOrigins = new ArrayList<>();

        public List<String> getAllowedOrigins() {
            return allowedOrigins;
        }

        public void setAllowedOrigins(List<String> allowedOrigins) {
            this.allowedOrigins = allowedOrigins;
        }

        /** Empty configuration means any origin: the demo uses no cookies or credentials. */
        public String[] originPatterns() {
            if (allowedOrigins == null || allowedOrigins.isEmpty()) {
                return new String[] {"*"};
            }
            return allowedOrigins.toArray(String[]::new);
        }
    }
}
