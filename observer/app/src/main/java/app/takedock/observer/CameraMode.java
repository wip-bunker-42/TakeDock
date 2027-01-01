package app.takedock.observer;

import android.app.AlarmManager;
import android.app.AutomaticZenRule;
import android.app.NotificationManager;
import android.app.NotificationManager.Policy;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.SystemClock;
import android.service.notification.Condition;
import android.service.notification.ZenPolicy;
import java.util.Map;

/** Only the Observer's camera rule is ever changed. All callbacks run on the main looper. */
public final class CameraMode extends BroadcastReceiver implements QuietSession.Policy {
    private static long deadline;
    private Context context;
    private NotificationManager manager;
    private Uri condition;
    private String id;

    public CameraMode() {} // Android also instantiates the orphan cleanup receiver.

    CameraMode(Context context) {
        this.context = context;
        manager = context.getSystemService(NotificationManager.class);
        condition = Uri.parse("condition://" + context.getPackageName() + "/open-camera");
    }

    @Override public boolean permitted() {
        return manager.isNotificationPolicyAccessGranted();
    }

    private String find() {
        for (Map.Entry<String, AutomaticZenRule> entry : manager.getAutomaticZenRules().entrySet()) {
            if (condition.equals(entry.getValue().getConditionId())) return entry.getKey();
        }
        return null;
    }

    private void setState(int state) {
        manager.setAutomaticZenRuleState(id, new Condition(condition,
            context.getString(R.string.camera_mode), state, Condition.SOURCE_CONTEXT));
    }

    @Override public void activate() {
        id = find();
        if (id == null) {
            ZenPolicy policy = new ZenPolicy.Builder().disallowAllSounds().allowMedia(true)
                .allowPriorityChannels(false).hideAllVisualEffects().build();
            id = manager.addAutomaticZenRule(new AutomaticZenRule.Builder(
                context.getString(R.string.camera_mode), condition)
                .setConfigurationActivity(new ComponentName(context, ModeActivity.class))
                .setType(AutomaticZenRule.TYPE_OTHER)
                .setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
                .setZenPolicy(policy).setEnabled(true).build());
        }
        if (id == null) throw new IllegalStateException("Camera mode unavailable");
        armCleanup();
        setState(Condition.STATE_TRUE);
    }

    @Override public boolean active() {
        if (id == null || manager.getAutomaticZenRuleState(id) != Condition.STATE_TRUE) return false;
        int filter = manager.getCurrentInterruptionFilter();
        if (filter == NotificationManager.INTERRUPTION_FILTER_ALL
                || filter == NotificationManager.INTERRUPTION_FILTER_UNKNOWN) return false;
        Policy effective = manager.getConsolidatedNotificationPolicy();
        int hidden = Policy.SUPPRESSED_EFFECT_PEEK | Policy.SUPPRESSED_EFFECT_FULL_SCREEN_INTENT;
        return (effective.priorityCategories & ~Policy.PRIORITY_CATEGORY_MEDIA) == 0
            && (effective.suppressedVisualEffects & hidden) == hidden;
    }

    @Override public void release() {
        deadline = 0;
        if (!permitted()) return;
        id = find();
        if (id != null) setState(Condition.STATE_FALSE);
        context.getSystemService(AlarmManager.class).cancel(cleanupIntent());
    }

    private PendingIntent cleanupIntent() {
        return PendingIntent.getBroadcast(context, 0, new Intent(context, CameraMode.class),
            PendingIntent.FLAG_IMMUTABLE);
    }

    static void renew(long now) {
        deadline = now + QuietSession.LEASE_MS;
    }

    private void armCleanup() {
        // Inexact backup only. Normal expiry uses the Observer's handler.
        context.getSystemService(AlarmManager.class).setAndAllowWhileIdle(
            AlarmManager.ELAPSED_REALTIME, SystemClock.elapsedRealtime() + 60_000, cleanupIntent());
    }

    @Override public void onReceive(Context context, Intent intent) {
        CameraMode mode = new CameraMode(context);
        try {
            if (SystemClock.elapsedRealtime() < deadline) mode.armCleanup();
            else mode.release();
        } catch (RuntimeException ignored) { /* Recovery also runs at the next connection. */ }
    }
}
