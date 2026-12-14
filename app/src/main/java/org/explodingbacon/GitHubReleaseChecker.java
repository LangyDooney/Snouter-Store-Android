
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

            // Copy the current URL into a final variable for the thread.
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

            try {
                URL url = new URL(releaseUrl);
                connection = (HttpURLConnection) url.openConnection();

                connection.setRequestMethod("GET");
                connection.setConnectTimeout(10000);
                connection.setReadTimeout(10000);

                connection.setRequestProperty(
                    "Accept", "application/vnd.github+json"
                );

                connection.setRequestProperty(
                    "User-Agent", "Snouter-Store"
                );

                int responseCode = connection.getResponseCode();

                if (responseCode != 200) {
                    throw new Exception(
                        "GitHub returned HTTP " + responseCode
                    );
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

                ReleaseInfo release = new ReleaseInfo();

                release.version =
                    releaseJson.getString("tag_name");

                release.sourceName = sourceName;

                JSONArray assets =
                    releaseJson.getJSONArray("assets");

                boolean foundApk = false;

                for (int assetIndex = 0;
                     assetIndex < assets.length();
                     assetIndex++) {

                    JSONObject asset =
                        assets.getJSONObject(assetIndex);

                    String assetName = asset.getString("name");

                    if (assetName.toLowerCase().endsWith(".apk")) {

                        release.apkName = assetName;

                        release.downloadUrl =
                            asset.getString("browser_download_url");

                        release.size = asset.getLong("size");

                        release.digest =
                            asset.optString("digest", "");

                        foundApk = true;
                        break;
                    }
                }

                if (!foundApk) {
                    throw new Exception(
                        "No APK found in the latest release."
                    );
                }

                new Handler(Looper.getMainLooper()).post(
                    () -> callback.onSuccess(release)
                );

            } catch (Exception e) {

                String message = e.getMessage();

                new Handler(Looper.getMainLooper()).post(
                    () -> callback.onError(message)
                );

            } finally {

                if (connection != null) {
                    connection.disconnect();
                }
            }

        }).start();
    }
}
