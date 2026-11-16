package com.example.indoorassist.activity;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.os.SystemClock;
import android.util.Log;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.example.indoorassist.R;
import com.example.indoorassist.navigation.nbb2.NbB2Destination;
import com.example.indoorassist.navigation.nbb2.NbB2DestinationData;
import com.example.indoorassist.navigation.nbb2.NbB2DestinationRepository;
import com.example.indoorassist.navigation.nbb2.NbB2DestinationResolver;
import com.example.indoorassist.navigation.nbb2.NbB2GridAStar;
import com.example.indoorassist.navigation.nbb2.NbB2GridMap;
import com.example.indoorassist.navigation.nbb2.NbB2GridMapLoader;
import com.example.indoorassist.navigation.nbb2.NbB2NavigationProgress;
import com.example.indoorassist.navigation.nbb2.NbB2Route;
import com.example.indoorassist.navigation.nbb2.NbB2RoutePlanner;
import com.example.indoorassist.navigation.nbb2.NbB2LandmarkGuidance;
import com.example.indoorassist.navigation.nbb2.NbB2VisualLandmarkIndex;
import com.example.indoorassist.navigation.nbb2.NbB2VisualLandmarkIndexRepository;
import com.example.indoorassist.navigation.nbb2.NbB2VisualLandmarkStartProvider;
import com.example.indoorassist.speech.TtsManager;
import com.example.indoorassist.vision.VisualLandmarkMatcher;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Manual-start NB B2 navigation demonstration. This screen has no live location or heading
 * provider: it explicitly asks the tester to select a known map point and align manually.
 */
public class VoiceNavigationDemoActivity extends AppCompatActivity {
    private static final String TAG = "IA-VoiceNav";
    public static final String EXTRA_VISUAL_LANDMARK_ID = "visual_landmark_id";
    public static final String EXTRA_VISUAL_LANDMARK_YAW_DEG = "visual_landmark_yaw_deg";
    private static final int REQUEST_RECORD_AUDIO = 501;
    private static final int MODE_DESTINATION = 1;
    private static final int MODE_CONFIRMATION = 2;
    private static final int MODE_START_METHOD = 3;
    private static final int REQUEST_SCAN_SURROUNDINGS = 902;
    private static final String UTTERANCE_PROMPT = "voice_demo_prompt";

