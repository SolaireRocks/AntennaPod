package de.danoeh.antennapod.net.download.service.feed.local;

import android.text.TextUtils;
import android.util.Log;

import androidx.annotation.Nullable;

import java.net.URLEncoder;
import java.util.Locale;

import de.danoeh.antennapod.net.common.AntennapodHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import org.json.JSONArray;
import org.json.JSONObject;

class OnlineArtworkFinder {
    private static final String TAG = "OnlineArtworkFinder";
    private static final String SEARCH_URL = "https://itunes.apple.com/search?media=podcast&term=%s";
    private static final int MIN_PARTIAL_MATCH_LENGTH = 8;

    private interface ValueGetter {
        String get(JSONObject podcast);
    }

    @Nullable
    static String find(String title) {
        return search(title, podcast -> podcast.optString("artworkUrl600", podcast.optString("artworkUrl100", "")));
    }

    @Nullable
    static String findFeedUrl(String title) {
        return search(title, podcast -> podcast.optString("feedUrl", ""));
    }

    @Nullable
    private static String search(String title, ValueGetter valueGetter) {
        if (TextUtils.isEmpty(title)) {
            return null;
        }
        String wanted = normalize(title);
        if (wanted.isEmpty()) {
            return null;
        }
        try {
            String url = String.format(SEARCH_URL, URLEncoder.encode(title, "UTF-8"));
            Request request = new Request.Builder().url(url).build();
            try (Response response = AntennapodHttpClient.getHttpClient().newCall(request).execute()) {
                if (!response.isSuccessful() || response.body() == null) {
                    return null;
                }
                JSONArray results = new JSONObject(response.body().string()).getJSONArray("results");
                String partialMatch = null;
                for (int i = 0; i < results.length(); i++) {
                    JSONObject podcast = results.getJSONObject(i);
                    String artwork = valueGetter.get(podcast);
                    String name = normalize(podcast.optString("collectionName", ""));
                    if (artwork.isEmpty() || name.isEmpty()) {
                        continue;
                    }
                    if (name.equals(wanted)) {
                        return artwork;
                    }
                    if (partialMatch == null && Math.min(name.length(), wanted.length()) >= MIN_PARTIAL_MATCH_LENGTH
                            && (name.contains(wanted) || wanted.contains(name))) {
                        partialMatch = artwork;
                    }
                }
                return partialMatch;
            }
        } catch (Exception e) {
            Log.d(TAG, "Unable to find podcast " + title + ": " + e.getMessage());
            return null;
        }
    }

    static String normalize(String text) {
        return text.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]", "");
    }
}
