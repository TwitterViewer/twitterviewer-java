package ai.twitterviewer.model;

import java.time.Instant;
import java.util.Collections;
import java.util.List;

/** A poll attached to a post. */
public final class Poll {
    private List<Option> options;
    private Long totalVotes;
    private Instant endsAt;
    private boolean ended;

    public List<Option> getOptions() {
        return options == null ? Collections.emptyList() : Collections.unmodifiableList(options);
    }

    /** Optional. */
    public Long getTotalVotes() {
        return totalVotes;
    }

    /** Optional. */
    public Instant getEndsAt() {
        return endsAt;
    }

    public boolean isEnded() {
        return ended;
    }

    /** One choice of a poll. */
    public static final class Option {
        private String label;
        private Long votes;

        public String getLabel() {
            return label;
        }

        /** Optional. */
        public Long getVotes() {
            return votes;
        }
    }
}
