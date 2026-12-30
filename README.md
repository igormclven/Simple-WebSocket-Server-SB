# Simple WebSocket Server

[English version](./README.en.md)

Demo de chat en tiempo real con **STOMP sobre WebSocket nativo** en **Spring Boot 4.2**, **Java 25 LTS** y **Spring Framework 7.1**, con cliente web incluido (sin CDNs ni dependencias externas) y tests unitarios e de integración.

## Requisitos

| Herramienta | Versión |
|---|---|
| JDK | 25 (LTS) o 27; el wrapper compila con `release = 25` |
| Gradle | 9.9.4 (wrapper incluido) |

No necesita base de datos ni servicios externos.

## Arranque

```bash
./gradlew bootRun        # http://localhost:8080
./gradlew clean build    # compila y ejecuta los 24 tests
```

Abre `http://localhost:8080/` para usar el chat: escribe un nombre de usuario, pulsa **Connect** y envía mensajes. Varias pestañas o navegadores se ven entre sí.

Variables de entorno:

| Variable | Default | Uso |
|---|---|---|
| `PORT` | `8080` | Puerto HTTP |
| `CHAT_HISTORY_SIZE` | `50` | Mensajes recientes guardados en memoria |
| `CHAT_MAX_CONTENT_LENGTH` | `500` | Longitud máxima de un mensaje |
| `CHAT_HEARTBEAT_MS` | `10000` | Heartbeat del broker simple y del cliente |
| `CORS_ALLOWED_ORIGINS` | vacío (`*`) | Orígenes permitidos para `/api/**` y el handshake (`app.cors.allowed-origins`, lista separada por comas) |

## Stack actualizado

| Pieza | Antes | Ahora |
|---|---|---|
| Spring Boot | 3.3.4 | **4.2.1** |
| Gradle | 8.10.1 | **9.9.4** |
| Java | 21 (toolchain) | **25** (`options.release = 25`) |
| Spring Framework | 6.1 | **7.1.1** (WebSocket, STOMP, Jackson 3) |
| Starters | `starter-web` (deprecado en 4.2) | `starter-websocket` + `starter-validation`; tests con `starter-test` y `starter-websocket-test` |
| Paquete | `igor.mclven.WebsocktetDemo` (errata) | `igor.mclven.websocket` |
| Artefacto | `WebsocktetDemo` | `simple-websocket-server` |
| Wrapper | `gradlew` sin permiso de ejecución (modo `100644`) | ejecutable (`100755`) |
| Build | fallaba en JDK 27 (`Unsupported class file major version 71`) | compila y testea en JDK 27 con `release 25` |

## Qué se corrigió

| Antes | Ahora |
|---|---|
| `Principal` siempre `null` (no había seguridad ni identidad) → `NullPointerException` en `sendMessage` y `addUser` | `UserHandshakeInterceptor` + `UserHandshakeHandler` asignan un `Principal` desde `?user=` (saneado) o un `guest-xxxxxxxx` generado |
| `WebConfig` sin `@Configuration`: el CORS nunca se aplicaba | `WebConfig` registrado, con orígenes configurables (`app.cors.allowed-origins`) y solo para `/api/**` |
| `setAllowedOrigins("http://localhost:3000")` fijo y con `withSockJS()` | WebSocket nativo en `/ws` con `setAllowedOriginPatterns` configurable; sin SockJS (los clientes modernos hablan STOMP 1.2 directo) |
| `sanitizeContent` eliminaba todo lo que no fuera `[a-zA-Z0-9\s]` (rompía acentos, `¿?`, emoji) | `ChatService` quita caracteres de control, colapsa espacios y aplica límite; el cliente pinta con `textContent` (sin `innerHTML`), así que `<script>` se muestra como texto |
| `ChatController` confiaba en `message.sender`, `type` y `timestamp` enviados por el cliente | El cliente solo envía `{ "content": "..." }` (`InboundMessage`); el servidor asigna `id`, `sender` (del `Principal`), `timestamp` y `type` |
| Sin validación de tamaño ni errores | `InvalidMessageException` (`EMPTY_MESSAGE`, `MESSAGE_TOO_LONG`) → `/user/queue/errors` con `ChatError`; `@MessageExceptionHandler` general para fallos inesperados |
| `System.out.println` y `Objects.requireNonNull` | SLF4J (`ChatService`), sin NPE: `presence.join` tolera sesión/usuario nulos |
| Sin mensajes de salida | `WebSocketEventListener` escucha `SessionDisconnectEvent`, emite `LEAVE` y actualiza `/topic/presence` |
| `taskScheduler()` sin `initialize()` | `scheduler.initialize()` y heartbeat configurable |
| `application.properties` con `server.port=8080` fijo | `application.yml` con `PORT`, historial, límites, heartbeat y CORS configurables |
| Solo `contextLoads()` como test | 24 tests: unitarios de servicio/historial/presencia/handshake, integración STOMP real con `WebSocketStompClient` (`RANDOM_PORT`) y superficie HTTP |
| Sin cliente ni UI | Página demo servida por la app en `/` (`static/index.html`), CSS local y un cliente STOMP 1.2 mínimo en JS (`stomp-client.js`, `chat.js`) |

## Endpoints

