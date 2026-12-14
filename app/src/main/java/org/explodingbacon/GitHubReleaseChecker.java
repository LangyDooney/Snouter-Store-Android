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
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class GitHubReleaseChecker {

    private static final String[] RELEASE_API = {
        "https://api.github.com/repos/LangyDooney/Snouter-Sorter-Android/releases/latest",
        "https://api.github.com/repos/LangyDooney/Snouter-Store-Android/releases/latest"
    };

    private static final String[] RELEASE_SOURCE_NAMES = {
        "Snouter-Sorter",
        "Snouter-Store"
    };

    public static final int RELEASE_SOURCE_COUNT = RELEASE_API.length;

    public interface Callback {
        void onSuccess(ReleaseInfo release);
        void onError(String message);
        void onComplete();
    }

    public static class ReleaseInfo {
        public String version;
        public String apkName;
        public String downloadUrl;
        public String digest;
        public String sourceName;
        public long size;
    }

    public static void checkLatest(Callback callback) {
        for (int i = 0; i < RELEASE_API.length; i++) {
            final String releaseUrl = RELEASE_API[i];
            final String sourceName = RELEASE_SOURCE_NAMES[i];
            fetchReleaseInfo(releaseUrl, sourceName, callback);
        }
    }

    private static void fetchReleaseInfo(
            String releaseUrl,
            String sourceName,
            Callback callback) {

        new Thread(() -> {
            HttpURLConnection connection = null;
            Handler mainHandler = new Handler(Looper.getMainLooper());

            try {
                URL url = new URL(releaseUrl);
                connection = (HttpURLConnection) url.openConnection();
                connection.setRequestMethod("GET");
                connection.setConnectTimeout(10000);
                connection.setReadTimeout(10000);
                connection.setRequestProperty(
                        "Accept", "application/vnd.github+json");
                connection.setRequestProperty(
                        "User-Agent", "Snouter-Store");

                int responseCode = connection.getResponseCode();
                if (responseCode != 200) {
                    throw new Exception(
                            "GitHub returned HTTP " + responseCode);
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

                JSONObject releaseJson =
                        new JSONObject(response.toString());
                String version = releaseJson.getString("tag_name");
                JSONArray assets = releaseJson.getJSONArray("assets");
                List<ReleaseInfo> apkReleases = new ArrayList<>();

                // A GitHub release can contain multiple APK assets.
                for (int assetIndex = 0;
                     assetIndex < assets.length();
                     assetIndex++) {

                    JSONObject asset = assets.getJSONObject(assetIndex);
                    String assetName = asset.getString("name");

                    if (!assetName.toLowerCase(Locale.US).endsWith(".apk")) {
                        continue;
                    }

                    ReleaseInfo release = new ReleaseInfo();
                    release.version = version;
                    release.sourceName = sourceName;
                    release.apkName = assetName;
                    release.downloadUrl =
                            asset.getString("browser_download_url");
                    release.size = asset.optLong("size", 0);
                    release.digest = asset.optString("digest", "");
                    apkReleases.add(release);
                }

                if (apkReleases.isEmpty()) {
                    throw new Exception(
                            "No APK files found in the latest release.");
                }

                // Deliver every APK, then signal that this repository is done.
                mainHandler.post(() -> {
                    for (ReleaseInfo release : apkReleases) {
                        callback.onSuccess(release);
                    }
                    callback.onComplete();
                });

            } catch (Exception e) {
                String message = e.getMessage();
                mainHandler.post(() -> {
                    callback.onError(message == null
                            ? "Unknown release-check error" : message);
                    callback.onComplete();
                });

            } finally {
                if (connection != null) {
                    connection.disconnect();
                }
            }
        }).start();
    }
}
