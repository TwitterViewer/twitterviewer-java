package ai.twitterviewer.model;

/** One encoding of a video. */
public final class VideoVariant {
    private String url;
    private String contentType;
    private Double bitrate;
    private Integer width;
    private Integer height;

    public String getUrl() {
        return url;
    }

    /** {@code video/mp4} or {@code application/x-mpegURL}. */
    public String getContentType() {
        return contentType;
    }

    /** Optional. */
    public Double getBitrate() {
        return bitrate;
    }

    /** Optional. */
    public Integer getWidth() {
        return width;
    }

    /** Optional. */
    public Integer getHeight() {
        return height;
    }
}
