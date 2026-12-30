# Simple WebSocket Server

[Versión en español](./README.md)

Real-time chat demo with **STOMP over native WebSocket** on **Spring Boot 4.2**, **Java 25 LTS** and **Spring Framework 7.1**, including a web client (no CDNs, no external dependencies) and unit + integration tests.

## Requirements

| Tool | Version |
|---|---|
| JDK | 25 (LTS) or 27; the wrapper compiles with `release = 25` |
| Gradle | 9.9.4 (wrapper included) |

No database or external services are required.

## Getting started

```bash
./gradlew bootRun        # http://localhost:8080
./gradlew clean build    # compiles and runs all 24 tests
```

Open `http://localhost:8080/` to use the chat: enter a user name, click **Connect** and send messages. Multiple tabs or browsers see each other.

Environment variables:

| Variable | Default | Purpose |
|---|---|---|
| `PORT` | `8080` | HTTP port |
| `CHAT_HISTORY_SIZE` | `50` | Recent messages kept in memory |
| `CHAT_MAX_CONTENT_LENGTH` | `500` | Maximum message length |
| `CHAT_HEARTBEAT_MS` | `10000` | Simple broker and client heartbeat |
| `CORS_ALLOWED_ORIGINS` | empty (`*`) | Allowed origins for `/api/**` and the handshake (`app.cors.allowed-origins`, comma-separated list) |

## Updated stack

| Piece | Before | Now |
|---|---|---|
| Spring Boot | 3.3.4 | **4.2.1** |
| Gradle | 8.10.1 | **9.9.4** |
| Java | 21 (toolchain) | **25** (`options.release = 25`) |
| Spring Framework | 6.1 | **7.1.1** (WebSocket, STOMP, Jackson 3) |
| Starters | `starter-web` (deprecated in 4.2) | `starter-websocket` + `starter-validation`; tests with `starter-test` and `starter-websocket-test` |
| Package | `igor.mclven.WebsocktetDemo` (typo) | `igor.mclven.websocket` |
| Artifact | `WebsocktetDemo` | `simple-websocket-server` |
| Wrapper | `gradlew` not executable (mode `100644`) | executable (`100755`) |
| Build | failed on JDK 27 (`Unsupported class file major version 71`) | compiles and tests on JDK 27 with `release 25` |

## What was fixed

| Before | Now |
|---|---|
| `Principal` always `null` (no security or identity) → `NullPointerException` in `sendMessage` and `addUser` | `UserHandshakeInterceptor` + `UserHandshakeHandler` assign a `Principal` from `?user=` (sanitized) or a generated `guest-xxxxxxxx` |
| `WebConfig` had no `@Configuration`: CORS never applied | `WebConfig` registered, origins configurable (`app.cors.allowed-origins`) and only for `/api/**` |
| Hard-coded `setAllowedOrigins("http://localhost:3000")` with `withSockJS()` | Native WebSocket at `/ws` with configurable `setAllowedOriginPatterns`; no SockJS (modern clients speak STOMP 1.2 directly) |
| `sanitizeContent` stripped everything outside `[a-zA-Z0-9\s]` (broke accents, `¿?`, emoji) | `ChatService` removes control characters, collapses whitespace and enforces the limit; the client renders with `textContent` (no `innerHTML`), so `<script>` shows as text |
| `ChatController` trusted client-sent `sender`, `type` and `timestamp` | Clients only send `{ "content": "..." }` (`InboundMessage`); the server sets `id`, `sender` (from `Principal`), `timestamp` and `type` |
| No size validation or errors | `InvalidMessageException` (`EMPTY_MESSAGE`, `MESSAGE_TOO_LONG`) → `/user/queue/errors` with `ChatError`; general `@MessageExceptionHandler` for unexpected failures |
| `System.out.println` and `Objects.requireNonNull` | SLF4J (`ChatService`), no NPE: `presence.join` tolerates null session/user |
| No leave messages | `WebSocketEventListener` listens to `SessionDisconnectEvent`, emits `LEAVE` and refreshes `/topic/presence` |
| `taskScheduler()` without `initialize()` | `scheduler.initialize()` and configurable heartbeat |
| `application.properties` with fixed `server.port=8080` | `application.yml` with configurable `PORT`, history, limits, heartbeat and CORS |
| Only `contextLoads()` as test | 24 tests: unit tests for service/history/presence/handshake, real STOMP integration with `WebSocketStompClient` (`RANDOM_PORT`) and HTTP surface |
| No client or UI | Demo page served by the app at `/` (`static/index.html`), local CSS and a minimal STOMP 1.2 JS client (`stomp-client.js`, `chat.js`) |

## Endpoints

### STOMP (native WebSocket at `/ws`, subprotocol `v12.stomp`)

