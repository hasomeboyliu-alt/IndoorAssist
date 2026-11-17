package com.example.indoorassist.activity;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;

import androidx.appcompat.app.AppCompatActivity;

import com.example.indoorassist.R;
import com.example.indoorassist.BuildConfig;

/** Keeps diagnostics separate from navigation: map viewing and landmark recognition are tests. */
public final class TestHubActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_test_hub);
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
