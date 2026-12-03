package ai.twitterviewer.model;

/** A link preview. */
public final class Card {
    private String url;
    private String title;
    private String description;
    private String domain;
    private String imageUrl;

    public String getUrl() {
        return url;
    }

    /** Optional. */
    public String getTitle() {
        return title;
    }

    /** Optional. */
    public String getDescription() {
        return description;
    }

    /** Optional. */
    public String getDomain() {
        return domain;
    }

    /** Optional. */
    public String getImageUrl() {
        return imageUrl;
    }
}
