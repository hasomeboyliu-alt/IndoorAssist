package com.example.indoorassist.activity;

import android.content.Intent;
import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

import com.example.indoorassist.R;

/** Entry point for the accessible voice-navigation demo and hardware diagnostics. */
public class MainActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        findViewById(R.id.button_voice_navigation).setOnClickListener(view ->
                startActivity(new Intent(this, VoiceNavigationDemoActivity.class)));
        findViewById(R.id.button_qr_test).setOnClickListener(view ->
                startActivity(new Intent(this, ARTestActivity.class)));
        findViewById(R.id.button_ar_tracking).setOnClickListener(view ->
                startActivity(new Intent(this, ArTrackingTestActivity.class)));
        findViewById(R.id.button_nb_b2_map).setOnClickListener(view ->
                startActivity(new Intent(this, TestHubActivity.class)));
    }
}