| Destination | Direction | Payload | Description |
|---|---|---|---|
| `/app/chat.addUser` | SEND | `{}` | Registers the session in presence and emits `JOIN` to `/topic/public` plus the list to `/topic/presence` |
| `/app/chat.sendMessage` | SEND | `{"content":"..."}` | Validates, sanitizes and emits `CHAT` to `/topic/public` |
| `/app/chat.history` | SEND | `{}` | Sends the history only to the requester (`/user/queue/history`) |
| `/topic/public` | SUBSCRIBE | `ChatMessage` | All messages (`CHAT`, `JOIN`, `LEAVE`) |
| `/topic/presence` | SUBSCRIBE | `string[]` | Connected participants |
| `/user/queue/history` | SUBSCRIBE | `ChatMessage[]` | History for the session that asked |
| `/user/queue/errors` | SUBSCRIBE | `ChatError` | Validation or internal errors for the session that caused them |

`ChatMessage`: `{ id, content, sender, timestamp, type }` with `type` ∈ `CHAT | JOIN | LEAVE`.

### HTTP

| Method | Path | Description |
|---|---|---|
| GET | `/` | Chat demo page |
| GET | `/api/chat/status` | `{ participants, sessions, historySize }` |
| GET | `/api/chat/history` | Latest messages (up to `CHAT_HISTORY_SIZE`) |

Example with a STOMP client (e.g. `@stomp/stompjs`):

```js
const client = new StompJs.Client({ brokerURL: "ws://localhost:8080/ws?user=alice" });
client.onConnect = () => {
  client.subscribe("/topic/public", (frame) => console.log(JSON.parse(frame.body)));
  client.subscribe("/user/queue/errors", (frame) => console.error(JSON.parse(frame.body)));
  client.publish({ destination: "/app/chat.addUser", body: "{}" });
  client.publish({ destination: "/app/chat.sendMessage", body: JSON.stringify({ content: "hello" }) });
};
client.activate();
```

## Patterns and layout

| Pattern | Where | What it does |
|---|---|---|
| Interceptor / Chain | `websocket/UserHandshakeInterceptor` | Resolves and sanitizes identity during the handshake before the session exists |
| Strategy (identity) | `websocket/UserHandshakeHandler` (`DefaultHandshakeHandler#determineUser`) | Turns the session attribute into a `Principal`; without Spring Security there is no other identity hook |
| Observer / pub-sub | `SimpMessagingTemplate` + `/topic/*` and `/user/queue/*`, `config/WebSocketEventListener` | Messages fan out to subscribers; errors and history go to one user only |
| Event listener | `WebSocketEventListener` (`@EventListener SessionDisconnectEvent`) | Reacts to disconnects to emit `LEAVE` and refresh presence |
| Repository / ring buffer | `service/ChatHistoryService` | Stores the last N messages in memory with synchronized access |
| Registry / state | `service/PresenceService` | Concurrent `sessionId → username` map for participants |

```
src/main/java/igor/mclven/websocket/
  SimpleWebSocketServerApplication.java
  config/        ChatProperties, WebConfig, WebSocketConfig, WebSocketEventListener
  controller/    ChatController (STOMP), ChatRestController (HTTP)
  model/         ChatMessage, InboundMessage, ChatError, MessageType
  service/       ChatService, ChatHistoryService, PresenceService, InvalidMessageException
  websocket/     UserHandshakeInterceptor, UserHandshakeHandler
src/main/resources/
  application.yml
  static/        index.html, css/app.css, js/stomp-client.js, js/chat.js
```

## Tests

| Suite | Coverage |
|---|---|
| `unit/ChatServiceTest` | Sanitizing (controls, spaces, accents, emoji), blank, length limit, id/sender/timestamp/type assignment, `JOIN`/`LEAVE` messages |
| `unit/ChatHistoryServiceTest` | Ring buffer limit, immutable snapshot, clear |
| `unit/PresenceServiceTest` | Session join/leave, unique sorted participants |
| `websocket/HandshakeIdentityTest` | `?user=` parsing, normalization, `guest-*`, session attributes, handler `Principal` |
| `websocket/ChatStompIntegrationTest` | Real STOMP against the server (`RANDOM_PORT`): broadcast with server-side sender, two clients + presence + `/api/chat/status`, history only to requester, errors to `/user/queue/errors` without broadcast, `LEAVE` on disconnect, generated guest |
| `web/HttpSurfaceTest` | Demo page, static JS/CSS, `/api/chat/status` and `/api/chat/history` |

Total: **24 tests** in `./gradlew clean build` (green on the local JDK 27).

## Caveats

- The broker is the in-memory `SimpleBroker`: history and presence live in one node and are lost on restart. To scale, swap it for an external STOMP broker (RabbitMQ/ActiveMQ) with `enableStompBrokerRelay`.
- Identity comes from the handshake (`?user=`): anyone can pick a name. That is fine for a demo; real authentication needs Spring Security and authentication on `CONNECT` or the handshake.
- SockJS is not used: clients must speak STOMP 1.2 over native WebSocket (modern browsers, `@stomp/stompjs`, Spring `WebSocketStompClient`).
- `ChatService` does not escape HTML: the contract is that clients render plain text (`textContent`), which is what `chat.js` does.

## License

MIT.
