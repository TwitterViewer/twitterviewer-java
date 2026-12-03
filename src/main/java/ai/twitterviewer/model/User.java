package ai.twitterviewer.model;

import java.time.Instant;
import java.util.Collections;
import java.util.List;

/** A full profile. */
public final class User extends UserLite {
    private String bannerUrl;
    private String bio;
    private String location;
    private String website;
    private Long followers;
    private Long following;
    private Long postsCount;
    private Long likesCount;
    private Long mediaCount;
    private Instant createdAt;
    private List<String> pinnedTweetIds;

    /** Optional. */
    public String getBannerUrl() {
        return bannerUrl;
    }

    public String getBio() {
        return bio;
    }

    /** Optional. */
    public String getLocation() {
        return location;
    }

    /** Optional. */
    public String getWebsite() {
        return website;
    }

    /** Optional. */
    public Long getFollowers() {
        return followers;
    }

    /** Optional. */
    public Long getFollowing() {
        return following;
    }

    /** Optional. */
    public Long getPostsCount() {
        return postsCount;
    }

    /** Optional. */
    public Long getLikesCount() {
        return likesCount;
    }

    /** Optional. */
    public Long getMediaCount() {
        return mediaCount;
    }

    /** Optional. */
    public Instant getCreatedAt() {
        return createdAt;
    }

    public List<String> getPinnedTweetIds() {
        return pinnedTweetIds == null ? Collections.emptyList() : Collections.unmodifiableList(pinnedTweetIds);
    }
}
