package com.example.indoorassist.activity;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.MotionEvent;
import android.view.View;

import androidx.appcompat.app.AppCompatActivity;

import com.example.indoorassist.R;

/** Entry point for the accessible voice-navigation demo and hardware diagnostics. */
public class MainActivity extends AppCompatActivity {
    private static final long TEST_HUB_HOLD_MS = 3_000L;
    private final Handler holdHandler = new Handler(Looper.getMainLooper());
    private boolean testHubOpened;
    private final Runnable openTestHub = () -> {
        testHubOpened = true;
        startActivity(new Intent(this, TestHubActivity.class));
        findViewById(R.id.button_voice_navigation).performHapticFeedback(
                android.view.HapticFeedbackConstants.LONG_PRESS);
    };
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        View start = findViewById(R.id.button_voice_navigation);
        start.setOnClickListener(view -> {
            if (testHubOpened) { testHubOpened = false; return; }
            startActivity(new Intent(this, VoiceNavigationDemoActivity.class));
        });
        // Diagnostics remain available without competing with the voice-first home action.
        start.setOnTouchListener((view, event) -> {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    testHubOpened = false;
                    holdHandler.postDelayed(openTestHub, TEST_HUB_HOLD_MS);
                    break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    holdHandler.removeCallbacks(openTestHub);
                    break;
                default:
                    break;
            }
            return false;
        });
    }

    @Override protected void onDestroy() {
        holdHandler.removeCallbacks(openTestHub);
        super.onDestroy();
    }
}
