package igor.mclven.websocket.model;

/** Payload sent by clients to /app/chat.sendMessage: only the text is client-controlled. */
public record InboundMessage(String content) {}
