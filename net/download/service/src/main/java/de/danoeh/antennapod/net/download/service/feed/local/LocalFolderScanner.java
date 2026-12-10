package de.danoeh.antennapod.net.download.service.feed.local;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.provider.DocumentsContract;
import android.util.Log;

import androidx.documentfile.provider.DocumentFile;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import de.danoeh.antennapod.model.feed.Feed;
import de.danoeh.antennapod.model.feed.SortOrder;
import de.danoeh.antennapod.model.playback.MediaType;
import de.danoeh.antennapod.net.download.service.R;
import de.danoeh.antennapod.parser.feed.util.MimeTypeUtils;
import de.danoeh.antennapod.storage.database.DBReader;
import de.danoeh.antennapod.storage.database.FeedDatabaseWriter;

public class LocalFolderScanner {
    private static final String TAG = "LocalFolderScanner";
    private static final String PREFS = "LocalFolderScanner";
    private static final String PREF_FOLDERS = "watchedFolders";
    private static final String PREF_KNOWN = "knownPodcastFolders";

    public static List<Feed> addFolder(Context context, Uri treeUri) throws IOException {
        context.getContentResolver().takePersistableUriPermission(treeUri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        Set<String> folders = new HashSet<>(prefs.getStringSet(PREF_FOLDERS, Collections.emptySet()));
        folders.add(treeUri.toString());
        prefs.edit().putStringSet(PREF_FOLDERS, folders).apply();
        return scanFolder(context, treeUri, true);
    }

    public static List<Feed> scanWatchedFolders(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        List<Feed> added = new ArrayList<>();
        for (String folder : prefs.getStringSet(PREF_FOLDERS, Collections.emptySet())) {
            try {
                added.addAll(scanFolder(context, Uri.parse(folder), false));
            } catch (Exception e) {
                Log.e(TAG, "Unable to scan " + folder + ": " + e.getMessage());
            }
        }
        return added;
    }

    private static synchronized List<Feed> scanFolder(Context context, Uri treeUri, boolean includeKnown)
            throws IOException {
        DocumentFile root = DocumentFile.fromTreeUri(context, treeUri);
        if (root == null || !root.exists() || !root.canRead()) {
            throw new IOException("Cannot read folder " + treeUri);
        }
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        Set<String> known = new HashSet<>(prefs.getStringSet(PREF_KNOWN, Collections.emptySet()));
        Set<String> existing = new HashSet<>();
        for (Feed feed : DBReader.getFeedList()) {
            existing.add(feed.getDownloadUrl());
        }

        List<Feed> added = new ArrayList<>();
        List<FastDocumentFile> children = FastDocumentFile.list(context, root.getUri());
        String rootUrl = Feed.PREFIX_LOCAL_FOLDER + treeUri;
        if (containsMedia(children) && shouldAdd(rootUrl, existing, known, includeKnown)) {
            added.add(addFeed(context, rootUrl, root.getName()));
            known.add(rootUrl);
        }
        for (FastDocumentFile child : children) {
            if (!DocumentsContract.Document.MIME_TYPE_DIR.equals(child.getType())) {
                continue;
            }
            String url = Feed.PREFIX_LOCAL_FOLDER + child.getUri();
            if (!shouldAdd(url, existing, known, includeKnown)
                    || !containsMedia(FastDocumentFile.list(context, child.getUri()))) {
                continue;
            }
            added.add(addFeed(context, url, child.getName()));
            known.add(url);
        }
        prefs.edit().putStringSet(PREF_KNOWN, known).apply();
        return added;
    }

    private static boolean shouldAdd(String url, Set<String> existing, Set<String> known, boolean includeKnown) {
        return !existing.contains(url) && (includeKnown || !known.contains(url));
    }

    private static boolean containsMedia(List<FastDocumentFile> files) {
        for (FastDocumentFile file : files) {
            String mimeType = MimeTypeUtils.getMimeType(file.getType(), file.getUri().toString());
            MediaType mediaType = MediaType.fromMimeType(mimeType);
            if (mediaType == MediaType.AUDIO || mediaType == MediaType.VIDEO) {
                return true;
            }
        }
        return false;
    }

    private static Feed addFeed(Context context, String url, String title) {
        if (title == null) {
            title = context.getString(R.string.local_folder);
        }
        Feed feed = new Feed(url, null, title);
        feed.setItems(Collections.emptyList());
        feed.setSortOrder(SortOrder.EPISODE_TITLE_A_Z);
        return FeedDatabaseWriter.updateFeed(context, feed, false);
    }
}
