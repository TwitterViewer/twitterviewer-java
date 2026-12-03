package ai.twitterviewer.model;

import com.fasterxml.jackson.annotation.JsonProperty;

/** The author fields every post carries. */
public class UserLite {
    private String id;
    private String handle;
    private String name;
    private String avatarUrl;
    private boolean verified;
    private String verifiedType;
    @JsonProperty("protected")
    private boolean isProtected;

    public String getId() {
        return id;
    }

    /** Username without @. */
    public String getHandle() {
        return handle;
    }

    public String getName() {
        return name;
    }

    /** Optional. */
    public String getAvatarUrl() {
        return avatarUrl;
    }

    public boolean isVerified() {
        return verified;
    }

    /** Optional: {@code blue}, {@code business} or {@code government}. */
    public String getVerifiedType() {
        return verifiedType;
    }

    /** Whether the account is protected. */
    public boolean isProtected() {
        return isProtected;
    }
}
