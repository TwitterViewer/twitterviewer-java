package ai.twitterviewer.model;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import java.util.Collections;
import java.util.List;

/** A converted post, thread or profile. */
public final class ConvertResult {
    private String kind;
    private String title;
    private String sourceUrl;
    @JsonDeserialize(using = AuthorDeserializer.class)
    private UserLite author;
    private String markdown;
    private String text;
    private List<Tweet> posts;
    private List<Tweet> replies;
    private int postsReturned;
    private int wordCount;
    private Billing credits;

    /** {@code post}, {@code thread}, {@code conversation} or {@code profile}. */
    public String getKind() {
        return kind;
    }

    public String getTitle() {
        return title;
    }

    public String getSourceUrl() {
        return sourceUrl;
    }

    /** A {@link User} when the full profile is available. */
    public UserLite getAuthor() {
        return author;
    }

    /** The document as Markdown, or Obsidian Markdown when that format was requested. */
    public String getMarkdown() {
        return markdown;
    }

    /** The same content as plain text. */
    public String getText() {
        return text;
    }

    public List<Tweet> getPosts() {
        return posts == null ? Collections.emptyList() : Collections.unmodifiableList(posts);
    }

    /** Filled only for the conversation scope. */
    public List<Tweet> getReplies() {
        return replies == null ? Collections.emptyList() : Collections.unmodifiableList(replies);
    }

    /** Posts, replies and quoted posts in this result; the credit cost of a first request. */
    public int getPostsReturned() {
        return postsReturned;
    }

    public int getWordCount() {
        return wordCount;
    }

    public Billing getCredits() {
        return credits;
    }
}
