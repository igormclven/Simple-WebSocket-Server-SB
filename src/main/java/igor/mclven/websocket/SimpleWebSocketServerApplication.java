package igor.mclven.websocket;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class SimpleWebSocketServerApplication {

    public static void main(String[] args) {
        SpringApplication.run(SimpleWebSocketServerApplication.class, args);
    }
}
