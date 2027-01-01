package app.takedock.observer;

import android.app.NotificationManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import java.util.function.Consumer;

/** Main-looper adapter. No policy work or ADB round trip on the capture reader. */
final class QuietController extends BroadcastReceiver {
    static final String RENEW = "app.takedock.observer.RENEW";
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final QuietSession session;
    private final PowerManager power;
    private final Consumer<String> report;
    private final Runnable check = () -> refresh(false);
    private final Runnable expire = () -> refresh(false);
    private String last;
    private boolean foreground;
    private boolean closed;

    QuietController(Context context, Consumer<String> report) {
        power = context.getSystemService(PowerManager.class);
        session = new QuietSession(new CameraMode(context));
        this.report = report;
        IntentFilter filter = new IntentFilter(NotificationManager.ACTION_NOTIFICATION_POLICY_ACCESS_GRANTED_CHANGED);
        filter.addAction(Intent.ACTION_SCREEN_OFF);
        context.registerReceiver(this, filter, Context.RECEIVER_NOT_EXPORTED);
        refresh(false);
    }

    @Override public void onReceive(Context context, Intent intent) {
        if (Intent.ACTION_SCREEN_OFF.equals(intent.getAction())) foreground = false;
        refresh(false);
    }

    void camera(boolean visible) {
        handler.post(() -> {
            if (foreground == visible || closed) return;
            foreground = visible;
            refresh(false);
        });
    }

    void renew() {
        if (foreground) refresh(true);
    }

    private void refresh(boolean reply) {
        if (closed) return;
        long now = SystemClock.elapsedRealtime();
        if (!power.isInteractive()) foreground = false;
        String status = session.update(foreground, reply, now);
        if (reply && foreground) {
            CameraMode.renew(now);
            handler.removeCallbacks(expire);
            handler.postDelayed(expire, QuietSession.LEASE_MS);
        } else if (!foreground) {
            handler.removeCallbacks(expire);
        }
        if (!status.equals(last)) {
            report.accept(status);
            last = status;
        }
        if (reply) return;
        handler.removeCallbacks(check);
        if (session.needsDesktop()) {
            if (!"permission".equals(status)) report.accept("check");
            handler.postDelayed(check, QuietSession.CHECK_MS);
        }
    }

    void close(Context context) {
        closed = true;
        handler.removeCallbacksAndMessages(null);
        session.close();
        context.unregisterReceiver(this);
    }
}
