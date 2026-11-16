package com.example.indoorassist.activity;

import android.content.Intent;
import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

import com.example.indoorassist.R;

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
        findViewById(R.id.button_test_hub_back).setOnClickListener(view -> finish());
    }
}
