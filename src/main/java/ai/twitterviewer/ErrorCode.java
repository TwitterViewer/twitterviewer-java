package ai.twitterviewer;

/** Error codes defined by the service ({@code error.code}). */
public enum ErrorCode {
    INVALID_INPUT,
    UNAUTHORIZED,
    FORBIDDEN,
    NOT_FOUND,
    PROTECTED,
    SUSPENDED,
    CONFLICT,
    /** The account has no Plus plan, or not enough credits. See {@link ApiException#getReason()}. */
    LIMIT_REACHED,
    RATE_LIMITED,
    UPSTREAM,
    UNSUPPORTED,
    INTERNAL,
    TURNSTILE_FAILED,
    HUMAN_CHECK_REQUIRED,
    INVALID_OR_EXPIRED_TOKEN,
    EMAIL_SEND_FAILED,
    EMAIL_NOT_CONFIGURED,
    EMAIL_BLOCKED,
    SERVICE_UNAVAILABLE,
    /**
     * A code this SDK version does not know, or a response without an error body (for example from a gateway).
     * {@link ApiException#getRawCode()} has the original value.
     */
    UNKNOWN;

    static ErrorCode fromWire(String code) {
        for (ErrorCode candidate : values()) {
            if (candidate.name().equals(code)) {
                return candidate;
            }
        }
        return UNKNOWN;
    }
}
