package app.takedock.observer;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Bundle;
import android.provider.Settings;
import android.content.Intent;
import android.content.ActivityNotFoundException;

/** Opened only from Android's mode configuration screen. */
public final class ModeActivity extends Activity {
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        new AlertDialog.Builder(this).setTitle(R.string.camera_mode)
            .setMessage(R.string.mode_help)
            .setPositiveButton(R.string.mode_access, (dialog, which) -> {
                try { startActivity(new Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)); }
                catch (ActivityNotFoundException ignored) { /* OEM settings may differ. */ }
            })
            .setNegativeButton(android.R.string.cancel, null)
            .setOnDismissListener(dialog -> finish()).show();
    }
}
