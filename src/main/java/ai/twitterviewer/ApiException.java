package ai.twitterviewer;

import java.util.Collections;
import java.util.Map;
import java.util.OptionalInt;

/** The server answered with an error status. Failed requests are not charged. */
public final class ApiException extends TwitterViewerException {
    private final int status;
    private final ErrorCode code;
    private final String rawCode;
    private final Integer retryAfterSec;
    private final transient Map<String, Object> details;

    ApiException(int status, String rawCode, String message, Integer retryAfterSec, Map<String, Object> details) {
        super(message, null);
        this.status = status;
        this.code = ErrorCode.fromWire(rawCode);
        this.rawCode = rawCode;
        this.retryAfterSec = retryAfterSec;
        this.details = details == null ? Collections.emptyMap() : Collections.unmodifiableMap(details);
    }

    /** HTTP status. */
    public int getStatus() {
        return status;
    }

    /** Branch on this, not on the message. */
    public ErrorCode getCode() {
        return code;
    }

    /** {@code error.code} exactly as sent, or {@code null} when the response had no error body. */
    public String getRawCode() {
        return rawCode;
    }

    /** Seconds the server asks you to wait ({@code error.retryAfterSec} or the {@code Retry-After} header). */
    public OptionalInt getRetryAfterSec() {
        return retryAfterSec == null ? OptionalInt.empty() : OptionalInt.of(retryAfterSec);
    }

    /** {@code error.details}; empty when absent. */
    public Map<String, Object> getDetails() {
        return details == null ? Collections.emptyMap() : details;
    }

    /**
     * {@code error.details.reason}, such as {@code PLUS_REQUIRED} or {@code INSUFFICIENT_CREDITS};
     * {@code null} when absent.
     */
    public String getReason() {
        Object reason = getDetails().get("reason");
        return reason instanceof String ? (String) reason : null;
    }

    @Override
    public String toString() {
        return getClass().getName() + ": " + status + " " + (rawCode == null ? code.name() : rawCode) + ": " + getMessage();
    }
}
