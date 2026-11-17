package com.example.indoorassist.navigation.ui;

import android.content.Context;
import android.os.Build;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.os.VibratorManager;

/** System-only vibration helper; safely does nothing on devices without a vibrator. */
public final class NavHaptics {
    private final Vibrator vibrator;

    public NavHaptics(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            VibratorManager manager = context.getSystemService(VibratorManager.class);
            vibrator = manager == null ? null : manager.getDefaultVibrator();
        } else {
            vibrator = (Vibrator) context.getSystemService(Context.VIBRATOR_SERVICE);
        }
    }

    public void play(NavScreenModel.Haptic pattern) {
        if (vibrator == null || !vibrator.hasVibrator() || pattern == null) return;
        long[] timings;
        switch (pattern) {
            case SHORT_2: timings = new long[]{0, 80, 120, 80}; break;
            case LONG_1: timings = new long[]{0, 600}; break;
            case SHORT_3: timings = new long[]{0, 80, 120, 80, 120, 80}; break;
            case SHORT_1:
            default: timings = new long[]{0, 80}; break;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) vibrator.vibrate(VibrationEffect.createWaveform(timings, -1));
        else vibrator.vibrate(timings, -1);
    }
}
