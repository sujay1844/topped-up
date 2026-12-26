package home.batteries;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.NotificationManager;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.util.Log;
import android.webkit.JavascriptInterface;
import android.webkit.WebView;
import java.util.concurrent.Callable;
import org.json.JSONException;
import org.json.JSONObject;

/** Shows the setup page, or the dashboard on phones chosen to see everyone. Both pages ship inside the app. */
public class MainActivity extends Activity {
    private WebView web;

    @Override
    @SuppressLint("SetJavaScriptEnabled")
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        web = new WebView(this);
        web.setBackgroundColor(getColor(R.color.bg));
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setDomStorageEnabled(true);
        web.addJavascriptInterface(new Bridge(), "Phone");
        setContentView(web);
        SharedPreferences prefs = Config.prefs(this);
        show(prefs.getBoolean("viewer", false) && Config.paired(this) && prefs.contains("name") ? "index" : "setup");
    }

    @Override
    protected void onResume() {
        super.onResume();
        web.evaluateJavascript("window.refresh && refresh()", null);
        Tick.now(this);
    }

    @Override
    protected void onDestroy() {
        web.destroy();
        super.onDestroy();
    }

    private void show(String page) {
        web.loadUrl("file:///android_asset/" + page + ".html");
    }

    private class Bridge {
        @JavascriptInterface
        public String state() throws JSONException {
            SharedPreferences prefs = Config.prefs(MainActivity.this);
            return new JSONObject()
                    .put("paired", Config.paired(MainActivity.this))
                    .put("name", prefs.getString("name", ""))
                    .put("viewer", prefs.getBoolean("viewer", false))
                    .put("brand", Build.MANUFACTURER)
                    .put("sentAt", prefs.getLong("sentAt", 0))
                    .put("error", prefs.getString("error", ""))
                    .put("notifications", getSystemService(NotificationManager.class).areNotificationsEnabled())
                    .put("background", getSystemService(PowerManager.class).isIgnoringBatteryOptimizations(getPackageName()))
                    .put("usage", Status.canReadUsage(MainActivity.this))
                    .toString();
        }

        /** What the dashboard needs to read the family's statuses. */
        @JavascriptInterface
        public String config() throws Exception {
            SharedPreferences prefs = Config.prefs(MainActivity.this);
            return new JSONObject().put("url", Config.url(MainActivity.this)).put("room", prefs.getString("room", "")).put("key", prefs.getString("key", "")).put("code", prefs.getString("code", "")).toString();
        }

        @JavascriptInterface
        public void start() {
            pair(() -> {
                Config.start(MainActivity.this);
                return "";
            });
        }

        @JavascriptInterface
        public void join(String code) {
            pair(() -> Config.join(MainActivity.this, code));
        }

        private void pair(Callable<String> attempt) {
            new Thread(() -> {
                String problem;
                try {
                    problem = attempt.call();
                } catch (Exception e) {
                    Log.w("batteries", "Pairing failed", e);
                    problem = "Couldn’t reach the database. Check the internet connection and try again.";
                }
                String call = "paired(" + JSONObject.quote(problem) + ")";
                runOnUiThread(() -> web.evaluateJavascript(call, null));
            }).start();
        }

        @JavascriptInterface
        public void save(String name, boolean viewer) {
            Config.prefs(MainActivity.this).edit().putString("name", name.trim()).putBoolean("viewer", viewer).apply();
            Tick.now(MainActivity.this);
        }

        @JavascriptInterface
        public void open(String page) {
            runOnUiThread(() -> show(page.equals("index") ? "index" : "setup"));
        }

        @JavascriptInterface
        @SuppressLint("BatteryLife")
        public void allow(String what) {
            if (what.equals("background")) startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + getPackageName())));
            if (what.equals("usage")) startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS));
            if (what.equals("app")) startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName())));
            if (!what.equals("notifications")) return;
            if (Build.VERSION.SDK_INT >= 33 && !shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)) requestPermissions(new String[] {Manifest.permission.POST_NOTIFICATIONS}, 1);
            else startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName()));
        }
    }
}
