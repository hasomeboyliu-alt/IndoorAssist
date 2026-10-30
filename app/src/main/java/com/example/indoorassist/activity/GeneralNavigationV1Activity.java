package com.example.indoorassist.activity;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.speech.tts.TextToSpeech;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import com.example.indoorassist.R;
import com.example.indoorassist.location.QrLocation;
import com.example.indoorassist.location.QrLocationResolver;
import com.example.indoorassist.map.AStarPathFinder;
import com.example.indoorassist.map.MapNode;
import com.example.indoorassist.map.MapRepository;
import com.example.indoorassist.map.MapResourcePackage;
import com.example.indoorassist.map.Route;
import com.example.indoorassist.navigation.NavigationEngine;
import com.example.indoorassist.navigation.NavigationInstruction;
import com.example.indoorassist.speech.TtsManager;

import java.util.Collections;
import java.util.List;
import java.util.Locale;

public class GeneralNavigationV1Activity extends AppCompatActivity {
    private static final String SAVED_QR = "current_qr";
    private final TtsManager ttsManager = TtsManager.getInstance();
    private final QrLocationResolver locationResolver = new QrLocationResolver();
    private final AStarPathFinder pathFinder = new AStarPathFinder();
    private final NavigationEngine navigationEngine = new NavigationEngine();
    private MapResourcePackage resourcePackage;
    private QrLocation currentLocation;
    private List<NavigationInstruction> instructions = Collections.emptyList();
    private TextView locationText;
    private TextView routeText;
    private Spinner destinationSpinner;
    private Button speakButton;
    private boolean ttsReady;

    private final ActivityResultLauncher<Intent> qrScanner = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(), result -> {
                Intent data = result.getData();
                if (result.getResultCode() != Activity.RESULT_OK || data == null) {
                    showLocationError(getString(R.string.navigation_scan_cancelled));
                    return;
                }
                setCurrentLocation(data.getStringExtra(QrScanActivity.EXTRA_QR_VALUE), true);
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_general_navigation_v1);
        locationText = findViewById(R.id.text_v1_location);
        routeText = findViewById(R.id.text_v1_route);
        destinationSpinner = findViewById(R.id.spinner_v1_destination);
        speakButton = findViewById(R.id.button_v1_speak);
        Button scanButton = findViewById(R.id.button_v1_scan);
        Button findButton = findViewById(R.id.button_v1_find);
        ttsManager.acquire(this, status -> ttsReady = status == TextToSpeech.SUCCESS);

        try {
            resourcePackage = new MapRepository().loadFromAssets(this, "home_test");
            ((TextView) findViewById(R.id.text_v1_map)).setText(
                    "Map: " + resourcePackage.getMapData().getMapId());
            ArrayAdapter<MapNode> adapter = new ArrayAdapter<>(this,
                    android.R.layout.simple_spinner_item, resourcePackage.getMapData().getNodes());
            adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
            destinationSpinner.setAdapter(adapter);
            if (savedInstanceState != null) {
                String savedQr = savedInstanceState.getString(SAVED_QR);
                if (savedQr != null) {
                    setCurrentLocation(savedQr, false);
                }
            }
        } catch (Exception exception) {
            routeText.setText(R.string.map_load_failed);
            scanButton.setEnabled(false);
            findButton.setEnabled(false);
        }

        destinationSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                clearRoute();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
                clearRoute();
            }
        });
        scanButton.setOnClickListener(view -> {
            currentLocation = null;
            locationText.setText(R.string.navigation_current_unknown);
            clearRoute();
            qrScanner.launch(new Intent(this, QrScanActivity.class));
        });
        findButton.setOnClickListener(view -> createRoute());
        speakButton.setOnClickListener(view -> speakRoutePreview());
        findViewById(R.id.button_v1_legacy).setOnClickListener(view ->
                startActivity(new Intent(this, NavigationActivity.class)));
    }

    private void setCurrentLocation(String qrValue, boolean announce) {
        currentLocation = locationResolver.resolve(resourcePackage, qrValue);
        clearRoute();
        if (currentLocation == null) {
            showLocationError(getString(R.string.navigation_unknown_qr));
            return;
        }
        MapNode node = currentLocation.getNode();
        locationText.setText(getString(R.string.navigation_current,
                currentLocation.getQrId(), node.getId(), node.getName()));
        if (announce) {
            speak(getString(R.string.navigation_location_speech, node.getName()));
        }
    }

    private void showLocationError(String message) {
        currentLocation = null;
        clearRoute();
        locationText.setText(message);
        speak(message);
    }

    private void createRoute() {
        clearRoute();
        if (resourcePackage == null || currentLocation == null) {
            routeText.setText(R.string.navigation_need_location);
            speak(getString(R.string.navigation_need_location));
            return;
        }
        MapNode destination = (MapNode) destinationSpinner.getSelectedItem();
        if (destination == null) {
            routeText.setText(R.string.path_result_empty);
            return;
        }
        Route route = pathFinder.findRoute(resourcePackage.getMapData(),
                currentLocation.getNode().getId(), destination.getId());
        if (route.isEmpty()) {
            routeText.setText(R.string.path_not_found);
            speak(getString(R.string.path_not_found));
            return;
        }
        instructions = navigationEngine.createInstructions(route);
        if (instructions.isEmpty()) {
            routeText.setText(R.string.navigation_invalid_route);
            speak(getString(R.string.navigation_invalid_route));
            return;
        }
        StringBuilder result = new StringBuilder();
        result.append("Destination: ").append(destination.getId()).append(" / ")
                .append(destination.getName()).append("\nRoute: ");
        for (MapNode node : route.getNodes()) {
            if (result.charAt(result.length() - 1) != ' ') {
                result.append(" → ");
            }
            result.append(node.getId());
        }
        result.append(String.format(Locale.TAIWAN, "\nDistance: %.1f m\n\n路線指令預覽：\n",
                route.getTotalDistance()));
        for (NavigationInstruction instruction : instructions) {
            result.append(instruction.getMessage()).append('\n');
        }
        routeText.setText(result.toString().trim());
        speakButton.setEnabled(true);
    }

    private void speakRoutePreview() {
        StringBuilder preview = new StringBuilder();
        for (NavigationInstruction instruction : instructions) {
            preview.append(instruction.getMessage()).append(' ');
        }
        if (preview.length() > 0) {
            speak(preview.toString());
        }
    }

    private void speak(String message) {
        if (!ttsReady || ttsManager.speak(message, TextToSpeech.QUEUE_FLUSH, "general_navigation_v1")
                != TextToSpeech.SUCCESS) {
            Toast.makeText(this, R.string.navigation_tts_unavailable, Toast.LENGTH_LONG).show();
        }
    }

    private void clearRoute() {
        instructions = Collections.emptyList();
        speakButton.setEnabled(false);
        routeText.setText(currentLocation == null ? R.string.navigation_need_location : R.string.path_result_empty);
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        if (currentLocation != null) {
            outState.putString(SAVED_QR, currentLocation.getQrId());
        }
    }

    @Override
    protected void onDestroy() {
        ttsManager.release(this);
        super.onDestroy();
    }
}
