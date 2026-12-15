package de.danoeh.antennapod.net.download.service.feed.local;

import android.content.Context;
import android.net.Uri;
import android.text.TextUtils;
import android.util.Log;

import androidx.annotation.Nullable;

import org.apache.commons.io.FilenameUtils;
import org.apache.commons.io.IOUtils;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

import de.danoeh.antennapod.model.feed.Feed;
import de.danoeh.antennapod.model.feed.FeedItem;
import de.danoeh.antennapod.net.common.AntennapodHttpClient;
import de.danoeh.antennapod.parser.feed.FeedHandler;
import de.danoeh.antennapod.parser.feed.util.DateUtils;
import de.danoeh.antennapod.storage.preferences.UserPreferences;
import okhttp3.Request;
import okhttp3.Response;

class OnlineShowNotesFinder {
    private static final String TAG = "OnlineShowNotesFinder";
    private static final int MIN_PARTIAL_MATCH_LENGTH = 8;

    @Nullable
    static String apply(Context context, String podcastTitle, List<FeedItem> items, @Nullable Uri infoFile) {
        JSONObject info = readInfo(context, infoFile);
        JSONObject episodes = info == null ? null : info.optJSONObject("episodes");
        String feedUrl = info == null ? "" : info.optString("feed_url", "");
        for (FeedItem item : items) {
            JSONObject episode = episodeInfo(item, episodes);
            String published = episode == null ? "" : episode.optString("published", "");
            Date date = published.isEmpty() ? null : DateUtils.parse(published);
            if (date != null) {
                item.setPubDate(date);
            }
        }
        if (TextUtils.isEmpty(feedUrl)) {
            feedUrl = OnlineArtworkFinder.findFeedUrl(podcastTitle);
        }
        if (TextUtils.isEmpty(feedUrl)) {
            return null;
        }
        File file = null;
        try {
            file = File.createTempFile("shownotes", ".xml", context.getCacheDir());
            Request request = new Request.Builder().url(feedUrl).build();
            try (Response response = AntennapodHttpClient.getHttpClient().newCall(request).execute()) {
                if (!response.isSuccessful() || response.body() == null) {
                    return null;
                }
                try (InputStream in = response.body().byteStream();
                        OutputStream out = new FileOutputStream(file)) {
                    IOUtils.copy(in, out);
                }
            }
            Feed onlineFeed = new Feed(feedUrl, null);
            onlineFeed.setLocalFileUrl(file.getAbsolutePath());
            new FeedHandler().parseFeed(onlineFeed);
            if (onlineFeed.getItems() != null) {
                for (FeedItem item : items) {
                    FeedItem match = findEpisode(item, episodeInfo(item, episodes), onlineFeed.getItems());
                    if (match != null && !TextUtils.isEmpty(match.getDescription())) {
                        item.setDescriptionIfLonger(match.getDescription());
                    }
                    if (match != null && match.getPubDate() != null) {
                        item.setPubDate(match.getPubDate());
                    }
                }
            }
            return TextUtils.isEmpty(onlineFeed.getDescription()) ? null : onlineFeed.getDescription();
        } catch (Exception e) {
            Log.d(TAG, "Unable to load show notes for " + podcastTitle + ": " + e.getMessage());
            return null;
        } finally {
            if (file != null) {
                file.delete();
            }
        }
    }

    static void applyCategory(Context context, long feedId, @Nullable Uri infoFile) {
        JSONObject info = readInfo(context, infoFile);
        if (info == null || !info.has("category")) {
            return;
        }
        String category = info.optString("category", "").trim();
        int order = category.isEmpty() ? Integer.MAX_VALUE : info.optInt("category_order", Integer.MAX_VALUE - 1);
        UserPreferences.setFeedCategory(feedId, category, order);
    }

    @Nullable
    private static JSONObject readInfo(Context context, @Nullable Uri infoFile) {
        if (infoFile == null) {
            return null;
        }
        try (InputStream in = context.getContentResolver().openInputStream(infoFile)) {
            return new JSONObject(IOUtils.toString(in, StandardCharsets.UTF_8));
        } catch (Exception e) {
            Log.d(TAG, "Unable to read " + infoFile + ": " + e.getMessage());
            return null;
        }
    }

    @Nullable
    private static JSONObject episodeInfo(FeedItem item, @Nullable JSONObject episodes) {
        if (episodes == null || item.getLink() == null) {
            return null;
        }
        return episodes.optJSONObject(FilenameUtils.removeExtension(item.getLink()));
    }

    @Nullable
    private static FeedItem findEpisode(FeedItem item, @Nullable JSONObject info, List<FeedItem> onlineItems) {
        List<String> names = new ArrayList<>();
        if (info != null) {
            String audioUrl = info.optString("audio_url", "");
            for (FeedItem onlineItem : onlineItems) {
                if (!audioUrl.isEmpty() && onlineItem.getMedia() != null
                        && audioUrl.equals(onlineItem.getMedia().getDownloadUrl())) {
                    return onlineItem;
                }
            }
            names.add(OnlineArtworkFinder.normalize(info.optString("title", "")));
        }
        if (item.getTitle() != null) {
            names.add(OnlineArtworkFinder.normalize(item.getTitle()));
        }
        if (item.getLink() != null) {
            names.add(OnlineArtworkFinder.normalize(FilenameUtils.removeExtension(item.getLink())));
        }
        for (String name : names) {
            for (FeedItem onlineItem : onlineItems) {
                if (!name.isEmpty() && name.equals(normalizedTitle(onlineItem))) {
                    return onlineItem;
                }
            }
        }
        for (String name : names) {
            if (name.length() < MIN_PARTIAL_MATCH_LENGTH) {
                continue;
            }
            FeedItem partialMatch = null;
            int partialMatches = 0;
            for (FeedItem onlineItem : onlineItems) {
                String onlineName = normalizedTitle(onlineItem);
                if (onlineName.length() >= MIN_PARTIAL_MATCH_LENGTH
                        && (onlineName.contains(name) || name.contains(onlineName))) {
                    partialMatch = onlineItem;
                    partialMatches++;
                }
            }
            if (partialMatches == 1) {
                return partialMatch;
            }
        }
        return null;
    }

    private static String normalizedTitle(FeedItem item) {
        return item.getTitle() == null ? "" : OnlineArtworkFinder.normalize(item.getTitle());
    }
}
