package home.batteries;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.util.Log;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Set;
import org.json.JSONObject;

/** Warns once when a phone gets low, hot or silent, and clears the warning when it recovers. */
final class Alerts {
    private static final int LOW = 20, SEVERE_HEAT = 3, HOT_BATTERY = 45;
    private static final long SILENT = 2 * 60 * 60_000;

    static void check(Context c, Config config) throws Exception {
        NotificationManager manager = c.getSystemService(NotificationManager.class);
        Set<String> before = Config.prefs(c).getStringSet("alerts", new HashSet<>());
        Set<String> active = new HashSet<>();
        JSONObject all = config.fetchAll();
        for (Iterator<String> ids = all.keys(); ids.hasNext(); ) {
            String id = ids.next();
            String problem = problem(id, all.getString(id), config);
            if (problem == null) continue;
            String tag = id + problem.replaceAll("[0-9]+", "");
            active.add(tag);
            if (!before.contains(tag)) manager.notify(tag, 2, build(c, "alerts", NotificationManager.IMPORTANCE_HIGH, problem));
        }
        for (String tag : before) if (!active.contains(tag)) manager.cancel(tag, 2);
        Config.prefs(c).edit().putStringSet("alerts", active).apply();
    }

    static Notification running(Context c) {
        return build(c, "running", NotificationManager.IMPORTANCE_MIN, "Sharing this phone's battery status");
    }

    private static String problem(String id, String sealed, Config config) {
        JSONObject phone;
        try {
            phone = config.open(id, sealed);
        } catch (Exception e) {
            Log.w("batteries", "Skipped an unreadable status", e);
            return null;
        }
        String name = phone.optString("name");
        int percent = phone.optInt("pct");
        if (System.currentTimeMillis() - phone.optLong("seenAt") > SILENT) return name + " has stopped reporting, last seen at " + percent + "%";
        if (percent <= LOW && !phone.optBoolean("charging")) return name + " is at " + percent + "% and not charging";
        if (phone.optInt("heat") >= SEVERE_HEAT || phone.optInt("temp") >= HOT_BATTERY) return name + " is overheating, battery at " + phone.optInt("temp") + "°C";
        return null;
    }

    private static Notification build(Context c, String channel, int importance, String text) {
        c.getSystemService(NotificationManager.class)
                .createNotificationChannel(new NotificationChannel(channel, channel.equals("alerts") ? "Phone alerts" : "Running in the background", importance));
        return new Notification.Builder(c, channel)
                .setSmallIcon(R.drawable.bolt)
                .setContentTitle(text)
                .setContentIntent(PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE))
                .build();
    }
}
