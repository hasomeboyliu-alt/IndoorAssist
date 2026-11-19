package com.example.indoorassist.activity;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;

import androidx.appcompat.app.AppCompatActivity;

import com.example.indoorassist.R;
import com.example.indoorassist.BuildConfig;
import android.widget.EditText;
import android.widget.Toast;
import com.example.indoorassist.navigation.StepDistanceEstimator;

/** Keeps diagnostics separate from navigation: map viewing and landmark recognition are tests. */
public final class TestHubActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_test_hub);
        androidx.appcompat.widget.SwitchCompat visualSwitch = findViewById(R.id.switch_visual_landmark_location);
        android.content.SharedPreferences preferences = getSharedPreferences("advanced_settings", MODE_PRIVATE);
        visualSwitch.setChecked(preferences.getBoolean("visual_landmark_location", false));
        visualSwitch.setOnCheckedChangeListener((button, enabled) -> preferences.edit()
                .putBoolean("visual_landmark_location", enabled).apply());
        EditText strideInput = findViewById(R.id.input_stride_m);
        strideInput.setText(String.format(java.util.Locale.US, "%.2f",
                preferences.getFloat("navigation_stride_m", (float) StepDistanceEstimator.DEFAULT_STRIDE_M)));
        findViewById(R.id.button_save_stride).setOnClickListener(view -> {
            try {
                double entered = Double.parseDouble(strideInput.getText().toString().trim());
                double stride = StepDistanceEstimator.clampStride(entered);
                preferences.edit().putFloat("navigation_stride_m", (float) stride).apply();
                strideInput.setText(String.format(java.util.Locale.US, "%.2f", stride));
                Toast.makeText(this, getString(R.string.stride_saved, stride), Toast.LENGTH_SHORT).show();
            } catch (NumberFormatException error) {
                Toast.makeText(this, R.string.stride_invalid, Toast.LENGTH_SHORT).show();
            }
        });
        findViewById(R.id.button_test_map).setOnClickListener(view ->
                startActivity(new Intent(this, NbB2MapActivity.class)));
        findViewById(R.id.button_test_visual_landmark).setOnClickListener(view ->
                startActivity(new Intent(this, VisualLandmarkTestActivity.class)));
        View debugButton = findViewById(R.id.button_test_navigation_debug);
        debugButton.setVisibility(BuildConfig.DEBUG ? android.view.View.VISIBLE : android.view.View.GONE);
        debugButton.setOnClickListener(view -> startActivity(new Intent(this, VoiceNavigationDemoActivity.class)
                .putExtra("enable_navigation_debug", true)));
        findViewById(R.id.button_test_hub_back).setOnClickListener(view -> finish());
    }
}
