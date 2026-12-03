package ai.twitterviewer;

final class Fixtures {
    private Fixtures() {}

    static final String USER_LITE = "{\"id\":\"11348282\",\"handle\":\"NASA\",\"name\":\"NASA\",\"avatarUrl\":null,"
            + "\"verified\":true,\"verifiedType\":\"government\",\"protected\":false}";

    static final String USER = "{\"id\":\"11348282\",\"handle\":\"NASA\",\"name\":\"NASA\",\"avatarUrl\":null,"
            + "\"verified\":true,\"verifiedType\":\"government\",\"protected\":false,\"bannerUrl\":null,"
            + "\"bio\":\"Exploring\",\"location\":null,\"website\":null,\"followers\":3000000000,\"following\":1,"
            + "\"postsCount\":null,\"likesCount\":null,\"mediaCount\":null,\"createdAt\":\"2007-12-19T20:20:32.000Z\","
            + "\"pinnedTweetIds\":[\"1\"]}";

    static String tweet(String id, String quoted) {
        return "{\"id\":\"" + id + "\",\"url\":\"https://x.com/NASA/status/" + id + "\",\"author\":" + USER_LITE
                + ",\"text\":\"Liftoff \\ud83d\\ude80\",\"lang\":\"en\",\"createdAt\":\"2026-01-02T03:04:05+00:00\","
                + "\"replyCount\":1,\"repostCount\":2,\"likeCount\":3,\"quoteCount\":null,\"bookmarkCount\":null,"
                + "\"viewCount\":5000000000,"
                + "\"media\":[{\"id\":\"m1\",\"kind\":\"video\",\"url\":\"https://pbs.twimg.com/x.jpg\",\"width\":1280,"
                + "\"height\":720,\"altText\":null,\"durationMs\":1500.5,\"variants\":[{\"url\":\"https://video.twimg.com/x.mp4\","
                + "\"contentType\":\"video/mp4\",\"bitrate\":832000,\"width\":null,\"height\":null}]}],"
                + "\"quoted\":" + quoted + ",\"repostedBy\":null,\"inReplyTo\":{\"tweetId\":\"9\",\"handle\":\"esa\"},"
                + "\"conversationId\":\"" + id + "\",\"pinned\":true,"
                + "\"poll\":{\"options\":[{\"label\":\"Yes\",\"votes\":10}],\"totalVotes\":10,\"endsAt\":null,\"ended\":true},"
                + "\"card\":{\"url\":\"https://nasa.gov\",\"title\":\"NASA\",\"description\":null,\"domain\":\"nasa.gov\",\"imageUrl\":null},"
                + "\"article\":{\"id\":\"a1\",\"title\":\"T\",\"markdown\":\"# T\",\"coverUrl\":null,\"url\":\"https://x.com/i/article/a1\"},"
                + "\"communityNote\":null,\"someFutureField\":{\"a\":1}}";
    }

    static String convertResult(String author) {
        return "{\"kind\":\"thread\",\"title\":\"Liftoff\",\"sourceUrl\":\"https://x.com/NASA/status/1\",\"author\":" + author
                + ",\"markdown\":\"# Liftoff\",\"text\":\"Liftoff\",\"posts\":[" + tweet("1", tweet("2", "null"))
                + "],\"replies\":[],\"postsReturned\":2,\"wordCount\":2,\"credits\":{\"charged\":2,\"remaining\":48},"
                + "\"newTopLevelField\":true}";
    }

    static final String REPLIES = "{\"sourceUrl\":\"https://x.com/NASA/status/1\",\"replies\":[" + tweet("3", "null")
            + "],\"postsReturned\":1,\"credits\":{\"charged\":1,\"remaining\":46}}";

    static final String CREDITS = "{\"total\":3050,\"unlimited\":false,\"plan\":{\"remaining\":3000,\"granted\":3000,"
            + "\"expiresAt\":\"2027-01-01T00:00:00.000Z\"},\"purchased\":{\"remaining\":50}}";
}
