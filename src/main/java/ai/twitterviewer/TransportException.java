package ai.twitterviewer;

/** No usable response arrived: connection failure, dropped connection, timeout or interrupt. */
public final class TransportException extends TwitterViewerException {
    private final boolean timeout;

    TransportException(String message, boolean timeout, Throwable cause) {
        super(message, cause);
        this.timeout = timeout;
    }

    /** Whether the request ran longer than the configured timeout. */
    public boolean isTimeout() {
        return timeout;
    }
}
