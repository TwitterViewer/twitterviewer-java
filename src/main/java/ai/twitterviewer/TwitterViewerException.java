package ai.twitterviewer;

/**
 * Base class of every failure reported by the SDK. Unchecked.
 *
 * @see ApiException
 * @see TransportException
 */
public class TwitterViewerException extends RuntimeException {
    TwitterViewerException(String message, Throwable cause) {
        super(message, cause);
    }
}
