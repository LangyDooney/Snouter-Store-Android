package org.explodingbacon.team1902installer;

import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * Checks the latest GitHub releases for the apps distributed by Snouter Store.
 * Each configured repository produces one callback result.
 */
public final class GitHubReleaseChecker {
    private static final String[] RELEASE_API = {
        "https://api.github.com/repos/LangyDooney/Snouter-Sorter-Android/releases/latest",
        "https://api.github.com/repos/LangyDooney/Snouter-Store-Android/releases/latest"
    };

    private static final String[] RELEASE_SOURCE_NAMES = {
        "Snouter Sorter",
        "Snouter Store"
    };

    public static final int RELEASE_SOURCE_COUNT = RELEASE_API.length;

    public interface Callback {
        void onSuccess(ReleaseInfo release);
        void onError(String message);
    }

    public static class ReleaseInfo {
        public String sourceName;
        public String version;
        public String apkName;
        public String downloadUrl;
        public String digest;
        public long size;
    }

    private GitHubReleaseChecker() { }

    public static void checkLatest(Callback callback) {
        if (callback == null) return;

        for (int i = 0; i < RELEASE_API.length; i++) {
            fetchReleaseInfo(RELEASE_API[i], RELEASE_SOURCE_NAMES[i], callback);
        }
    }

    private static void fetchReleaseInfo(
            String releaseUrl,
            String sourceName,
            Callback callback) {
        new Thread(() -> {
            HttpURLConnection connection = null;
            try {
                URL url = new URL(releaseUrl);
                connection = (HttpURLConnection) url.openConnection();
                connection.setRequestMethod("GET");
                connection.setConnectTimeout(10000);
                connection.setReadTimeout(15000);
                connection.setRequestProperty("Accept", "application/vnd.github+json");
                connection.setRequestProperty("User-Agent", "Snouter-Store");

                int responseCode = connection.getResponseCode();
                if (responseCode != HttpURLConnection.HTTP_OK) {
                    throw new Exception("GitHub returned HTTP " + responseCode
                            + " for " + sourceName);
                }

                StringBuilder response = new StringBuilder();
                try (InputStream input = connection.getInputStream();
                     BufferedReader reader = new BufferedReader(
                             new InputStreamReader(input, "UTF-8"))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        response.append(line);
                    }
                }

                JSONObject releaseJson = new JSONObject(response.toString());
                JSONArray assets = releaseJson.getJSONArray("assets");
                ReleaseInfo release = new ReleaseInfo();
                release.sourceName = sourceName;
                release.version = releaseJson.optString("tag_name", "unknown");

                for (int i = 0; i < assets.length(); i++) {
                    JSONObject asset = assets.getJSONObject(i);
                    String assetName = asset.optString("name", "");
                    if (assetName.toLowerCase(java.util.Locale.US).endsWith(".apk")) {
                        release.apkName = assetName;
                        release.downloadUrl = asset.optString("browser_download_url", "");
                        release.size = asset.optLong("size", 0L);
                        release.digest = asset.optString("digest", "");
                        break;
                    }
                }

                if (release.apkName == null || release.downloadUrl.length() == 0) {
                    throw new Exception("No downloadable APK found for " + sourceName);
                }

                postSuccess(callback, release);
            } catch (Exception e) {
                String message = e.getMessage();
                if (message == null || message.length() == 0) {
                    message = e.getClass().getSimpleName();
                }
                postError(callback, message);
            } finally {
                if (connection != null) connection.disconnect();
            }
        }, "release-check-" + sourceName.replace(' ', '-')).start();
    }

    private static void postSuccess(Callback callback, ReleaseInfo release) {
        new Handler(Looper.getMainLooper()).post(() -> callback.onSuccess(release));
    }

    private static void postError(Callback callback, String message) {
        new Handler(Looper.getMainLooper()).post(() -> callback.onError(message));
    }
}
