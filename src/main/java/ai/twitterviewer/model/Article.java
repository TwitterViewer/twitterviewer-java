package ai.twitterviewer.model;

/** A long-form X article. */
public final class Article {
    private String id;
    private String title;
    private String markdown;
    private String coverUrl;
    private String url;

    public String getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    /** Article body as Markdown; preview text when the body is not available. */
    public String getMarkdown() {
        return markdown;
    }

    /** Optional. */
    public String getCoverUrl() {
        return coverUrl;
    }

    public String getUrl() {
        return url;
    }
}
