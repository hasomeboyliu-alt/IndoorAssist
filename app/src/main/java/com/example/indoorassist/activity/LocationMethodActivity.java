package com.example.indoorassist.activity;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

import com.example.indoorassist.R;
import com.example.indoorassist.vision.VisualLocationAvailability;

/** Lets a sighted companion choose an existing location source without changing source logic. */
public final class LocationMethodActivity extends AppCompatActivity {
    public static final String EXTRA_DESTINATION_NAME = "destination_name";
    public static final String EXTRA_METHOD = "location_method";
    public static final String METHOD_QR = "qr";
    public static final String METHOD_CAMERA = "camera";

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_location_method);
        String destination = getIntent().getStringExtra(EXTRA_DESTINATION_NAME);
        ((android.widget.TextView) findViewById(R.id.text_location_method_destination)).setText(destination == null ? "" : destination);
        findViewById(R.id.button_location_method_back).setOnClickListener(view -> finish());
        findViewById(R.id.button_location_method_qr).setOnClickListener(view -> finishWith(METHOD_QR));
        android.view.View camera = findViewById(R.id.button_location_method_camera);
        boolean visualEnabled = VisualLocationAvailability.isEnabled(getSharedPreferences("advanced_settings", MODE_PRIVATE)
                .getBoolean("visual_landmark_location", false));
        camera.setVisibility(visualEnabled ? android.view.View.VISIBLE : android.view.View.GONE);
        if (visualEnabled) camera.setOnClickListener(view -> finishWith(METHOD_CAMERA));
    }
    private void finishWith(String method) {
        setResult(Activity.RESULT_OK, new Intent().putExtra(EXTRA_METHOD, method));
        finish();
    }
}
