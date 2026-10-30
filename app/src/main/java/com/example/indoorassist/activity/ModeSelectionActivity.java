package com.example.indoorassist.activity;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;

import androidx.appcompat.app.AppCompatActivity;

import com.example.indoorassist.R;

public class ModeSelectionActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_mode_selection);

        Button generalNavigationButton = findViewById(R.id.button_general_navigation);
        Button blindNavigationButton = findViewById(R.id.button_blind_navigation);

        generalNavigationButton.setOnClickListener(view ->
                startActivity(new Intent(this, GeneralNavigationV1Activity.class)));

        blindNavigationButton.setOnClickListener(view ->
                startActivity(new Intent(this, BlindNavigationActivity.class)));
    }
}
