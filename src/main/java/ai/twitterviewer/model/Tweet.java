package ai.twitterviewer.model;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import java.time.Instant;
import java.util.Collections;
import java.util.List;

/** A post. */
public final class Tweet {
    private String id;
    private String url;
    @JsonDeserialize(using = AuthorDeserializer.class)
    private UserLite author;
    private String text;
    private String lang;
    private Instant createdAt;
    private Long replyCount;
    private Long repostCount;
    private Long likeCount;
    private Long quoteCount;
    private Long bookmarkCount;
    private Long viewCount;
    private List<Media> media;
    private Tweet quoted;
    private UserLite repostedBy;
    private ReplyTarget inReplyTo;
    private String conversationId;
    private boolean pinned;
    private Article article;
    private Poll poll;
    private Card card;
    private String communityNote;
    private boolean sensitive;

    public String getId() {
        return id;
    }

    public String getUrl() {
        return url;
    }

    public UserLite getAuthor() {
        return author;
    }

    public String getText() {
        return text;
    }

    /** Optional. */
    public String getLang() {
        return lang;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    /** Optional. */
    public Long getReplyCount() {
        return replyCount;
    }

    /** Optional. */
    public Long getRepostCount() {
        return repostCount;
    }

    /** Optional. */
    public Long getLikeCount() {
        return likeCount;
    }

    /** Optional. */
    public Long getQuoteCount() {
        return quoteCount;
    }

    /** Optional. */
    public Long getBookmarkCount() {
        return bookmarkCount;
    }

    /** Optional. */
    public Long getViewCount() {
        return viewCount;
    }

    public List<Media> getMedia() {
        return media == null ? Collections.emptyList() : Collections.unmodifiableList(media);
    }

    /** Optional: the quoted post. */
    public Tweet getQuoted() {
        return quoted;
    }

    /** Optional. */
    public UserLite getRepostedBy() {
        return repostedBy;
    }

    /** Optional. */
    public ReplyTarget getInReplyTo() {
        return inReplyTo;
    }

    /** Optional. */
    public String getConversationId() {
        return conversationId;
    }

    public boolean isPinned() {
        return pinned;
    }

    /** Optional. */
    public Article getArticle() {
        return article;
    }

    /** Optional. */
    public Poll getPoll() {
        return poll;
    }

    /** Optional. */
    public Card getCard() {
        return card;
    }

    /** Optional. */
    public String getCommunityNote() {
        return communityNote;
    }

    public boolean isSensitive() {
        return sensitive;
    }

    /** The post being replied to. */
    public static final class ReplyTarget {
        private String tweetId;
        private String handle;

        public String getTweetId() {
            return tweetId;
        }

        public String getHandle() {
            return handle;
        }
    }
}