### STOMP (WebSocket nativo en `/ws`, subprotocolo `v12.stomp`)

| Destino | Dirección | Payload | Descripción |
|---|---|---|---|
| `/app/chat.addUser` | SEND | `{}` | Registra la sesión en presencia y emite `JOIN` a `/topic/public` y la lista a `/topic/presence` |
| `/app/chat.sendMessage` | SEND | `{"content":"..."}` | Valida, sanea y emite `CHAT` a `/topic/public` |
| `/app/chat.history` | SEND | `{}` | Envía el historial solo al solicitante (`/user/queue/history`) |
| `/topic/public` | SUBSCRIBE | `ChatMessage` | Todos los mensajes (`CHAT`, `JOIN`, `LEAVE`) |
| `/topic/presence` | SUBSCRIBE | `string[]` | Participantes conectados |
| `/user/queue/history` | SUBSCRIBE | `ChatMessage[]` | Historial para la sesión que lo pidió |
| `/user/queue/errors` | SUBSCRIBE | `ChatError` | Errores de validación o internos para la sesión que los provocó |

`ChatMessage`: `{ id, content, sender, timestamp, type }` con `type` ∈ `CHAT | JOIN | LEAVE`.

### HTTP

| Método | Ruta | Descripción |
|---|---|---|
| GET | `/` | Página demo del chat |
| GET | `/api/chat/status` | `{ participants, sessions, historySize }` |
| GET | `/api/chat/history` | Últimos mensajes (máximo `CHAT_HISTORY_SIZE`) |

Ejemplo con un cliente STOMP (por ejemplo `@stomp/stompjs`):

```js
const client = new StompJs.Client({ brokerURL: "ws://localhost:8080/ws?user=alice" });
client.onConnect = () => {
  client.subscribe("/topic/public", (frame) => console.log(JSON.parse(frame.body)));
  client.subscribe("/user/queue/errors", (frame) => console.error(JSON.parse(frame.body)));
  client.publish({ destination: "/app/chat.addUser", body: "{}" });
  client.publish({ destination: "/app/chat.sendMessage", body: JSON.stringify({ content: "hola" }) });
};
client.activate();
```

## Patrones y estructura

| Patrón | Dónde | Qué hace |
|---|---|---|
| Interceptor / Chain | `websocket/UserHandshakeInterceptor` | Resuelve y sanea la identidad en el handshake antes de crear la sesión |
| Strategy (identidad) | `websocket/UserHandshakeHandler` (`DefaultHandshakeHandler#determineUser`) | Convierte el atributo de sesión en `Principal`; sin Spring Security no hay otro punto de identidad |
| Observer / pub-sub | `SimpMessagingTemplate` + `/topic/*` y `/user/queue/*`, `config/WebSocketEventListener` | Los mensajes se publican a todos los suscriptores; los errores y el historial van solo al usuario |
| Event listener | `WebSocketEventListener` (`@EventListener SessionDisconnectEvent`) | Reacciona a la desconexión para emitir `LEAVE` y refrescar presencia |
| Repository / ring buffer | `service/ChatHistoryService` | Guarda los últimos N mensajes en memoria con acceso sincronizado |
| Registry / estado | `service/PresenceService` | Mapa `sessionId → username` concurrente para participantes |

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

| Suite | Cobertura |
|---|---|
| `unit/ChatServiceTest` | Saneo (controles, espacios, acentos, emoji), vacío, límite de longitud, asignación de id/sender/timestamp/tipo, mensajes `JOIN`/`LEAVE` |
| `unit/ChatHistoryServiceTest` | Límite del ring buffer, snapshot inmutable, limpieza |
| `unit/PresenceServiceTest` | Alta/baja de sesiones, participantes únicos y ordenados |
| `websocket/HandshakeIdentityTest` | Parseo de `?user=`, normalización, `guest-*`, atributos de sesión, `Principal` del handler |
| `websocket/ChatStompIntegrationTest` | STOMP real contra el servidor (`RANDOM_PORT`): broadcast con sender del servidor, dos clientes + presencia + `/api/chat/status`, historial solo al solicitante, errores a `/user/queue/errors` sin broadcast, `LEAVE` al desconectar, invitado generado |
| `web/HttpSurfaceTest` | Página demo, JS/CSS estáticos, `/api/chat/status` y `/api/chat/history` |

Total: **24 tests** en `./gradlew clean build` (verde con JDK 27 local).

## Caveats

- El broker es el `SimpleBroker` en memoria: historial y presencia viven en un solo nodo y se pierden al reiniciar. Para escalar se sustituye por un broker STOMP externo (RabbitMQ/ActiveMQ) con `enableStompBrokerRelay`.
- La identidad es la del handshake (`?user=`): cualquiera puede elegir un nombre. Es suficiente para una demo; para autenticación real se añade Spring Security y se autentica en el `CONNECT` o en el handshake.
- No se usa SockJS: los clientes deben hablar STOMP 1.2 sobre WebSocket nativo (navegadores modernos, `@stomp/stompjs`, `WebSocketStompClient` de Spring).
- `ChatService` no escapa HTML: el contrato es que el cliente renderiza texto plano (`textContent`), que es lo que hace `chat.js`.

## Licencia

MIT.
