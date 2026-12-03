package ai.twitterviewer.model;

import java.util.Collections;
import java.util.List;

/** Replies under a post. */
public final class RepliesResult {
    private String sourceUrl;
    private List<Tweet> replies;
    private int postsReturned;
    private Billing credits;

    public String getSourceUrl() {
        return sourceUrl;
    }

    public List<Tweet> getReplies() {
        return replies == null ? Collections.emptyList() : Collections.unmodifiableList(replies);
    }

    /** Length of {@code replies}. Quoted posts are not counted here but are charged. */
    public int getPostsReturned() {
        return postsReturned;
    }

    public Billing getCredits() {
        return credits;
    }
}
