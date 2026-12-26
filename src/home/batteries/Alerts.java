package home.batteries;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.util.Log;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONObject;

/** Warns once when a phone gets low on charge or memory, hot or silent, and clears the warning when it recovers. */
final class Alerts {
    private static final int LOW = 15, SEVERE_HEAT = 3, HOT_BATTERY = 45, LOW_MEMORY = 15, ENOUGH_MEMORY = 20;
    private static final long SILENT = 45 * 60_000;

    static void check(Context c, Config config) throws Exception {
        NotificationManager manager = c.getSystemService(NotificationManager.class);
        Set<String> before = Config.prefs(c).getStringSet("alerts", new HashSet<>());
        Set<String> active = new HashSet<>();
        JSONObject all = config.fetchAll();
        for (Iterator<String> ids = all.keys(); ids.hasNext(); ) {
            String id = ids.next();
            if (id.startsWith(Config.PING)) continue;
            JSONObject phone = read(id, all.getString(id), config);
            if (phone == null) continue;
            for (Map.Entry<String, String> problem : problems(phone, before.contains(id + "memory")).entrySet()) {
                String tag = id + problem.getKey();
                active.add(tag);
                if (!before.contains(tag)) manager.notify(tag, 2, build(c, "alerts", NotificationManager.IMPORTANCE_HIGH, problem.getValue()));
            }
        }
        for (String tag : before) if (!active.contains(tag)) manager.cancel(tag, 2);
        Config.prefs(c).edit().putStringSet("alerts", active).apply();
    }

    static Notification running(Context c) {
        return build(c, "running", NotificationManager.IMPORTANCE_MIN, "Sharing this phone's battery status");
    }

    private static JSONObject read(String id, String sealed, Config config) {
        try {
            return config.open(id, sealed);
        } catch (Exception e) {
            Log.w("batteries", "Skipped an unreadable status", e);
            return null;
        }
    }

    /** What's wrong with a phone, by kind. Memory has to recover a little further before its warning clears, so it doesn't flicker. */
    static Map<String, String> problems(JSONObject phone, boolean memoryWasLow) {
        String name = phone.optString("name");
        int percent = phone.optInt("pct");
        if (System.currentTimeMillis() - phone.optLong("seenAt") > SILENT) return Map.of("silent", name + " has stopped reporting, last seen at " + percent + "%");
        Map<String, String> problems = new HashMap<>();
        if (percent < LOW && !phone.optBoolean("charging")) problems.put("charge", name + " is at " + percent + "% and not charging");
        if (phone.optInt("heat") >= SEVERE_HEAT || phone.optInt("temp") >= HOT_BATTERY) problems.put("heat", name + " is overheating, battery at " + phone.optInt("temp") + "°C");
        JSONArray ram = phone.optJSONArray("ram");
        if (ram == null) return problems;
        double freeMemory = 100 - 100 * ram.optDouble(0) / ram.optDouble(1);
        if (freeMemory < (memoryWasLow ? ENOUGH_MEMORY : LOW_MEMORY)) problems.put("memory", name + " is low on memory, " + (int) freeMemory + "% free");
        return problems;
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
