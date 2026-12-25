package home.batteries;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.SystemClock;
import android.util.Log;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Posts a status now and books the next one: every 5 minutes while charging, otherwise every 15. */
public class Tick extends BroadcastReceiver {
    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor();

    static void now(Context c) {
        c.sendBroadcast(new Intent(c, Tick.class));
    }

    @Override
    public void onReceive(Context c, Intent intent) {
        if (Config.prefs(c).getString("name", "").isEmpty()) return;
        // Android drops notifications on a restart or update, so warn again about anything still wrong
        if (intent.getAction() != null) Config.prefs(c).edit().remove("alerts").apply();
        bookNext(c);
        MonitorService.start(c);
        PendingResult pending = goAsync();
        WORKER.execute(() -> {
            report(c);
            pending.finish();
        });
    }

    private static void bookNext(Context c) {
        PendingIntent next = PendingIntent.getBroadcast(c, 0, new Intent(c, Tick.class), PendingIntent.FLAG_IMMUTABLE);
        long minutes = Status.charging(c) ? 5 : 15;
        c.getSystemService(AlarmManager.class)
                .setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, SystemClock.elapsedRealtime() + minutes * 60_000, next);
    }

    private static void report(Context c) {
        SharedPreferences prefs = Config.prefs(c);
        try {
            Config config = new Config(c);
            config.publish(Config.phoneId(c), Status.read(c));
            prefs.edit().putLong("sentAt", System.currentTimeMillis()).remove("error").apply();
            if (prefs.getBoolean("viewer", false)) Alerts.check(c, config);
        } catch (Exception e) {
            Log.w("batteries", "Report failed", e);
            prefs.edit().putString("error", String.valueOf(e.getMessage())).apply();
        }
    }
}
