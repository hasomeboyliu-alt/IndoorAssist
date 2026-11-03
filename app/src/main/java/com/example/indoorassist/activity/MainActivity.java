package com.example.indoorassist.activity;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.View;

import androidx.appcompat.app.AppCompatActivity;

import com.example.indoorassist.R;
import com.example.indoorassist.map.MapNode;
import com.example.indoorassist.map.MapRepository;
import com.example.indoorassist.map.MapResourcePackage;

public class MainActivity extends AppCompatActivity {
    private static final String TAG = "MainActivity";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        logHomeTestMapSummary();

        View generalNavigationButton = findViewById(R.id.button_general_navigation);
        View blindNavigationButton = findViewById(R.id.button_blind_navigation);
        View mapPreviewButton = findViewById(R.id.button_map_preview);
        View nb2fMapButton = findViewById(R.id.button_nb2f_map);
        View arTrackingButton = findViewById(R.id.button_ar_tracking);
        View visualMapButton = findViewById(R.id.button_visual_map_collection);
        View visualLandmarkButton = findViewById(R.id.button_visual_landmark);

        generalNavigationButton.setOnClickListener(view ->
                startActivity(new Intent(this, GeneralNavigationV1Activity.class)));

        blindNavigationButton.setOnClickListener(view ->
                startActivity(new Intent(this, BlindNavigationActivity.class)));

        mapPreviewButton.setOnClickListener(view ->
                startActivity(new Intent(this, ARTestActivity.class)));

        nb2fMapButton.setOnClickListener(view ->
                startActivity(new Intent(this, Nb2fMapActivity.class)));

        arTrackingButton.setOnClickListener(view ->
                startActivity(new Intent(this, ArTrackingTestActivity.class)));

        visualMapButton.setOnClickListener(view ->
                startActivity(new Intent(this, VisualMapCollectionActivity.class)));

        visualLandmarkButton.setOnClickListener(view ->
                startActivity(new Intent(this, VisualLandmarkActivity.class)));
    }

    private void logHomeTestMapSummary() {
        MapRepository mapRepository = new MapRepository();
        try {
            MapResourcePackage resourcePackage = mapRepository.loadFromAssets(this, "home_test");
            mapRepository.logSummary(resourcePackage.getMapData());
            MapNode nodeA = resourcePackage.getMapData().getNodeById("A");
            if (nodeA != null) {
                Log.d(TAG, "Node A: " + nodeA.getName()
                        + ", x = " + nodeA.getX()
                        + ", y = " + nodeA.getY());
            }
        } catch (Exception exception) {
            Log.w(TAG, "Unable to load home_test map resource package", exception);
        }
    }
}
