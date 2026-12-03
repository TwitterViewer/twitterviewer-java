package ai.twitterviewer;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Options of a conversion. Immutable; only the options you set are sent, everything else uses the server default.
 *
 * <pre>{@code
 * ConvertOptions options = ConvertOptions.builder().scope(Scope.CONVERSATION).stats(Stats.OFF).build();
 * }</pre>
 */
public final class ConvertOptions {
    private static final ConvertOptions DEFAULTS = builder().build();

    private final Map<String, Object> parameters;
    private final Format format;

    private ConvertOptions(Map<String, Object> parameters, Format format) {
        this.parameters = parameters;
        this.format = format;
    }

    /** Options with every value left to the server. */
    public static ConvertOptions defaults() {
        return DEFAULTS;
    }

    public static Builder builder() {
        return new Builder();
    }

    /** A builder pre-filled with these options. */
    public Builder toBuilder() {
        Builder builder = new Builder();
        builder.parameters.putAll(parameters);
        builder.format = format;
        return builder;
    }

    /** The requested format, or {@code null} when it was not set. */
    public Format getFormat() {
        return format;
    }

    /** Request parameters in API spelling. Values are {@code String}, {@code Integer} or {@code Boolean}. */
    Map<String, Object> parameters() {
        return new LinkedHashMap<>(parameters);
    }

    /** Builder of {@link ConvertOptions}. */
    public static final class Builder {
        private final Map<String, Object> parameters = new LinkedHashMap<>();
        private Format format;

        private Builder() {}

        /** Post links only. */
        public Builder scope(Scope scope) {
            return put("scope", scope);
        }

        public Builder format(Format format) {
            this.format = format;
            return put("format", format);
        }

        public Builder stats(Stats stats) {
            return put("stats", stats);
        }

        /** Profile links only: how many recent posts, 1 to 200 (default 20). Fewer can come back. */
        public Builder max(int max) {
            parameters.put("max", max);
            return this;
        }

        /** Profile links only: include the account's replies. */
        public Builder replies(boolean replies) {
            parameters.put("replies", replies);
            return this;
        }

        /** Profile links only: include reposts. */
        public Builder reposts(boolean reposts) {
            parameters.put("reposts", reposts);
            return this;
        }

        /** Page size when the format is PDF. */
        public Builder paper(Paper paper) {
            return put("paper", paper);
        }

        public ConvertOptions build() {
            return new ConvertOptions(new LinkedHashMap<>(parameters), format);
        }

        private Builder put(String name, WireValue value) {
            if (value == null) {
                parameters.remove(name);
            } else {
                parameters.put(name, value.value());
            }
            return this;
        }
    }
}
