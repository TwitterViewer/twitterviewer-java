package ai.twitterviewer;

import ai.twitterviewer.model.ConvertResult;
import java.io.IOException;
import java.net.URLDecoder;
import java.net.http.HttpHeaders;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** A response body as the server sent it (Markdown, text, PDF or JSON) with the values of its headers. */
public final class RenderedDocument {
    private static final Pattern UTF8_FILE_NAME = Pattern.compile("(?i)filename\\*\\s*=\\s*UTF-8''([^;\\s]+)");
    private static final Pattern FILE_NAME = Pattern.compile("(?i)filename\\s*=\\s*\"([^\"]*)\"");

    private final byte[] bytes;
    private final HttpHeaders headers;

    RenderedDocument(byte[] bytes, HttpHeaders headers) {
        this.bytes = bytes;
        this.headers = headers;
    }

    /** A copy of the body. */
    public byte[] getBytes() {
        return bytes.clone();
    }

    /** The body decoded as UTF-8. Not meaningful for PDF. */
    public String asString() {
        return new String(bytes, StandardCharsets.UTF_8);
    }

    /** Parses the body of a {@link Format#JSON} response. */
    public ConvertResult toConvertResult() {
        if (!getContentType().toLowerCase(Locale.ROOT).startsWith("application/json")) {
            throw new IllegalStateException("The document is " + getContentType() + ", not JSON; request Format.JSON");
        }
        return Json.read(bytes, ConvertResult.class);
    }

    /** Writes the body to a file, replacing it if it exists. */
    public Path writeTo(Path path) throws IOException {
        return Files.write(path, bytes);
    }

    public String getContentType() {
        return headers.firstValue("content-type").orElse("");
    }

    /**
     * Suggested file name; only on PDF responses. Prefers {@code filename*}, which carries the title in its own script,
     * over the ASCII fallback.
     */
    public Optional<String> getFileName() {
        return headers.firstValue("content-disposition").flatMap(RenderedDocument::fileName);
    }

    private static Optional<String> fileName(String disposition) {
        Matcher utf8 = UTF8_FILE_NAME.matcher(disposition);
        if (utf8.find()) {
            try {
                // URLDecoder reads "+" as a space; in a header it is a literal plus.
                return Optional.of(URLDecoder.decode(utf8.group(1).replace("+", "%2B"), StandardCharsets.UTF_8));
            } catch (IllegalArgumentException malformed) {
                // Fall through to the ASCII name.
            }
        }
        Matcher ascii = FILE_NAME.matcher(disposition);
        return ascii.find() ? Optional.of(ascii.group(1)) : Optional.empty();
    }

    /** Posts in the document, quoted posts included; only on Markdown and text bodies. */
    public OptionalInt getPostsReturned() {
        return intHeader("x-posts-returned");
    }

    /** Credits charged by this request. */
    public OptionalLong getCreditsCharged() {
        return longHeader("x-credits-charged");
    }

    /** Credits left after this request. */
    public OptionalLong getCreditsRemaining() {
        return longHeader("x-credits-remaining");
    }

    /** Requests left in the current minute; empty for accounts without a limit. */
    public OptionalInt getRateLimitRemaining() {
        return intHeader("x-ratelimit-remaining");
    }

    private OptionalLong longHeader(String name) {
        Optional<String> value = headers.firstValue(name);
        if (value.isPresent()) {
            try {
                return OptionalLong.of(Long.parseLong(value.get().trim()));
            } catch (NumberFormatException ignored) {
                return OptionalLong.empty();
            }
        }
        return OptionalLong.empty();
    }

    private OptionalInt intHeader(String name) {
        OptionalLong value = longHeader(name);
        return value.isPresent() ? OptionalInt.of((int) value.getAsLong()) : OptionalInt.empty();
    }
}
