package home.batteries;

import android.app.Notification;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.PowerManager;
import android.util.Log;
import java.util.concurrent.locks.LockSupport;

/** Stays alive so plugging in, unplugging and "Check now" are answered straight away. The alarms in Tick work without it. */
public class MonitorService extends Service {
    private final Handler handler = new Handler();
    private final BroadcastReceiver power = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent intent) {
            handler.removeCallbacksAndMessages(null);
            handler.postDelayed(() -> Tick.now(c), 4000); // the charging state settles just after the plug event
        }
    };

    private final Thread listener = new Thread(this::listen);

    static void start(Context c) {
        try {
            c.startForegroundService(new Intent(c, MonitorService.class));
        } catch (IllegalStateException e) {
            Log.w("batteries", "Android refused the background service", e); // happens until the battery exemption is granted
        }
    }

    @Override
    public void onCreate() {
        IntentFilter events = new IntentFilter(Intent.ACTION_POWER_CONNECTED);
        events.addAction(Intent.ACTION_POWER_DISCONNECTED);
        events.addAction(Intent.ACTION_BATTERY_LOW);
        registerReceiver(power, events);
        listener.start();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        Notification notice = Alerts.running(this);
        if (Build.VERSION.SDK_INT >= 34) startForeground(1, notice, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        else startForeground(1, notice);
        LockSupport.unpark(listener);
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        unregisterReceiver(power);
        listener.interrupt();
    }

    private void listen() {
        while (!listener.isInterrupted()) {
            try {
                new Config(this).listen(Config.phoneId(this), this::answer);
            } catch (Exception e) {
                Log.w("batteries", "Stopped listening for checks", e);
            }
            LockSupport.parkNanos(60_000_000_000L); // cut short by the next report, because this timer pauses in deep sleep
        }
    }

    private void answer(String ping) {
        if (listener.isInterrupted() || ping.equals(Config.prefs(this).getString("ping", ""))) return;
        Config.prefs(this).edit().putString("ping", ping).apply();
        // Keeps a sleeping phone awake long enough to reply
        getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "batteries:check").acquire(20_000);
        Tick.now(this);
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
