final class SettlementException extends RuntimeException {

    SettlementException(String message) {
        super(message);
    }

    SettlementException(String message, Throwable cause) {
        super(message, cause);
    }
}