    private final TtsManager ttsManager = TtsManager.getInstance();
    private final ExecutorService loadingExecutor = Executors.newSingleThreadExecutor();
    private final Handler progressHandler = new Handler(Looper.getMainLooper());
    private final NbB2DestinationResolver destinationResolver = new NbB2DestinationResolver();
    private TextView statusView, routeSummaryView, directionView, instructionView;
    private View routeCard, replayButton, nextButton;
    private LinearLayout controlsLayout;
    private SpeechRecognizer speechRecognizer;
    private boolean ttsReady, mapReady, destinationFlowStarted, listenWhenPromptEnds, listening, destroyed;
    private int listeningMode = MODE_DESTINATION, instructionIndex;
    private NbB2DestinationData destinationData;
    private NbB2RoutePlanner routePlanner;
    private NbB2DestinationResolver.Resolution requestedDestination;
    private NbB2Destination selectedStart;
    private NbB2Route currentRoute;
    private NbB2VisualLandmarkStartProvider.Start visualStart;
    private NbB2VisualLandmarkStartProvider landmarkStartProvider;
    private List<String> currentInstructions;
    private boolean announceVisualStart;
    private long routePlanningStartedAtMs;
    private NbB2NavigationProgress navigationProgress;
    private List<NbB2GridMap.Point> debugPositions = java.util.Collections.emptyList();
    private int debugPositionIndex;
    private final Runnable debugPositionTick = this::emitNextDebugPosition;
    private final Runnable progressFreshnessTick = this::checkProgressFreshness;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_voice_navigation_demo);
        statusView = findViewById(R.id.text_voice_demo_status);
        routeCard = findViewById(R.id.card_voice_demo_route);
        routeSummaryView = findViewById(R.id.text_voice_demo_route_summary);
        directionView = findViewById(R.id.text_voice_demo_direction);
        instructionView = findViewById(R.id.text_voice_demo_instruction);
        controlsLayout = findViewById(R.id.layout_voice_demo_controls);
        replayButton = findViewById(R.id.button_voice_demo_replay);
        nextButton = findViewById(R.id.button_voice_demo_next);
        findViewById(R.id.button_voice_demo_back).setOnClickListener(view -> finish());
        replayButton.setOnClickListener(view -> replayCurrentInstruction());
        nextButton.setOnClickListener(view -> nextInstruction());
        findViewById(R.id.button_voice_demo_end).setOnClickListener(view -> endNavigation());
        findViewById(R.id.button_voice_demo_rescan).setOnClickListener(view -> rescanStart());
        findViewById(R.id.button_voice_demo_debug_simulate).setOnClickListener(view -> startDebugPositionSimulation());
        findViewById(R.id.button_voice_demo_debug_stop).setOnClickListener(view -> stopDebugPositionSimulation());
        configureSpeechRecognizer();
        loadNbB2Navigation();
        ttsManager.acquire(this, status -> {
            ttsReady = status == TextToSpeech.SUCCESS;
            if (ttsReady) configureTtsListener();
            beginDestinationFlowWhenReady();
        });
    }

    private void loadNbB2Navigation() {
        statusView.setText(R.string.voice_demo_loading_map);
        loadingExecutor.execute(() -> {
            try {
                NbB2DestinationData loadedDestinations = new NbB2DestinationRepository().load(this);
                NbB2GridMap grid = new NbB2GridMapLoader(this).loadGrid();
                NbB2VisualLandmarkIndex landmarkIndex = new NbB2VisualLandmarkIndexRepository().load(this);
                NbB2RoutePlanner loadedPlanner = new NbB2RoutePlanner(new NbB2GridAStar(grid, loadedDestinations));
                runOnUiThread(() -> {
                    if (destroyed) { loadedPlanner.close(); return; }
                    destinationData = loadedDestinations;
                    routePlanner = loadedPlanner;
                    String landmarkId = getIntent().getStringExtra(EXTRA_VISUAL_LANDMARK_ID);
                    landmarkStartProvider = new NbB2VisualLandmarkStartProvider(landmarkIndex);
                    if (landmarkId != null) {
                        double yaw = getIntent().hasExtra(EXTRA_VISUAL_LANDMARK_YAW_DEG)
                                ? getIntent().getDoubleExtra(EXTRA_VISUAL_LANDMARK_YAW_DEG, Double.NaN) : Double.NaN;
                        visualStart = landmarkStartProvider.resolve(landmarkId, yaw);
                        if (!visualStart.available) visualStart = null;
                    }
                    mapReady = true;
                    beginDestinationFlowWhenReady();
                });
                Log.i(TAG, "visual_reference_prewarm_queued");
                VisualLandmarkMatcher.prewarm(getApplicationContext());
            } catch (Exception error) {
                runOnUiThread(() -> statusView.setText(getString(R.string.voice_demo_map_load_failed,
                        readableError(error))));
            }
        });
    }

    private void beginDestinationFlowWhenReady() {
        if (!mapReady || destroyed || destinationFlowStarted) return;
        if (speechRecognizer == null) { statusView.setText(R.string.voice_demo_recognizer_unavailable); return; }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            statusView.setText(R.string.voice_demo_permission_denied);
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.RECORD_AUDIO}, REQUEST_RECORD_AUDIO);
            return;
        }
        destinationFlowStarted = true;
        promptAndListen(getString(R.string.voice_demo_prompt_destination), MODE_DESTINATION);
    }

    private void configureSpeechRecognizer() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) return;
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this);
        speechRecognizer.setRecognitionListener(new RecognitionListener() {
            @Override public void onReadyForSpeech(Bundle params) {
                listening = true;
                statusView.setText(listeningMode == MODE_DESTINATION
                        ? R.string.voice_demo_status_listening_destination : R.string.voice_demo_status_listening_confirmation);
            }
            @Override public void onBeginningOfSpeech() { }
            @Override public void onRmsChanged(float rmsdB) { }
            @Override public void onBufferReceived(byte[] buffer) { }
            @Override public void onEndOfSpeech() { listening = false; }
            @Override public void onError(int error) { listening = false; retryCurrentStep(); }
            @Override public void onResults(Bundle results) {
                listening = false;
                ArrayList<String> matches = results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                if (matches == null || matches.isEmpty()) retryCurrentStep(); else handleSpeech(matches.get(0));
            }
            @Override public void onPartialResults(Bundle partialResults) { }
            @Override public void onEvent(int eventType, Bundle params) { }
        });
    }

    private void handleSpeech(String spokenText) {
        if (listeningMode == MODE_DESTINATION) {
            requestedDestination = destinationResolver.resolve(destinationData, spokenText);
            if (requestedDestination == null) {
                promptAndListen(getString(R.string.voice_demo_unknown_destination), MODE_DESTINATION);
                return;
            }
            promptAndListen(getString(R.string.voice_demo_prompt_confirmation, requestedDestination.requestedName), MODE_CONFIRMATION);
        } else if (spokenText.contains("開始")) {
            stopSpeechAndTts();
            if (visualStart != null) {
                selectedStart = new NbB2Destination(visualStart.landmarkId, "視覺地標 " + visualStart.landmarkId,
                        "視覺地標", "", visualStart.x, visualStart.y, false);
                planRouteFromManualStart();
            } else {
                showStartChoice();
            }
        } else if (listeningMode == MODE_START_METHOD && spokenText.contains("掃描")) {
            openSurroundingsScanner();
        } else if (listeningMode == MODE_START_METHOD && spokenText.contains("手動")) {
            stopSpeechAndTts();
            showManualStartPicker();
        } else {
            promptAndListen(getString(R.string.voice_demo_try_again), MODE_CONFIRMATION);
        }
    }

    private void showStartChoice() {
        if (requestedDestination == null) { statusView.setText(R.string.voice_demo_route_failed); return; }
        promptAndListen(getString(R.string.voice_demo_prompt_start_method), MODE_START_METHOD);
        new AlertDialog.Builder(this)
                .setTitle(R.string.voice_demo_start_method_title)
                .setItems(new String[]{getString(R.string.voice_demo_scan_surroundings),
                        getString(R.string.voice_demo_manual_start)}, (dialog, which) -> {
                    stopSpeechAndTts();
                    if (which == 0) openSurroundingsScanner(); else showManualStartPicker();
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private void openSurroundingsScanner() {
        stopSpeechAndTts();
        long requestedAt = SystemClock.elapsedRealtime();
        Log.i(TAG, "scan_surroundings_requested");
        startActivityForResult(new Intent(this, VisualLandmarkScanActivity.class)
                .putExtra(VisualLandmarkScanActivity.EXTRA_SCAN_REQUESTED_AT_MS, requestedAt), REQUEST_SCAN_SURROUNDINGS);
    }

    private void showManualStartPicker() {
        if (destinationData == null || requestedDestination == null) { statusView.setText(R.string.voice_demo_route_failed); return; }
        List<String> labels = new ArrayList<>();
        for (NbB2Destination destination : destinationData.destinations) {
            labels.add(getString(R.string.voice_demo_start_item, destination.name, destination.id));
        }
        new AlertDialog.Builder(this)
                .setTitle(R.string.voice_demo_start_title)
                .setItems(labels.toArray(new String[0]), (dialog, which) -> {
                    selectedStart = destinationData.destinations.get(which);
                    planRouteFromManualStart();
                })
                .setNegativeButton(android.R.string.cancel, (dialog, which) -> {
                    requestedDestination = null;
                    promptAndListen(getString(R.string.voice_demo_prompt_destination), MODE_DESTINATION);
                })
                .show();
    }

    private void planRouteFromManualStart() {
        if (routePlanner == null || selectedStart == null || requestedDestination == null) {
            statusView.setText(R.string.voice_demo_route_failed); return;
        }
        cancelListening();
        ttsManager.stop();
        currentRoute = null;
        currentInstructions = null;
        navigationProgress = null;
        stopDebugPositionSimulation();
        routeCard.setVisibility(View.GONE);
        controlsLayout.setVisibility(View.GONE);
        statusView.setText(R.string.voice_demo_planning);
        routePlanningStartedAtMs = SystemClock.elapsedRealtime();
        switch (requestedDestination.type) {
            case DIRECT:
                routePlanner.route(requestedDestination.destination.id, selectedStart.x, selectedStart.y)
                        .thenAccept(this::showPlannedRoute).exceptionally(error -> { showPlanningError(); return null; });
                break;
            case GROUP:
                routePlanner.nearestInGroup(requestedDestination.group, selectedStart.x, selectedStart.y)
                        .thenAccept(this::showPlannedRoute).exceptionally(error -> { showPlanningError(); return null; });
                break;
            case EXTERNAL:
                // External places have a confirmed transfer destination; do not re-parse free speech here.
                routePlanner.route(requestedDestination.external.via, selectedStart.x, selectedStart.y)
                        .thenAccept(this::showPlannedRoute).exceptionally(error -> { showPlanningError(); return null; });
                break;
        }
    }

    private void showPlannedRoute(NbB2Route route) {
        runOnUiThread(() -> {
            if (destroyed) return;
            if (route == null) { showPlanningError(); return; }
            currentRoute = route;
            Log.i(TAG, "astar_planned start=" + selectedStart.id + " destination=" + route.destination.id
                    + " distance_m=" + route.lengthM + " planning_ms=" + (SystemClock.elapsedRealtime() - routePlanningStartedAtMs));
            instructionIndex = 0;
            currentInstructions = NbB2LandmarkGuidance.withInitialHeading(route,
                    visualStart != null ? visualStart.yawDeg : Double.NaN);
            stopDebugPositionSimulation();
            navigationProgress = new NbB2NavigationProgress(route, currentInstructions);
            routeSummaryView.setText(getString(R.string.voice_demo_route_summary, selectedStart.name, selectedStart.id,
                    route.destination.name, route.destination.id, route.lengthM));
            String direction = initialDirection(route);
            directionView.setText(getString(R.string.voice_demo_direction, direction));
            updateInstructionDisplay();
            routeCard.setVisibility(View.VISIBLE);
            controlsLayout.setVisibility(View.VISIBLE);
            statusView.setText(R.string.voice_demo_navigation_started);
            new AlertDialog.Builder(this)
                    .setTitle(R.string.voice_demo_align_title)
                    .setMessage(getString(R.string.voice_demo_align_message, direction))
                    .setNegativeButton(android.R.string.cancel, null)
                    .setPositiveButton(R.string.voice_demo_align_confirm, (dialog, which) -> replayCurrentInstruction())
                    .show();
            String alignment = getString(R.string.voice_demo_alignment_prompt, direction);
            if (announceVisualStart && visualStart != null) {
                speak(getString(R.string.voice_demo_visual_start_set, visualStart.landmarkId, visualStart.x, visualStart.y) + "。" + alignment);
                announceVisualStart = false;
            } else {
                speak(alignment);
            }
        });
    }

    private void showPlanningError() {
        runOnUiThread(() -> {
            if (destroyed) return;
            currentRoute = null;
            statusView.setText(R.string.voice_demo_route_failed);
            speak(getString(R.string.voice_demo_route_failed));
        });
    }

    private void updateInstructionDisplay() {
        if (currentRoute == null || currentInstructions == null || currentInstructions.isEmpty()) return;
        instructionIndex = Math.max(0, Math.min(instructionIndex, currentInstructions.size() - 1));
        instructionView.setText(getString(R.string.voice_demo_step, instructionIndex + 1,
                currentInstructions.size(), currentInstructions.get(instructionIndex)));
        nextButton.setEnabled(instructionIndex < currentInstructions.size() - 1);
    }

    private void replayCurrentInstruction() {
        if (currentRoute == null || currentInstructions == null || currentInstructions.isEmpty()) return;
        updateInstructionDisplay();
        speak(currentInstructions.get(instructionIndex));
    }

    private void nextInstruction() {
        if (currentRoute == null) return;
        if (currentInstructions == null || instructionIndex >= currentInstructions.size() - 1) {
            statusView.setText(R.string.voice_demo_completed);
            speak(getString(R.string.voice_demo_completed));
            return;
        }
        instructionIndex++;
        replayCurrentInstruction();
    }

    private void endNavigation() {
        stopSpeechAndTts();
        currentRoute = null;
        currentInstructions = null;
        navigationProgress = null;
        stopDebugPositionSimulation();
        requestedDestination = null;
        selectedStart = null;
        routeCard.setVisibility(View.GONE);
        controlsLayout.setVisibility(View.GONE);
        statusView.setText(R.string.voice_demo_ended);
        speak(getString(R.string.voice_demo_ended));
    }

    private void rescanStart() {
        if (requestedDestination == null) return;
        stopSpeechAndTts();
        currentRoute = null;
        currentInstructions = null;
        navigationProgress = null;
        stopDebugPositionSimulation();
        visualStart = null;
        selectedStart = null;
        routeCard.setVisibility(View.GONE);
        controlsLayout.setVisibility(View.GONE);
        openSurroundingsScanner();
    }

    /** Accepts future LocalizationProvider data as well as the on-screen debug simulator. */
    public void updateNavigationPosition(double x, double y, long timestampMs,
                                         NbB2NavigationProgress.PositionStatus status, double headingDeg) {
        if (navigationProgress == null || currentRoute == null) return;
        handleProgressEvents(navigationProgress.update(new NbB2NavigationProgress.MapPosition(x, y, timestampMs, status, headingDeg)));
        scheduleProgressFreshnessCheck();
    }

    private void handleProgressEvents(List<NbB2NavigationProgress.Event> events) {
        for (NbB2NavigationProgress.Event event : events) {
            if (event.type == NbB2NavigationProgress.EventType.PAUSED) {
                statusView.setText(getString(R.string.voice_demo_progress_paused, event.text));
                continue; // Do not issue movement speech with invalid/stale position data.
            }
            if (event.type == NbB2NavigationProgress.EventType.RESUMED) {
                statusView.setText(R.string.voice_demo_progress_resumed);
                continue;
            }
            statusView.setText(event.text);
            if (event.type == NbB2NavigationProgress.EventType.STARTED) instructionIndex = 0;
            speak(event.text);
        }
    }

    private void startDebugPositionSimulation() {
        if (currentRoute == null || navigationProgress == null) return;
        stopDebugPositionSimulation();
        debugPositions = sampledRoutePoints(currentRoute.points);
        debugPositionIndex = 0;
        statusView.setText(R.string.voice_demo_debug_running);
        progressHandler.post(debugPositionTick);
    }

    private void emitNextDebugPosition() {
        if (debugPositionIndex >= debugPositions.size() || navigationProgress == null) return;
        NbB2GridMap.Point point = debugPositions.get(debugPositionIndex++);
        updateNavigationPosition(point.x, point.y, SystemClock.elapsedRealtime(),
                NbB2NavigationProgress.PositionStatus.AVAILABLE, Double.NaN);
        if (debugPositionIndex < debugPositions.size()) progressHandler.postDelayed(debugPositionTick, 900L);
    }

    private static List<NbB2GridMap.Point> sampledRoutePoints(List<NbB2GridMap.Point> routePoints) {
        List<NbB2GridMap.Point> sampled = new ArrayList<>();
        if (routePoints.isEmpty()) return sampled;
        sampled.add(routePoints.get(0));
        for (int i = 1; i < routePoints.size(); i++) {
            NbB2GridMap.Point a = routePoints.get(i - 1), b = routePoints.get(i);
            int steps = Math.max(1, (int) Math.ceil(Math.hypot(b.x - a.x, b.y - a.y)));
            for (int step = 1; step <= steps; step++) sampled.add(new NbB2GridMap.Point(
                    a.x + (b.x - a.x) * step / steps, a.y + (b.y - a.y) * step / steps));
        }
        return sampled;
    }

    private void stopDebugPositionSimulation() {
        progressHandler.removeCallbacks(debugPositionTick);
        progressHandler.removeCallbacks(progressFreshnessTick);
        debugPositions = java.util.Collections.emptyList();
        debugPositionIndex = 0;
    }

    private void scheduleProgressFreshnessCheck() {
        progressHandler.removeCallbacks(progressFreshnessTick);
        progressHandler.postDelayed(progressFreshnessTick, NbB2NavigationProgress.STALE_AFTER_MS + 100L);
    }

    private void checkProgressFreshness() {
        if (navigationProgress != null) handleProgressEvents(navigationProgress.checkFreshness(SystemClock.elapsedRealtime()));
    }

    private String initialDirection(NbB2Route route) {
        if (route.points.size() < 2) return getString(R.string.voice_demo_direction_unknown);
        NbB2GridMap.Point first = route.points.get(0), second = route.points.get(1);
        double degrees = (Math.toDegrees(Math.atan2(second.y - first.y, second.x - first.x)) + 360d) % 360d;
        String[] labels = {"東方", "東南方", "南方", "西南方", "西方", "西北方", "北方", "東北方"};
        return labels[(int) Math.round(degrees / 45d) % labels.length];
    }

    private void retryCurrentStep() {
        if (!mapReady || currentRoute != null) return;
        if (listeningMode == MODE_CONFIRMATION && requestedDestination != null) {
            promptAndListen(getString(R.string.voice_demo_try_again), MODE_CONFIRMATION);
        } else if (listeningMode == MODE_START_METHOD && requestedDestination != null) {
            promptAndListen(getString(R.string.voice_demo_prompt_start_method), MODE_START_METHOD);
        } else {
            promptAndListen(getString(R.string.voice_demo_try_again), MODE_DESTINATION);
        }
    }

    private void promptAndListen(String prompt, int mode) {
        listeningMode = mode;
        listenWhenPromptEnds = true;
        statusView.setText(prompt);
        if (!speak(prompt)) startListening();
    }

    private boolean speak(String message) {
        return ttsReady && ttsManager.speak(message, TextToSpeech.QUEUE_FLUSH, UTTERANCE_PROMPT) == TextToSpeech.SUCCESS;
    }

    private void startListening() {
        if (speechRecognizer == null || listening || isFinishing() || destroyed) return;
        Intent recognizerIntent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        recognizerIntent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        recognizerIntent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.TAIWAN.toLanguageTag());
        recognizerIntent.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false);
        speechRecognizer.startListening(recognizerIntent);
    }

    private void cancelListening() {
        listenWhenPromptEnds = false;
        listening = false;
        if (speechRecognizer != null) speechRecognizer.cancel();
    }

    private void stopSpeechAndTts() {
        cancelListening();
        ttsManager.stop();
    }

    @Override public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions,
                                                       @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_RECORD_AUDIO) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) beginDestinationFlowWhenReady();
            else { statusView.setText(R.string.voice_demo_permission_denied); speak(getString(R.string.voice_demo_permission_denied)); }
        }
    }

    @Override @SuppressWarnings("deprecation")
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQUEST_SCAN_SURROUNDINGS) return;
        // The scan screen temporarily owns the shared TTS listener; restore ours before any prompt.
        if (ttsReady) configureTtsListener();
        if (resultCode != RESULT_OK || data == null || landmarkStartProvider == null) {
            Log.i(TAG, "scan_result_not_available result_code=" + resultCode + "; returning_to_start_choice");
            showStartChoice();
            return;
        }
        String landmarkId = data.getStringExtra(EXTRA_VISUAL_LANDMARK_ID);
        double yaw = data.hasExtra(EXTRA_VISUAL_LANDMARK_YAW_DEG)
                ? data.getDoubleExtra(EXTRA_VISUAL_LANDMARK_YAW_DEG, Double.NaN) : Double.NaN;
        visualStart = landmarkStartProvider.resolve(landmarkId, yaw);
        if (!visualStart.available) {
            visualStart = null;
            showStartChoice();
            return;
        }
        announceVisualStart = true;
        Log.i(TAG, "scan_result_received landmark=" + visualStart.landmarkId + " x=" + visualStart.x + " y=" + visualStart.y);
        selectedStart = new NbB2Destination(visualStart.landmarkId, "視覺地標 " + visualStart.landmarkId,
                "視覺地標", "", visualStart.x, visualStart.y, false);
        planRouteFromManualStart();
    }

    @Override protected void onResume() {
        super.onResume();
        if (ttsReady) configureTtsListener();
    }

    @Override protected void onDestroy() {
        destroyed = true;
        stopSpeechAndTts();
        progressHandler.removeCallbacksAndMessages(null);
        if (speechRecognizer != null) speechRecognizer.destroy();
        if (routePlanner != null) routePlanner.close();
        loadingExecutor.shutdownNow();
        ttsManager.release(this);
        super.onDestroy();
    }

    private void configureTtsListener() {
        ttsManager.setProgressListener(this, new UtteranceProgressListener() {
            @Override public void onStart(String utteranceId) { }
            @Override public void onDone(String utteranceId) {
                if (UTTERANCE_PROMPT.equals(utteranceId) && listenWhenPromptEnds) {
                    listenWhenPromptEnds = false;
                    runOnUiThread(VoiceNavigationDemoActivity.this::startListening);
                }
            }
            @Override public void onError(String utteranceId) {
                if (UTTERANCE_PROMPT.equals(utteranceId) && listenWhenPromptEnds) {
                    listenWhenPromptEnds = false;
                    runOnUiThread(VoiceNavigationDemoActivity.this::startListening);
                }
            }
        });
    }

    private static String readableError(Exception error) {
        return error.getMessage() == null ? error.getClass().getSimpleName() : error.getMessage();
    }
}
