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
import android.util.Log;

/** Stays alive so plugging in or unplugging is reported straight away. The alarms in Tick work without it. */
public class MonitorService extends Service {
    private final Handler handler = new Handler();
    private final BroadcastReceiver power = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent intent) {
            handler.removeCallbacksAndMessages(null);
            handler.postDelayed(() -> Tick.now(c), 4000); // the charging state settles just after the plug event
        }
    };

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
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        Notification notice = Alerts.running(this);
        if (Build.VERSION.SDK_INT >= 34) startForeground(1, notice, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        else startForeground(1, notice);
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        unregisterReceiver(power);
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
