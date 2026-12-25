package home.batteries;

import android.app.ActivityManager;
import android.app.AppOpsManager;
import android.app.usage.NetworkStats;
import android.app.usage.NetworkStatsManager;
import android.app.usage.StorageStatsManager;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.net.ConnectivityManager;
import android.os.BatteryManager;
import android.os.Build;
import android.os.PowerManager;
import android.os.Process;
import android.os.storage.StorageManager;
import java.util.Calendar;
import org.json.JSONArray;
import org.json.JSONObject;

/** Reads this phone's current state. */
final class Status {
    static JSONObject read(Context c) throws Exception {
        Intent battery = battery(c);
        int percent = Math.round(100f * battery.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) / battery.getIntExtra(BatteryManager.EXTRA_SCALE, 100));
        ActivityManager.MemoryInfo ram = new ActivityManager.MemoryInfo();
        c.getSystemService(ActivityManager.class).getMemoryInfo(ram);
        StorageStatsManager disk = c.getSystemService(StorageStatsManager.class);
        long diskTotal = disk.getTotalBytes(StorageManager.UUID_DEFAULT);
        long diskFree = disk.getFreeBytes(StorageManager.UUID_DEFAULT);

        return new JSONObject()
                .put("name", Config.prefs(c).getString("name", ""))
                .put("seenAt", System.currentTimeMillis())
                .put("pct", percent)
                .put("plugged", battery.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0)
                .put("charging", charging(battery))
                .put("fullAt", fullAt(c, percent, charging(battery)))
                .put("temp", Math.round(battery.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10f))
                .put("heat", Build.VERSION.SDK_INT >= 29 ? c.getSystemService(PowerManager.class).getCurrentThermalStatus() : JSONObject.NULL)
                .put("ram", gigabytes(ram.totalMem - ram.availMem, ram.totalMem))
                .put("disk", gigabytes(diskTotal - diskFree, diskTotal))
                .put("mobile", megabytesToday(c, ConnectivityManager.TYPE_MOBILE))
                .put("wifi", megabytesToday(c, ConnectivityManager.TYPE_WIFI));
    }

    static boolean charging(Context c) {
        return charging(battery(c));
    }

    static boolean canReadUsage(Context c) {
        return c.getSystemService(AppOpsManager.class)
                .checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), c.getPackageName()) == AppOpsManager.MODE_ALLOWED;
    }

    private static Intent battery(Context c) {
        return c.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
    }

    private static boolean charging(Intent battery) {
        return battery.getIntExtra(BatteryManager.EXTRA_STATUS, 0) == BatteryManager.BATTERY_STATUS_CHARGING;
    }

    /** Android's own estimate, or one from this charge's pace on phones that don't provide it. */
    private static Object fullAt(Context c, int percent, boolean charging) {
        SharedPreferences prefs = Config.prefs(c);
        if (!charging) {
            prefs.edit().remove("chargeFrom").apply();
            return JSONObject.NULL;
        }
        long now = System.currentTimeMillis();
        if (!prefs.contains("chargeFrom")) prefs.edit().putInt("chargeFrom", percent).putLong("chargeSince", now).apply();
        long left = Build.VERSION.SDK_INT >= 28 ? c.getSystemService(BatteryManager.class).computeChargeTimeRemaining() : -1;
        if (left > 0) return now + left;
        int gained = percent - prefs.getInt("chargeFrom", percent);
        if (gained < 3) return JSONObject.NULL;
        return now + (100 - percent) * (now - prefs.getLong("chargeSince", now)) / gained;
    }

    private static JSONArray gigabytes(long used, long total) throws Exception {
        return new JSONArray().put(Math.round(used / 1e8) / 10.0).put(Math.round(total / 1e8) / 10.0);
    }

    @SuppressWarnings("deprecation")
    private static Object megabytesToday(Context c, int network) throws Exception {
        if (!canReadUsage(c)) return JSONObject.NULL;
        Calendar midnight = Calendar.getInstance();
        midnight.set(Calendar.HOUR_OF_DAY, 0);
        midnight.set(Calendar.MINUTE, 0);
        midnight.set(Calendar.SECOND, 0);
        NetworkStats.Bucket use = c.getSystemService(NetworkStatsManager.class)
                .querySummaryForDevice(network, null, midnight.getTimeInMillis(), System.currentTimeMillis());
        return Math.round((use.getRxBytes() + use.getTxBytes()) / 1e6);
    }
}
