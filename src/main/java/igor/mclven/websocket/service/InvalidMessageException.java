package igor.mclven.websocket.service;

public class InvalidMessageException extends RuntimeException {

    private final String code;

    public InvalidMessageException(String code, String message) {
        super(message);
        this.code = code;
    }

    public String getCode() {
        return code;
    }
}
