package org.explodingbacon.team1902installer;

import android.app.Activity;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.core.content.FileProvider;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

public class MainActivity extends Activity {
    private static final int INSTALL_REQUEST = 1902;
    private static final int SETTINGS_REQUEST = 1903;
    private static final int ORANGE = Color.rgb(238, 76, 35);
    private static final int GREEN = Color.rgb(80, 176, 77);

    private static class ApkItem {
        final String fileName;
        final String appName;
        final String packageName;
        final Drawable icon;
        final File localFile;

        boolean selected = true;

        ApkItem(String fileName, String appName,
                String packageName, Drawable icon, File localFile) {

            this.fileName = fileName;
            this.appName = appName;
            this.packageName = packageName;
            this.icon = icon;
            this.localFile = localFile;
        }

        String getSelectionKey() {
            if (packageName != null) return packageName;
            return localFile == null
                    ? "asset:" + fileName
                    : "download:" + localFile.getName();
        }
    }

    private interface DownloadCallback {
        void onSuccess(File file);
        void onError(String message);
    }

    private final List<ApkItem> apps = new ArrayList<>();
    private final List<ApkItem> installQueue = new ArrayList<>();
    private final List<CheckBox> checkBoxes = new ArrayList<>();
    private int nextApkIndex = 0;
    private TextView statusText, selectionText;
    private TextView releaseText;
    private boolean releaseCheckStarted = false;
    private LinearLayout appList;
    private Button installButton;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        buildScreen();
        loadApkList();
    }

    private void buildScreen() {
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setBackgroundColor(Color.rgb(246, 247, 246));

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setGravity(Gravity.CENTER);
        header.setPadding(dp(20), dp(20), dp(20), dp(20));
        header.setBackgroundColor(ORANGE);
        TextView title = new TextView(this);
        title.setText("SNOUTER STORE"); title.setTextColor(Color.WHITE);
        title.setTextSize(27); title.setGravity(Gravity.CENTER); title.setTypeface(null, 1);
        TextView subtitle = new TextView(this);
        subtitle.setText("FRC TEAM 1902  •  APP DEPLOYMENT");
        subtitle.setTextColor(Color.WHITE); subtitle.setTextSize(12);
        subtitle.setGravity(Gravity.CENTER); subtitle.setPadding(0, dp(5), 0, 0);
        header.addView(title); header.addView(subtitle); page.addView(header);

        LinearLayout selectionBar = new LinearLayout(this);
        selectionBar.setGravity(Gravity.CENTER_VERTICAL);
        selectionBar.setPadding(dp(16), dp(10), dp(16), dp(6));
        selectionText = new TextView(this);
        selectionText.setTextColor(Color.rgb(50, 60, 50)); selectionText.setTextSize(14);
        selectionBar.addView(selectionText, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        Button allButton = smallButton("Select all", GREEN);
        allButton.setOnClickListener(v -> setAllSelected(true)); selectionBar.addView(allButton);
        Button noneButton = smallButton("Select none", ORANGE);
        LinearLayout.LayoutParams noneParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, dp(40));
        noneParams.setMargins(dp(7), 0, 0, 0); noneButton.setLayoutParams(noneParams);
        noneButton.setOnClickListener(v -> setAllSelected(false)); selectionBar.addView(noneButton);
        page.addView(selectionBar);

        ScrollView scroll = new ScrollView(this);
        appList = new LinearLayout(this); appList.setOrientation(LinearLayout.VERTICAL);
        appList.setPadding(dp(16), dp(6), dp(16), dp(12)); scroll.addView(appList);
        page.addView(scroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));

        statusText = new TextView(this); statusText.setText("Loading bundled applications…");
        statusText.setTextColor(Color.rgb(55, 55, 55)); statusText.setTextSize(13);
        statusText.setPadding(dp(18), dp(7), dp(18), dp(7)); page.addView(statusText);
        installButton = new Button(this); installButton.setText("INSTALL SELECTED");
        installButton.setTextColor(Color.WHITE); installButton.setTextSize(16);
        installButton.setAllCaps(false); installButton.setBackgroundTintList(ColorStateList.valueOf(GREEN));
        installButton.setOnClickListener(v -> beginInstallation());
        LinearLayout.LayoutParams buttonParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(56));
        buttonParams.setMargins(dp(16), dp(4), dp(16), dp(16));
        page.addView(installButton, buttonParams);
        setContentView(page);

        releaseText = new TextView(this);
        releaseText.setText("GitHub: checking for releases...");
        releaseText.setTextColor(Color.rgb(80, 100, 80));
        releaseText.setTextSize(12);
        releaseText.setPadding(dp(18), dp(4), dp(18), dp(7));
        page.addView(releaseText);
    }

    private Button smallButton(String label, int color) {
        Button button = new Button(this); button.setText(label); button.setTextSize(12);
        button.setAllCaps(false); button.setTextColor(Color.WHITE); button.setMinWidth(0);
        button.setPadding(dp(8), 0, dp(8), 0);
        button.setBackgroundTintList(ColorStateList.valueOf(color));
        button.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, dp(40)));
        return button;
    }

    private void loadApkList() {

        checkForGitHubReleases();

        Map<String, Boolean> previousSelections = new HashMap<>();

        for (ApkItem app : apps) {
            previousSelections.put(
                    app.getSelectionKey(), app.selected);
        }

        Map<String, ApkItem> loadedApps = new LinkedHashMap<>();

        // Load bundled APKs.
        try {
            String[] names = getAssets().list("apps");

            if (names != null) {
                Arrays.sort(names, String.CASE_INSENSITIVE_ORDER);

                for (String name : names) {

                    if (!name.toLowerCase(Locale.US).endsWith(".apk")) {
                        continue;
                    }

                    ApkItem app = readApkDetails(name);

                    String key = app.packageName != null
                            ? app.packageName
                            : "asset:" + name;

                    loadedApps.put(key, app);
                }
            }

        } catch (Exception e) {
            statusText.setText(
                    "Could not read bundled apps: " + e.getMessage());
        }

        // Load downloaded APKs.
        File appsDir = new File(getFilesDir(), "apps");

        if (appsDir.exists()) {

            File[] downloaded = appsDir.listFiles();

            if (downloaded != null) {

                Arrays.sort(downloaded,
                        (a, b) -> a.getName().compareToIgnoreCase(b.getName()));

                for (File file : downloaded) {

                    if (!file.isFile()
                            || !file.getName().toLowerCase(Locale.US)
                                    .endsWith(".apk")) {
                        continue;
                    }

                    ApkItem app = readApkDetailsFromFile(file);

                    String key = app.packageName != null
                            ? app.packageName
                            : "download:" + file.getName();

                    loadedApps.put(key, app);
                }
            }
        }

        apps.clear();
        apps.addAll(loadedApps.values());

        // Restore previous selections.
        for (ApkItem app : apps) {
            Boolean selected =
                    previousSelections.get(app.getSelectionKey());

            if (selected != null) {
                app.selected = selected;
            }
        }

        appList.removeAllViews();
        checkBoxes.clear();

        if (apps.isEmpty()) {

            TextView empty = new TextView(this);

            empty.setText("No APKs found yet.");
            empty.setTextColor(Color.rgb(75, 75, 75));
            empty.setTextSize(15);
            empty.setPadding(dp(16), dp(20), dp(16), dp(20));
            empty.setBackgroundColor(Color.WHITE);

            appList.addView(empty);

        } else {

            for (ApkItem app : apps) {
                addAppRow(app);
            }
        }

        updateSelectionSummary();
    }

    private void checkForGitHubReleases() {

    if (releaseCheckStarted) return;

    releaseCheckStarted = true;

    releaseText.setText("GitHub: checking for releases...");

    List<String> messages = new ArrayList<>();

    final int[] checksRemaining = {
            GitHubReleaseChecker.RELEASE_SOURCE_COUNT
    };

    final int[] downloadsRemaining = {0};

    final boolean[] checksFinished = {false};

    Runnable finishIfReady = () -> {

        if (!checksFinished[0] || downloadsRemaining[0] > 0) {
            return;
        }

        releaseText.setText(
                "GitHub update check complete.\n"
                        + android.text.TextUtils.join("\n", messages));

        // Refresh the list after all downloads finish.
        loadApkList();
    };

    GitHubReleaseChecker.checkLatest(
            new GitHubReleaseChecker.Callback() {

        @Override
        public void onSuccess(
                GitHubReleaseChecker.ReleaseInfo release) {

            messages.add(
                    "Found " + release.sourceName
                            + " " + release.version);

            downloadsRemaining[0]++;

            downloadRelease(release, new DownloadCallback() {

                @Override
                public void onSuccess(File file) {

                    messages.add(
                            "Saved: " + file.getName());

                    downloadsRemaining[0]--;
                    finishIfReady.run();
                }

                @Override
                public void onError(String message) {

                    messages.add(
                            "Download failed: " + message);

                    downloadsRemaining[0]--;
                    finishIfReady.run();
                }
            });

            checksRemaining[0]--;

            if (checksRemaining[0] == 0) {
                checksFinished[0] = true;
                finishIfReady.run();
            }
        }

        @Override
        public void onError(String message) {

            messages.add("Release check failed: " + message);

            checksRemaining[0]--;

            if (checksRemaining[0] == 0) {
                checksFinished[0] = true;
                finishIfReady.run();
            }
        }
    });
}
            private void updateReleaseStatus() {

                // Wait until both repositories have responded.
                if (remaining[0] > 0) return;

                StringBuilder result = new StringBuilder();

                result.append("GitHub release check complete.\n");

                for (String release : successfulReleases) {
                    result.append("Found: ")
                          .append(release)
                          .append("\n");
                }

                for (String error : failedReleases) {
                    result.append("Check failed: ")
                          .append(error)
                          .append("\n");
                }

                releaseText.setText(result.toString());
            }
        }
    );
}

    private ApkItem readApkDetails(String fileName) {
        String label = fileName;
        String packageName = null;
        Drawable icon = getDrawable(android.R.drawable.sym_def_app_icon);
        try {
            File cacheDir = new File(getCacheDir(), "apk_metadata");
            if (!cacheDir.exists()) cacheDir.mkdirs();
            File apkCopy = new File(cacheDir, fileName);
            try (InputStream in = getAssets().open("apps/" + fileName);
                 FileOutputStream out = new FileOutputStream(apkCopy)) {
                byte[] buffer = new byte[65536]; int count;
                while ((count = in.read(buffer)) != -1) out.write(buffer, 0, count);
            }
            PackageManager pm = getPackageManager();
            PackageInfo info = pm.getPackageArchiveInfo(apkCopy.getAbsolutePath(), 0);
            packageName = info.packageName;
            if (info != null && info.applicationInfo != null) {
                info.applicationInfo.sourceDir = apkCopy.getAbsolutePath();
                info.applicationInfo.publicSourceDir = apkCopy.getAbsolutePath();
                CharSequence appLabel = pm.getApplicationLabel(info.applicationInfo);
                if (appLabel != null && appLabel.length() > 0) label = appLabel.toString();
                Drawable apkIcon = pm.getApplicationIcon(info.applicationInfo);
                if (apkIcon != null) icon = apkIcon;
            }
        } catch (Exception ignored) { }
        return new ApkItem(
        fileName, label, packageName, icon, null);
    }

    private ApkItem readApkDetailsFromFile(File apkFile) {

        String label = apkFile.getName();
        String packageName = null;

        Drawable icon = getDrawable(
                android.R.drawable.sym_def_app_icon);

        try {
            PackageManager pm = getPackageManager();

            PackageInfo info = pm.getPackageArchiveInfo(
                    apkFile.getAbsolutePath(), 0);

            if (info != null && info.applicationInfo != null) {

                info.applicationInfo.sourceDir =
                        apkFile.getAbsolutePath();

                info.applicationInfo.publicSourceDir =
                        apkFile.getAbsolutePath();

                packageName = info.packageName;

                CharSequence appLabel =
                        pm.getApplicationLabel(info.applicationInfo);

                if (appLabel != null) {
                    label = appLabel.toString();
                }

                Drawable apkIcon =
                        pm.getApplicationIcon(info.applicationInfo);

                if (apkIcon != null) {
                    icon = apkIcon;
                }
            }

        } catch (Exception ignored) { }

        return new ApkItem(
                apkFile.getName(),
                label,
                packageName,
                icon,
                apkFile);
    }

    private void addAppRow(ApkItem app) {
        LinearLayout row = new LinearLayout(this); row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL); row.setPadding(dp(10), dp(9), dp(10), dp(9));
        row.setBackgroundColor(Color.WHITE);
        ImageView iconView = new ImageView(this); iconView.setImageDrawable(app.icon);
        iconView.setScaleType(ImageView.ScaleType.FIT_CENTER);
        row.addView(iconView, new LinearLayout.LayoutParams(dp(48), dp(48)));
        LinearLayout labels = new LinearLayout(this); labels.setOrientation(LinearLayout.VERTICAL);
        labels.setPadding(dp(10), 0, dp(5), 0);
        TextView name = new TextView(this); name.setText(app.appName);
        name.setTextColor(Color.rgb(35,45,35)); name.setTextSize(15); name.setTypeface(null, 1);
        TextView file = new TextView(this); file.setText(app.fileName);
        file.setTextColor(Color.rgb(115,115,115)); file.setTextSize(11);
        labels.addView(name); labels.addView(file);
        row.addView(labels, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        CheckBox check = new CheckBox(this);
        check.setButtonTintList(new ColorStateList(
                new int[][]{new int[]{android.R.attr.state_checked}, new int[]{}},
                new int[]{GREEN, Color.GRAY}));
        check.setChecked(app.selected);
        check.setOnCheckedChangeListener((button, checked) -> {
            app.selected = checked; updateSelectionSummary();
        });
        row.addView(check); checkBoxes.add(check);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        params.setMargins(0, 0, 0, dp(8)); appList.addView(row, params);
    }

    private void setAllSelected(boolean selected) {
        for (int i = 0; i < apps.size(); i++) {
            apps.get(i).selected = selected;
            if (i < checkBoxes.size()) checkBoxes.get(i).setChecked(selected);
        }
        updateSelectionSummary();
    }

    private void updateSelectionSummary() {
        int selected = 0; for (ApkItem app : apps) if (app.selected) selected++;
        if (selectionText != null) selectionText.setText(selected + " of " + apps.size() + " selected");
        if (statusText != null && installQueue.isEmpty())
            statusText.setText(apps.size() + " app(s) available • " + selected + " selected");
        if (installButton != null) installButton.setEnabled(selected > 0);
    }

    private void beginInstallation() {
        installQueue.clear(); for (ApkItem app : apps) if (app.selected) installQueue.add(app);
        if (installQueue.isEmpty()) {
            Toast.makeText(this, "Select at least one app first.", Toast.LENGTH_SHORT).show(); return;
        }
        if (Build.VERSION.SDK_INT >= 26 && !getPackageManager().canRequestPackageInstalls()) {
            Intent settings = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:" + getPackageName()));
            startActivityForResult(settings, SETTINGS_REQUEST);
            statusText.setText("Allow Snouter Store to install apps, then return here."); return;
        }
        nextApkIndex = 0; installButton.setEnabled(false); installNextApk();
    }

    private void installNextApk() {
        if (nextApkIndex >= installQueue.size()) {
            statusText.setText("All selected installation requests have been opened.");
            Toast.makeText(this, "Snouter Store finished the selected app queue.", Toast.LENGTH_LONG).show();
            installButton.setEnabled(true); installQueue.clear(); updateSelectionSummary(); return;
        }
        ApkItem app = installQueue.get(nextApkIndex);
        statusText.setText("Opening installer " + (nextApkIndex + 1) + " of "
                + installQueue.size() + ": " + app.appName);
        try {
            File installDir = new File(getCacheDir(), "install");
            if (!installDir.exists() && !installDir.mkdirs())
                throw new IllegalStateException("Could not create temporary install folder");
            File outFile = new File(installDir, app.fileName);
            try (InputStream in = app.localFile != null
                ? new java.io.FileInputStream(app.localFile)
                : getAssets().open("apps/" + app.fileName);

            FileOutputStream out = new FileOutputStream(outFile)) {

            byte[] buffer = new byte[65536];
            int count;

            while ((count = in.read(buffer)) != -1) {
                out.write(buffer, 0, count);
            }
            }
            Uri apkUri = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", outFile);
            Intent install = new Intent(Intent.ACTION_INSTALL_PACKAGE);
            install.setData(apkUri); install.putExtra(Intent.EXTRA_RETURN_RESULT, true);
            install.setFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivityForResult(install, INSTALL_REQUEST);
        } catch (Exception e) {
            Toast.makeText(this, "Could not open " + app.appName + ": " + e.getMessage(), Toast.LENGTH_LONG).show();
            nextApkIndex++; installNextApk();
        }
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == SETTINGS_REQUEST) {
            if (Build.VERSION.SDK_INT < 26 || getPackageManager().canRequestPackageInstalls()) {
                nextApkIndex = 0; installButton.setEnabled(false); installNextApk();
            } else statusText.setText("Install permission was not enabled. Allow it in Settings and try again.");
        } else if (requestCode == INSTALL_REQUEST) { nextApkIndex++; installNextApk(); }
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private void downloadRelease(
        GitHubReleaseChecker.ReleaseInfo release,
        DownloadCallback callback) {

        new Thread(() -> {

            File temporaryFile = null;

            try {
                // Only accept downloads hosted by GitHub.
                URL url = new URL(release.downloadUrl);

                if (!"https".equalsIgnoreCase(url.getProtocol())
                        || !"github.com".equalsIgnoreCase(url.getHost())) {
                    throw new Exception("Untrusted download URL");
                }

                // Create persistent app storage.
                File appsDir = new File(getFilesDir(), "apps");

                if (!appsDir.exists() && !appsDir.mkdirs()) {
                    throw new Exception("Could not create app storage");
                }

                // Make a safe, unique filename.
                String safeName = (release.sourceName + "-"
                        + release.version + "-"
                        + release.apkName)
                        .replaceAll("[^A-Za-z0-9._-]", "_");

                File destination = new File(appsDir, safeName);
                temporaryFile = new File(appsDir, safeName + ".part");

                // Reuse a previously downloaded, verified APK.
                if (destination.exists()
                        && isValidDownload(destination, release)) {

                    File existingFile = destination;

                    runOnUiThread(() ->
                            callback.onSuccess(existingFile));

                    return;
                }

                HttpURLConnection connection =
                        (HttpURLConnection) url.openConnection();

                connection.setRequestMethod("GET");
                connection.setConnectTimeout(15000);
                connection.setReadTimeout(30000);
                connection.setInstanceFollowRedirects(true);
                connection.setRequestProperty(
                        "User-Agent", "Snouter-Store");

                try {
                    int response = connection.getResponseCode();

                    if (response != 200) {
                        throw new Exception(
                                "Download returned HTTP " + response);
                    }

                    MessageDigest digest =
                            MessageDigest.getInstance("SHA-256");

                    long downloadedBytes = 0;

                    try (InputStream input = connection.getInputStream();
                        FileOutputStream output =
                                new FileOutputStream(temporaryFile)) {

                        byte[] buffer = new byte[65536];
                        int count;

                        while ((count = input.read(buffer)) != -1) {

                            downloadedBytes += count;

                            if (release.size > 0
                                    && downloadedBytes > release.size) {
                                throw new Exception(
                                        "Download exceeded expected size");
                            }

                            output.write(buffer, 0, count);
                            digest.update(buffer, 0, count);
                        }
                    }

                    if (release.size > 0
                            && downloadedBytes != release.size) {
                        throw new Exception("Downloaded file size mismatch");
                    }

                    // Verify the SHA-256 digest if GitHub provides one.
                    if (release.digest != null
                            && release.digest.startsWith("sha256:")) {

                        String actualDigest = bytesToHex(
                                digest.digest());

                        String expectedDigest =
                                release.digest.substring(7);

                        if (!actualDigest.equalsIgnoreCase(
                                expectedDigest)) {
                            throw new Exception(
                                    "SHA-256 verification failed");
                        }
                    }

                    // Move the completed download into permanent storage.
                    if (destination.exists() && !destination.delete()) {
                        throw new Exception(
                                "Could not replace existing APK");
                    }

                    if (!temporaryFile.renameTo(destination)) {
                        throw new Exception(
                                "Could not save downloaded APK");
                    }

                    File downloadedFile = destination;

                    runOnUiThread(() ->
                            callback.onSuccess(downloadedFile));

                } finally {
                    connection.disconnect();
                }

            } catch (Exception e) {

                if (temporaryFile != null && temporaryFile.exists()) {
                    temporaryFile.delete();
                }

                String message = e.getMessage();

                runOnUiThread(() ->
                        callback.onError(message));
            }

        }).start();
    }

    private boolean isValidDownload(
        File file,
        GitHubReleaseChecker.ReleaseInfo release) {

        try {
            if (release.size > 0 && file.length() != release.size) {
                return false;
            }

            if (release.digest == null
                    || !release.digest.startsWith("sha256:")) {
                return true;
        }

        String actual = calculateSha256(file);
        String expected = release.digest.substring(7);

        return actual.equalsIgnoreCase(expected);

    } catch (Exception e) {
        return false;
    }
}

private String calculateSha256(File file) throws Exception {

    MessageDigest digest = MessageDigest.getInstance("SHA-256");

    try (InputStream input = new java.io.FileInputStream(file)) {

        byte[] buffer = new byte[65536];
        int count;

        while ((count = input.read(buffer)) != -1) {
            digest.update(buffer, 0, count);
        }
    }

    return bytesToHex(digest.digest());
}

private String bytesToHex(byte[] bytes) {

    StringBuilder result = new StringBuilder();

    for (byte b : bytes) {
        result.append(String.format(
                Locale.US, "%02x", b & 0xff));
    }

    return result.toString();
}
}
