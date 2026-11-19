package com.example.indoorassist.activity;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Build;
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
import android.view.KeyEvent;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.camera.view.PreviewView;

import com.example.indoorassist.R;
import com.example.indoorassist.BuildConfig;
import com.example.indoorassist.navigation.nbb2.NbB2Destination;
import com.example.indoorassist.navigation.nbb2.NbB2DestinationData;
import com.example.indoorassist.navigation.nbb2.NbB2DestinationMenu;
import com.example.indoorassist.navigation.nbb2.NbB2DestinationRepository;
import com.example.indoorassist.navigation.nbb2.NbB2DestinationResolver;
import com.example.indoorassist.navigation.nbb2.NbB2GridAStar;
import com.example.indoorassist.navigation.nbb2.NbB2GridMap;
import com.example.indoorassist.navigation.nbb2.NbB2GridMapLoader;
import com.example.indoorassist.navigation.nbb2.NbB2NavigationProgress;
import com.example.indoorassist.navigation.NavigationNextAction;
import com.example.indoorassist.navigation.nbb2.NbB2Route;
import com.example.indoorassist.navigation.nbb2.NbB2RoutePlanner;
import com.example.indoorassist.navigation.nbb2.NbB2LandmarkGuidance;
import com.example.indoorassist.navigation.nbb2.NbB2RouteGuidance;
import com.example.indoorassist.navigation.StepDistanceEstimator;
import com.example.indoorassist.navigation.nbb2.NbB2QrCode;
import com.example.indoorassist.navigation.nbb2.NbB2QrCodeData;
import com.example.indoorassist.navigation.nbb2.NbB2QrCodeRepository;
import com.example.indoorassist.navigation.nbb2.NbB2VisualLandmarkIndex;
import com.example.indoorassist.navigation.nbb2.NbB2VisualLandmarkIndexRepository;
import com.example.indoorassist.navigation.nbb2.NbB2VisualLandmarkStartProvider;
import com.example.indoorassist.navigation.ui.NavHaptics;
import com.example.indoorassist.navigation.ui.NavScreenModel;
import com.example.indoorassist.navigation.ui.NavScreenRenderer;
import com.example.indoorassist.navigation.ui.NavUiState;
import com.example.indoorassist.navigation.ui.NavigationCameraPreviewController;
import com.example.indoorassist.speech.TtsManager;
import com.example.indoorassist.speech.VoiceRecognitionGate;
import com.example.indoorassist.vision.VisualLocationAvailability;
import com.google.android.material.button.MaterialButton;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Manual-start NB B2 navigation demonstration. This screen has no live location or heading
 * provider: it explicitly asks the tester to select a known map point and align manually.
 */
public class VoiceNavigationDemoActivity extends AppCompatActivity implements SensorEventListener {
    private static final String TAG = "IA-VoiceNav";
    public static final String EXTRA_VISUAL_LANDMARK_ID = "visual_landmark_id";
    public static final String EXTRA_VISUAL_LANDMARK_YAW_DEG = "visual_landmark_yaw_deg";
    private static final int REQUEST_RECORD_AUDIO = 501;
    private static final int REQUEST_NAVIGATION_CAMERA = 502;
    private static final int REQUEST_ACTIVITY_RECOGNITION = 503;
    private static final int MODE_DESTINATION = 1;
    private static final int MODE_CONFIRMATION = 2;
    private static final int MODE_START_METHOD = 3;
    private static final int MODE_NAVIGATION = 4;
    private static final int REQUEST_SCAN_SURROUNDINGS = 902;
    private static final int REQUEST_SCAN_QR_START = 903;
    private static final int REQUEST_LOCATION_METHOD = 904;
    private static final long STOP_CONFIRM_TIMEOUT_MS = 5_000L;
    private static final String UTTERANCE_PROMPT_PREFIX = "voice_demo_prompt_";
    private static final String UTTERANCE_MESSAGE_PREFIX = "voice_demo_message_";

    private final TtsManager ttsManager = TtsManager.getInstance();
    private final ExecutorService loadingExecutor = Executors.newSingleThreadExecutor();
    private final Handler progressHandler = new Handler(Looper.getMainLooper());
    private final NbB2DestinationResolver destinationResolver = new NbB2DestinationResolver();
    private final VoiceRecognitionGate voiceRecognitionGate = new VoiceRecognitionGate();
    private TextView statusView, routeSummaryView, directionView, instructionView;
    private View routeCard, replayButton, nextButton, repeatPromptButton, inputContent, navigationTemplate;
    private View navigationCameraOverlay;
    private LinearLayout controlsLayout, destinationMenuLayout, destinationSections;
    private SpeechRecognizer speechRecognizer;
    private boolean ttsReady, mapReady, destinationFlowStarted, listening, destroyed, activityVisible;
    private boolean promptAwaitingCompletion;
    private int listeningMode = MODE_DESTINATION, instructionIndex;
    private long utteranceSequence;
    private String activePromptUtteranceId;
    private String pendingQrRescanUtteranceId;
    private String pendingDestinationPlanUtteranceId;
    private String pendingRouteSummaryUtteranceId;
    private String pendingNavigationMessageUtteranceId;
    private String lastListeningPrompt;
    private NbB2DestinationData destinationData;
    private NbB2RoutePlanner routePlanner;
    private NbB2DestinationResolver.Resolution requestedDestination;
    private NbB2Destination selectedStart;
    private NbB2Route currentRoute;
    private NbB2VisualLandmarkStartProvider.Start visualStart;
    private NbB2VisualLandmarkStartProvider landmarkStartProvider;
    private NbB2QrCodeData qrCodeData;
    private NbB2QrCode scannedQrStart;
    private List<String> currentInstructions;
    private NbB2RouteGuidance.Plan routeGuidance;
    private StepDistanceEstimator stepDistanceEstimator;
    private SensorManager sensorManager;
    private Sensor stepDetector;
    private boolean stepSensorRegistered;
    private NavHaptics navHaptics;
    private boolean announceVisualStart;
    private long routePlanningStartedAtMs;
    private NbB2NavigationProgress navigationProgress;
    private List<NbB2GridMap.Point> debugPositions = java.util.Collections.emptyList();
    private int debugPositionIndex;
    private final Runnable debugPositionTick = this::emitNextDebugPosition;
    private final Runnable progressFreshnessTick = this::checkProgressFreshness;
    private final Runnable navigationListenTick = this::startNavigationCommandListening;
    private final Runnable zeroDistanceReminderTick = this::deliverZeroDistanceReminder;
    private NavScreenRenderer navRenderer;
    private NavigationCameraPreviewController navigationCameraController;
    private boolean navigationTemplateVisible;
    private boolean qrScanStartedFromDirectButton;
    private boolean startNavigationImmediatelyAfterPlanning;
    private boolean destinationSelectionInProgress;
    private boolean locationMethodSelectionActive;
    private boolean navigationCommandMode;
    private boolean navigationArrived;
    private boolean awaitingStopConfirmation;
    private final Runnable stopConfirmTimeout = () -> awaitingStopConfirmation = false;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_voice_navigation_demo);
        statusView = findViewById(R.id.text_voice_demo_status);
        routeCard = findViewById(R.id.card_voice_demo_route);
        routeSummaryView = findViewById(R.id.text_voice_demo_route_summary);
        directionView = findViewById(R.id.text_voice_demo_direction);
        instructionView = findViewById(R.id.text_voice_demo_instruction);
        controlsLayout = findViewById(R.id.layout_voice_demo_controls);
        inputContent = findViewById(R.id.voice_demo_input_content);
        navigationTemplate = findViewById(R.id.navTemplate);
        navigationCameraOverlay = findViewById(R.id.navigation_camera_overlay);
        navigationCameraController = new NavigationCameraPreviewController(this,
                (PreviewView) findViewById(R.id.navigation_camera_preview));
        sensorManager = (SensorManager) getSystemService(SENSOR_SERVICE);
        stepDetector = sensorManager == null ? null : sensorManager.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR);
        replayButton = findViewById(R.id.button_voice_demo_replay);
        nextButton = findViewById(R.id.button_voice_demo_next);
        repeatPromptButton = findViewById(R.id.button_voice_demo_repeat_prompt);
        destinationMenuLayout = findViewById(R.id.layout_voice_demo_destination_menu);
        destinationSections = findViewById(R.id.layout_voice_demo_destination_sections);
        findViewById(R.id.button_voice_demo_back).setOnClickListener(view -> finish());
        replayButton.setOnClickListener(view -> replayCurrentInstruction());
        nextButton.setOnClickListener(view -> nextInstruction());
        repeatPromptButton.setOnClickListener(view -> replayCurrentPrompt());
        findViewById(R.id.button_voice_demo_speak_destination).setOnClickListener(view -> replayCurrentPrompt());
        findViewById(R.id.button_voice_demo_confirm_start).setOnClickListener(view -> {
            if (requestedDestination != null) openSurroundingsScanner();
        });
        findViewById(R.id.button_voice_demo_menu_relocate).setOnClickListener(view -> rescanStart());
        findViewById(R.id.button_voice_demo_end).setOnClickListener(view -> endNavigation());
        findViewById(R.id.button_voice_demo_rescan).setOnClickListener(view -> rescanStart());
        findViewById(R.id.button_voice_demo_debug_simulate).setOnClickListener(view -> startDebugPositionSimulation());
        findViewById(R.id.button_voice_demo_debug_stop).setOnClickListener(view -> stopDebugPositionSimulation());
        boolean showDebug = BuildConfig.DEBUG && getIntent().getBooleanExtra("enable_navigation_debug", false);
        findViewById(R.id.button_voice_demo_debug_simulate).setVisibility(showDebug ? View.VISIBLE : View.GONE);
        findViewById(R.id.button_voice_demo_debug_stop).setVisibility(showDebug ? View.VISIBLE : View.GONE);
        findViewById(R.id.btnNavDemoAdvance).setOnClickListener(view -> nextInstruction());
        navHaptics = new NavHaptics(this);
        navRenderer = new NavScreenRenderer(navigationTemplate, ttsManager, navHaptics);
        navRenderer.setActionListener(new NavScreenRenderer.ActionListener() {
            @Override public void onPrimary(NavScreenModel model) { onNavigationTemplatePrimary(model); }
            @Override public void onSecondary(NavScreenModel model) { onNavigationTemplateSecondary(model); }
        });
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
                NbB2QrCodeData loadedQrCodes = new NbB2QrCodeRepository().load(this);
                NbB2RoutePlanner loadedPlanner = new NbB2RoutePlanner(new NbB2GridAStar(grid, loadedDestinations));
                runOnUiThread(() -> {
                    if (destroyed) { loadedPlanner.close(); return; }
                    destinationData = loadedDestinations;
                    routePlanner = loadedPlanner;
                    qrCodeData = loadedQrCodes;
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
            } catch (Exception error) {
                runOnUiThread(() -> statusView.setText(getString(R.string.voice_demo_map_load_failed,
                        readableError(error))));
            }
        });
    }

    private void beginDestinationFlowWhenReady() {
        if (!mapReady || destroyed || destinationFlowStarted) return;
        if (!ttsReady) {
            statusView.setText(R.string.voice_demo_status_ready);
            return;
        }
        if (speechRecognizer == null) { statusView.setText(R.string.voice_demo_recognizer_unavailable); return; }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            statusView.setText(R.string.voice_demo_permission_denied);
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.RECORD_AUDIO}, REQUEST_RECORD_AUDIO);
            return;
        }
        destinationFlowStarted = true;
        showDestinationMenuBeforeLocation();
        promptAndListen(getString(R.string.voice_demo_prompt_destination), MODE_DESTINATION);
    }

    private void showDestinationMenuBeforeLocation() {
        if (destinationData == null) return;
        destinationSelectionInProgress = false;
        destinationSections.removeAllViews();
        for (NbB2DestinationMenu.Section section : new NbB2DestinationMenu().create(destinationData, null)) {
            TextView header = new TextView(this);
            header.setText(destinationSectionTitle(section.type));
            header.setTextColor(ContextCompat.getColor(this, R.color.indoor_text_primary));
            header.setTextSize(18f); header.setPadding(0, dp(20), 0, dp(4));
            destinationSections.addView(header);
            for (NbB2DestinationMenu.Entry entry : section.entries) {
                MaterialButton option = new MaterialButton(this);
                option.setText(destinationEntryLabel(entry)); option.setContentDescription(destinationEntryLabel(entry));
                option.setAllCaps(false); option.setTextSize(18f); option.setMinHeight(dp(56));
                LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT); params.topMargin = dp(6); option.setLayoutParams(params);
                option.setOnClickListener(view -> selectMenuDestination(entry)); destinationSections.addView(option);
            }
        }
        findViewById(R.id.button_voice_demo_menu_relocate).setVisibility(View.GONE);
        destinationMenuLayout.setVisibility(View.VISIBLE);
    }

    private void configureSpeechRecognizer() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) return;
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this);
        speechRecognizer.setRecognitionListener(new RecognitionListener() {
            @Override public void onReadyForSpeech(Bundle params) {
                listening = true;
                if (listeningMode == MODE_NAVIGATION) return;
                statusView.setText(listeningMode == MODE_DESTINATION
                        ? R.string.voice_demo_status_listening_destination : R.string.voice_demo_status_listening_confirmation);
            }
            @Override public void onBeginningOfSpeech() { }
            @Override public void onRmsChanged(float rmsdB) { }
            @Override public void onBufferReceived(byte[] buffer) { }
            @Override public void onEndOfSpeech() { listening = false; }
            @Override public void onError(int error) {
                listening = false;
                if (!voiceRecognitionGate.mayStartListening()) return;
                if (listeningMode == MODE_NAVIGATION) scheduleNavigationCommandListening(); else showSpeechRetry();
            }
            @Override public void onResults(Bundle results) {
                listening = false;
                long now = SystemClock.elapsedRealtime();
                if (!voiceRecognitionGate.acceptsResult(now)) {
                    long remaining = voiceRecognitionGate.remainingGuardMs(now);
                    Log.d(TAG, "speech_result_ignored guard_ms_remaining=" + remaining);
                    progressHandler.postDelayed(VoiceNavigationDemoActivity.this::startListening, remaining);
                    return;
                }
                ArrayList<String> matches = results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                if (matches == null || matches.isEmpty()) {
                    if (listeningMode == MODE_NAVIGATION) scheduleNavigationCommandListening(); else showSpeechRetry();
                } else handleSpeech(matches.get(0));
            }
            @Override public void onPartialResults(Bundle partialResults) { }
            @Override public void onEvent(int eventType, Bundle params) { }
        });
    }

    private void handleSpeech(String spokenText) {
        if (listeningMode == MODE_NAVIGATION && navigationCommandMode) {
            if (spokenText.contains("再說一次路線")) replayRouteSummary();
            else if (spokenText.contains("下一步")) nextInstruction();
            else if (spokenText.contains("再說一次")) replayCurrentInstruction();
            else if (spokenText.contains("停止")) requestStopConfirmation();
            else if (awaitingStopConfirmation && spokenText.contains("確定")) endNavigation();
            else scheduleNavigationCommandListening();
            return;
        }
        if (listeningMode == MODE_DESTINATION) {
            requestedDestination = destinationResolver.resolve(destinationData, spokenText);
            if (requestedDestination == null) {
                promptAndListen(getString(R.string.voice_demo_unknown_destination), MODE_DESTINATION);
                return;
            }
            if (selectedStart != null) {
                hideDestinationMenu();
                startNavigationImmediatelyAfterPlanning = true;
                announceDestinationThenPlan();
            } else {
                promptAndListen(getString(R.string.voice_demo_prompt_confirmation, requestedDestination.requestedName), MODE_CONFIRMATION);
            }
            findViewById(R.id.button_voice_demo_confirm_start).setVisibility(View.VISIBLE);
            return;
        }
        if (listeningMode == MODE_CONFIRMATION) {
            if (spokenText.contains("開始導航") || spokenText.contains("出發")) {
            findViewById(R.id.button_voice_demo_confirm_start).setVisibility(View.GONE);
            stopSpeechAndTts();
            if (visualStart != null) {
                selectedStart = new NbB2Destination(visualStart.landmarkId, "視覺地標 " + visualStart.landmarkId,
                        "視覺地標", "", visualStart.x, visualStart.y, false);
                planRouteFromManualStart();
            } else if (scannedQrStart != null) {
                selectedStart = new NbB2Destination(scannedQrStart.destinationId, scannedQrStart.name,
                        "QR 起點", "", scannedQrStart.x, scannedQrStart.y, false);
                startNavigationImmediatelyAfterPlanning = true;
                planRouteFromManualStart();
            } else {
                // Default to hands-free visual localization; companion controls appear only after timeout.
                openSurroundingsScanner();
            }
            } else if (spokenText.contains("不是") || spokenText.contains("不對")
                    || spokenText.contains("重新選擇") || spokenText.contains("取消")) {
                requestedDestination = null;
                findViewById(R.id.button_voice_demo_confirm_start).setVisibility(View.GONE);
                promptAndListen(getString(R.string.voice_demo_prompt_destination), MODE_DESTINATION);
            } else {
                promptAndListen(getString(R.string.voice_demo_confirmation_only_instruction), MODE_CONFIRMATION);
            }
            return;
        }
        if (listeningMode == MODE_START_METHOD && spokenText.contains("掃描")) {
            if (spokenText.toUpperCase(Locale.ROOT).contains("QR")) openQrStartScanner(false);
            else openSurroundingsScanner();
        } else if (listeningMode == MODE_START_METHOD && spokenText.contains("手動")) {
            stopSpeechAndTts();
            showManualStartPicker();
        } else {
            promptAndListen(getString(R.string.voice_demo_try_again), MODE_CONFIRMATION);
        }
    }

    private void showStartChoice() {
        showStartChoice(true);
    }

    private void showStartChoice(boolean announceChoice) {
        if (requestedDestination == null) { statusView.setText(R.string.voice_demo_route_failed); return; }
        if (announceChoice) promptAndListen(getString(R.string.voice_demo_prompt_start_method), MODE_START_METHOD);
        else {
            cancelListening();
            statusView.setText(R.string.voice_demo_start_method_title);
        }
        new AlertDialog.Builder(this)
                .setTitle(R.string.voice_demo_start_method_title)
                .setItems(new String[]{getString(R.string.voice_demo_scan_surroundings),
                        getString(R.string.voice_demo_scan_qr_start), getString(R.string.voice_demo_manual_start)}, (dialog, which) -> {
                    stopSpeechAndTts();
                    if (which == 0) openSurroundingsScanner();
                    else if (which == 1) openQrStartScanner(false);
                    else showManualStartPicker();
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    /** Shown only after the automatic 30-second surroundings scan does not confirm a location. */
    private void showLocationFallbackChoice() {
        if (requestedDestination == null) return;
        new AlertDialog.Builder(this)
                .setTitle(R.string.voice_demo_start_method_title)
                .setItems(new String[]{getString(R.string.voice_demo_scan_qr_start), getString(R.string.voice_demo_manual_start)},
                        (dialog, which) -> { if (which == 0) openQrStartScanner(false); else showManualStartPicker(); })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private void openSurroundingsScanner() {
        stopSpeechAndTts();
        if (!isVisualLocationEnabled()) { openQrStartScanner(false); return; }
        long requestedAt = SystemClock.elapsedRealtime();
        Log.i(TAG, "scan_surroundings_requested");
        startActivityForResult(new Intent(this, VisualLandmarkScanActivity.class)
                .putExtra(VisualLandmarkScanActivity.EXTRA_SCAN_REQUESTED_AT_MS, requestedAt), REQUEST_SCAN_SURROUNDINGS);
    }

    /** Direct entry preserves any current destination-input step if the user cancels the scanner. */
    private void openQrStartScanner(boolean fromDirectButton) {
        stopSpeechAndTts();
        qrScanStartedFromDirectButton = fromDirectButton;
        Log.i(TAG, "scan_qr_start_requested");
        startActivityForResult(new Intent(this, QrScanActivity.class), REQUEST_SCAN_QR_START);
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
                    visualStart = null;
                    scannedQrStart = null;
                    startNavigationImmediatelyAfterPlanning = false;
                    selectedStart = destinationData.destinations.get(which);
                    planRouteFromManualStart();
                })
                .setNegativeButton(android.R.string.cancel, (dialog, which) -> {
                    requestedDestination = null;
                    promptAndListen(getString(R.string.voice_demo_prompt_destination), MODE_DESTINATION);
                })
                .show();
    }

    /** Location-first flow used by the destination-menu re-location button. */
    private void showLocationMethodChoice() {
        if (destinationData == null) return;
        locationMethodSelectionActive = true;
        new AlertDialog.Builder(this)
                .setTitle(R.string.voice_demo_location_method_title)
                .setItems(new String[]{getString(R.string.voice_demo_scan_surroundings),
                        getString(R.string.voice_demo_scan_qr_start), getString(R.string.voice_demo_manual_start)},
                        (dialog, which) -> {
                            if (which == 0) openSurroundingsScanner();
                            else if (which == 1) openQrStartScanner(false);
                            else showManualLocationPicker();
                        })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private void showManualLocationPicker() {
        List<String> labels = new ArrayList<>();
        List<NbB2Destination> selectable = new ArrayList<>();
        for (NbB2Destination destination : destinationData.destinations) {
            if (!destination.hazard) {
                selectable.add(destination);
                labels.add(getString(R.string.voice_demo_start_item, destination.name, destination.id));
            }
        }
        new AlertDialog.Builder(this)
                .setTitle(R.string.voice_demo_start_title)
                .setItems(labels.toArray(new String[0]), (dialog, which) -> {
                    visualStart = null;
                    scannedQrStart = null;
                    selectedStart = selectable.get(which);
                    locationMethodSelectionActive = false;
                    showDestinationMenuAfterLocation();
                    promptAndListen(getString(R.string.voice_demo_prompt_destination_after_location, selectedStart.name), MODE_DESTINATION);
                })
                .setNegativeButton(android.R.string.cancel, (dialog, which) -> showLocationMethodChoice())
                .show();
    }

    /** Displays source-driven choices after a location has been confirmed but before a destination is chosen. */
    private void showDestinationMenuAfterLocation() {
        if (destinationData == null || selectedStart == null) return;
        destinationSelectionInProgress = false;
        destinationSections.removeAllViews();
        List<NbB2DestinationMenu.Section> sections = new NbB2DestinationMenu().create(destinationData, selectedStart.id);
        for (NbB2DestinationMenu.Section section : sections) {
            TextView header = new TextView(this);
            header.setText(destinationSectionTitle(section.type));
            header.setTextColor(ContextCompat.getColor(this, R.color.indoor_text_primary));
            header.setTextSize(18f);
            header.setPadding(0, dp(20), 0, dp(4));
            header.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
            destinationSections.addView(header);
            String lastSubgroup = null;
            for (NbB2DestinationMenu.Entry entry : section.entries) {
                if (entry.subgroupLabel != null && !entry.subgroupLabel.equals(lastSubgroup)) {
                    TextView subgroup = new TextView(this);
                    subgroup.setText(entry.subgroupLabel);
                    subgroup.setTextColor(ContextCompat.getColor(this, R.color.indoor_text_secondary));
                    subgroup.setTextSize(16f);
                    subgroup.setPadding(0, dp(12), 0, 0);
                    destinationSections.addView(subgroup);
                    lastSubgroup = entry.subgroupLabel;
                }
                MaterialButton option = new MaterialButton(this);
                option.setText(destinationEntryLabel(entry));
                option.setContentDescription(destinationEntryLabel(entry));
                option.setAllCaps(false);
                option.setTextSize(18f);
                option.setMinHeight(dp(56));
                LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                params.topMargin = dp(6);
                option.setLayoutParams(params);
                option.setOnClickListener(view -> selectMenuDestination(entry));
                destinationSections.addView(option);
            }
        }
        destinationMenuLayout.setVisibility(View.VISIBLE);
        findViewById(R.id.button_voice_demo_menu_relocate).setVisibility(View.VISIBLE);
    }

    private void hideDestinationMenu() {
        destinationMenuLayout.setVisibility(View.GONE);
        destinationSections.removeAllViews();
    }

    private void selectMenuDestination(NbB2DestinationMenu.Entry entry) {
        if (destinationSelectionInProgress) return;
        requestedDestination = entry.resolution;
        stopSpeechAndTts();
        startActivityForResult(new Intent(this, LocationMethodActivity.class)
                .putExtra(LocationMethodActivity.EXTRA_DESTINATION_NAME, entry.label), REQUEST_LOCATION_METHOD);
    }

    private void announceDestinationThenPlan() {
        if (requestedDestination == null || selectedStart == null || destinationSelectionInProgress && pendingDestinationPlanUtteranceId != null) return;
        destinationSelectionInProgress = true;
        setDestinationMenuEnabled(false);
        cancelListening();
        invalidatePendingPrompt();
        ttsManager.stop();
        statusView.setText(getString(R.string.voice_demo_planning_destination, requestedDestination.requestedName));
        String utteranceId = "voice_demo_destination_" + (++utteranceSequence);
        pendingDestinationPlanUtteranceId = utteranceId;
        if (!ttsReady || ttsManager.speak(getString(R.string.voice_demo_going_to, requestedDestination.requestedName),
                TextToSpeech.QUEUE_FLUSH, utteranceId) != TextToSpeech.SUCCESS) {
            pendingDestinationPlanUtteranceId = null;
            planRouteFromManualStart();
        }
    }

    private void setDestinationMenuEnabled(boolean enabled) {
        for (int i = 0; i < destinationSections.getChildCount(); i++) destinationSections.getChildAt(i).setEnabled(enabled);
        View relocate = findViewById(R.id.button_voice_demo_menu_relocate);
        relocate.setEnabled(enabled);
    }

    private String destinationSectionTitle(NbB2DestinationMenu.SectionType type) {
        switch (type) {
            case NEAREST: return getString(R.string.voice_demo_menu_nearest);
            case CLASSROOMS: return getString(R.string.voice_demo_menu_classrooms);
            case ELEVATORS: return getString(R.string.voice_demo_menu_elevators);
            case RESTROOMS: return getString(R.string.voice_demo_menu_restrooms);
            case ENTRANCES: return getString(R.string.voice_demo_menu_entrances);
            case EXTERNAL:
            default: return getString(R.string.voice_demo_menu_external);
        }
    }

    private String destinationEntryLabel(NbB2DestinationMenu.Entry entry) {
        return entry.section == NbB2DestinationMenu.SectionType.NEAREST
                ? getString(R.string.voice_demo_menu_nearest_item, entry.label) : entry.label;
    }

    private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }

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
            routeGuidance = NbB2RouteGuidance.create(route, destinationData);
            currentInstructions = new ArrayList<>();
            for (NbB2RouteGuidance.Step step : routeGuidance.steps) currentInstructions.add(step.spoken(step.distanceM));
            if (currentInstructions.isEmpty()) currentInstructions.addAll(NbB2LandmarkGuidance.withInitialHeading(route, selectedStartYawDeg()));
            stopDebugPositionSimulation();
            navigationProgress = new NbB2NavigationProgress(route, currentInstructions);
            routeSummaryView.setText(getString(R.string.voice_demo_route_summary, selectedStart.name, selectedStart.id,
                    route.destination.name, route.destination.id, route.lengthM));
            String direction = initialDirection(route);
            directionView.setText(getString(R.string.voice_demo_direction, direction));
            updateInstructionDisplay();
            routeCard.setVisibility(View.VISIBLE);
            controlsLayout.setVisibility(View.VISIBLE);
            repeatPromptButton.setVisibility(View.GONE);
            statusView.setText(R.string.voice_demo_navigation_started);
            showNavigationTemplate();
            if (startNavigationImmediatelyAfterPlanning) {
                startNavigationImmediatelyAfterPlanning = false;
                announceRouteSummaryThenStart();
            } else renderLocatedState(direction);
            announceVisualStart = false;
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
        if (navigationTemplateVisible) { navRenderer.repeat(); return; }
        if (currentRoute == null || currentInstructions == null || currentInstructions.isEmpty()) return;
        updateInstructionDisplay();
        speak(currentInstructions.get(instructionIndex));
    }

    /** Summary is spoken once before the first instruction; it does not alter the A* route. */
    private void announceRouteSummaryThenStart() {
        if (currentRoute == null) return;
        String summary = routeGuidance == null || routeGuidance.summary.isEmpty()
                ? getString(R.string.nav_distance_about, currentRoute.lengthM) : routeGuidance.summary;
        cancelListening();
        ttsManager.stop();
        pendingRouteSummaryUtteranceId = "voice_demo_route_summary_" + (++utteranceSequence);
        if (!ttsReady || ttsManager.speak(summary, TextToSpeech.QUEUE_FLUSH,
                pendingRouteSummaryUtteranceId) != TextToSpeech.SUCCESS) {
            pendingRouteSummaryUtteranceId = null;
            renderInstructionState();
        }
    }

    private void replayRouteSummary() {
        if (routeGuidance == null || routeGuidance.summary.isEmpty()) { replayCurrentInstruction(); return; }
        cancelListening();
        ttsManager.stop();
        pendingNavigationMessageUtteranceId = "voice_demo_route_summary_repeat_" + (++utteranceSequence);
        if (!ttsReady || ttsManager.speak(routeGuidance.summary, TextToSpeech.QUEUE_FLUSH,
                pendingNavigationMessageUtteranceId) != TextToSpeech.SUCCESS) {
            pendingNavigationMessageUtteranceId = null;
            startNavigationCommandListening();
        }
    }

    private NbB2RouteGuidance.Step currentGuidanceStep() {
        return routeGuidance == null || instructionIndex < 0 || instructionIndex >= routeGuidance.steps.size()
                ? null : routeGuidance.steps.get(instructionIndex);
    }

    private void nextInstruction() {
        if (currentRoute == null) return;
        if (navigationTemplateVisible) {
            int instructionCount = currentInstructions == null ? 0 : currentInstructions.size();
            NavigationNextAction.Result action = NavigationNextAction.resolve(navigationArrived,
                    instructionIndex, instructionCount);
            if (action == NavigationNextAction.Result.RETURN_HOME) {
                endNavigationAndReturnHome();
                return;
            }
            if (action == NavigationNextAction.Result.SHOW_ARRIVED) {
                renderArrivedState();
                return;
            }
            instructionIndex++;
            renderInstructionState();
            return;
        }
        if (currentInstructions == null || instructionIndex >= currentInstructions.size() - 1) {
            statusView.setText(R.string.voice_demo_completed);
            speak(getString(R.string.voice_demo_completed));
            return;
        }
        instructionIndex++;
        replayCurrentInstruction();
    }

    private void endNavigation() {
        awaitingStopConfirmation = false;
        progressHandler.removeCallbacks(stopConfirmTimeout);
        stopSpeechAndTts();
        currentRoute = null;
        currentInstructions = null;
        routeGuidance = null;
        stopStepEstimation();
        navigationProgress = null;
        stopDebugPositionSimulation();
        requestedDestination = null;
        selectedStart = null;
        navigationArrived = false;
        routeCard.setVisibility(View.GONE);
        controlsLayout.setVisibility(View.GONE);
        repeatPromptButton.setVisibility(View.VISIBLE);
        hideNavigationTemplate();
        statusView.setText(R.string.voice_demo_ended);
        speak(getString(R.string.voice_demo_ended));
    }

    private void rescanStart() {
        stopSpeechAndTts();
        currentRoute = null;
        currentInstructions = null;
        routeGuidance = null;
        stopStepEstimation();
        navigationProgress = null;
        stopDebugPositionSimulation();
        visualStart = null;
        scannedQrStart = null;
        startNavigationImmediatelyAfterPlanning = true;
        selectedStart = null;
        routeCard.setVisibility(View.GONE);
        controlsLayout.setVisibility(View.GONE);
        repeatPromptButton.setVisibility(View.VISIBLE);
        hideNavigationTemplate();
        hideDestinationMenu();
        if (requestedDestination == null) showLocationMethodChoice();
        else showStartChoice();
    }

    private void showNavigationTemplate() {
        navigationTemplateVisible = true;
        inputContent.setVisibility(View.GONE);
        navigationTemplate.setVisibility(View.VISIBLE);
        startNavigationCameraPreview();
    }

    /** Used by every arrived-state "下一步" entry point after preview cleanup. */
    private void endNavigationAndReturnHome() {
        endNavigation();
        finish();
    }

    private void hideNavigationTemplate() {
        stopNavigationCameraPreview();
        navigationTemplateVisible = false;
        navigationTemplate.setVisibility(View.GONE);
        inputContent.setVisibility(View.VISIBLE);
    }

    private void renderLocatedState(String direction) {
        if (currentRoute == null || selectedStart == null) return;
        navigationCommandMode = false;
        navigationArrived = false;
        String destinationName = currentRoute.destination.name;
        String locationName = selectedStart.name == null || selectedStart.name.isEmpty() ? selectedStart.id : selectedStart.name;
        navRenderer.render(NavScreenModel.forState(NavUiState.LOCATED)
                .title(getString(R.string.nav_title_destination, destinationName))
                .trackingBadge(getString(R.string.nav_badge_located))
                .instruction(getString(R.string.nav_instruction_current_position),
                        getString(R.string.nav_instruction_align, direction))
                .distanceHint(getString(R.string.nav_distance_about, currentRoute.lengthM))
                .ttsText(getString(R.string.nav_tts_located, locationName, destinationName, currentRoute.lengthM, direction))
                .build());
    }

    private void renderInstructionState() {
        if (currentRoute == null || currentInstructions == null || currentInstructions.isEmpty()) return;
        navigationCommandMode = true;
        navigationArrived = false;
        instructionIndex = Math.max(0, Math.min(instructionIndex, currentInstructions.size() - 1));
        NbB2RouteGuidance.Step guidanceStep = currentGuidanceStep();
        if (guidanceStep != null) {
            startStepEstimation(guidanceStep.distanceM);
            currentInstructions.set(instructionIndex, guidanceStep.spoken(guidanceStep.distanceM));
        }
        String instruction = currentInstructions.get(instructionIndex);
        boolean left = instruction.contains("左轉") || instruction.contains("向左");
        boolean right = instruction.contains("右轉") || instruction.contains("向右");
        if (left || right) {
            renderTurnAheadState(instruction);
            return;
        }
        navRenderer.render(NavScreenModel.forState(NavUiState.NAVIGATING)
                .title(getString(R.string.nav_title_destination, currentRoute.destination.name))
                .trackingBadge(stepSensorRegistered ? getString(R.string.nav_badge_step_estimate) : getString(R.string.nav_badge_manual))
                .instruction(getString(R.string.nav_instruction_straight), instruction)
                .progress(getString(R.string.nav_segment, instructionIndex + 1, currentInstructions.size()),
                        guidanceStep == null ? null : getString(R.string.nav_remaining, guidanceStep.distanceM), progressPercent())
                .ttsText(instruction)
                .build());
    }

    private void renderTurnAheadState(String instruction) {
        if (currentRoute == null) return;
        navigationCommandMode = true;
        navigationArrived = false;
        boolean left = instruction.contains("左");
        NavScreenModel.Builder builder = NavScreenModel.forState(NavUiState.TURN_AHEAD)
                .icon(left ? NavScreenModel.Icon.TURN_LEFT : NavScreenModel.Icon.TURN_RIGHT)
                .title(getString(R.string.nav_title_destination, currentRoute.destination.name))
                .trackingBadge(getString(R.string.nav_badge_manual))
                .instruction(left ? getString(R.string.nav_instruction_turn_left) : getString(R.string.nav_instruction_turn_right), instruction)
                .progress(getString(R.string.nav_segment, instructionIndex + 1, currentInstructions == null ? 1 : currentInstructions.size()),
                        null, progressPercent())
                .ttsText(instruction);
        navRenderer.render(builder.build());
    }

    private void renderTrackingLostState() {
        if (currentRoute == null) return;
        navigationCommandMode = false;
        navigationArrived = false;
        navRenderer.render(NavScreenModel.forState(NavUiState.TRACKING_LOST)
                .title(getString(R.string.nav_title_destination, currentRoute.destination.name))
                .trackingBadge(getString(R.string.nav_badge_lost))
                .instruction(getString(R.string.nav_instruction_stop), null)
                .ttsText(getString(R.string.nav_tts_lost))
                .build());
    }

    private void renderArrivedState() {
        if (currentRoute == null) return;
        navigationCommandMode = true;
        navigationArrived = true;
        stopStepEstimation();
        stopNavigationCameraPreview();
        navRenderer.render(NavScreenModel.forState(NavUiState.ARRIVED)
                .title(getString(R.string.nav_title_destination, currentRoute.destination.name))
                .trackingBadge(getString(R.string.nav_badge_manual))
                .instruction(getString(R.string.nav_instruction_arrived),
                        getString(R.string.nav_instruction_destination, currentRoute.destination.name))
                .ttsText(getString(R.string.nav_tts_arrived, currentRoute.destination.name))
                .build());
    }

    private Integer progressPercent() {
        if (currentInstructions == null || currentInstructions.size() < 2) return null;
        return Math.min(100, Math.round((instructionIndex * 100f) / (currentInstructions.size() - 1)));
    }

    private void startStepEstimation(double segmentDistanceM) {
        stopStepEstimation();
        stepDistanceEstimator = new StepDistanceEstimator(readStrideMeters());
        stepDistanceEstimator.resetSegment(segmentDistanceM);
        if (stepDetector == null) {
            Log.i(TAG, "step_estimate_unavailable sensor_missing");
            return;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
                && ContextCompat.checkSelfPermission(this, Manifest.permission.ACTIVITY_RECOGNITION)
                != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.ACTIVITY_RECOGNITION},
                    REQUEST_ACTIVITY_RECOGNITION);
            return;
        }
        registerStepDetector();
    }

    private double readStrideMeters() {
        return StepDistanceEstimator.clampStride(getSharedPreferences("advanced_settings", MODE_PRIVATE)
                .getFloat("navigation_stride_m", (float) StepDistanceEstimator.DEFAULT_STRIDE_M));
    }

    private void registerStepDetector() {
        if (stepSensorRegistered || stepDetector == null || sensorManager == null || !navigationCommandMode
                || navigationArrived || !navigationTemplateVisible) return;
        stepSensorRegistered = sensorManager.registerListener(this, stepDetector, SensorManager.SENSOR_DELAY_NORMAL);
        Log.i(TAG, "step_estimate_register registered=" + stepSensorRegistered);
    }

    private void stopStepEstimation() {
        progressHandler.removeCallbacks(zeroDistanceReminderTick);
        if (stepSensorRegistered && sensorManager != null) sensorManager.unregisterListener(this, stepDetector);
        stepSensorRegistered = false;
    }

    @Override public void onSensorChanged(SensorEvent event) {
        if (event.sensor.getType() != Sensor.TYPE_STEP_DETECTOR || !stepSensorRegistered
                || stepDistanceEstimator == null || navigationArrived) return;
        applyStepEstimate(stepDistanceEstimator.onStep(SystemClock.elapsedRealtime()));
    }

    @Override public void onAccuracyChanged(Sensor sensor, int accuracy) { }

    private void applyStepEstimate(StepDistanceEstimator.Update update) {
        NbB2RouteGuidance.Step step = currentGuidanceStep();
        if (step == null || navRenderer == null) return;
        navRenderer.updateEstimatedProgress(step.spoken(update.remainingM),
                getString(R.string.nav_remaining, update.remainingM), update.progressPercent,
                getString(R.string.nav_badge_step_estimate));
        if (update.announceNear) {
            navHaptics.play(NavScreenModel.Haptic.SHORT_1);
            speakNavigationMessage("快到了，準備" + step.nextActionText() + "。", false);
        }
        if (update.announceZero) {
            speakNavigationMessage("應該到了，如果已到轉角請按下一步。", true);
        }
    }

    private void deliverZeroDistanceReminder() {
        if (!navigationCommandMode || navigationArrived || stepDistanceEstimator == null) return;
        StepDistanceEstimator.Update update = stepDistanceEstimator.onTime(SystemClock.elapsedRealtime());
        if (update.announceZero) speakNavigationMessage("應該到了，如果已到轉角請按下一步。", true);
    }

    private void speakNavigationMessage(String message, boolean scheduleZeroReminder) {
        cancelListening();
        ttsManager.stop();
        pendingNavigationMessageUtteranceId = "voice_demo_navigation_message_" + (++utteranceSequence);
        if (!ttsReady || ttsManager.speak(message, TextToSpeech.QUEUE_FLUSH,
                pendingNavigationMessageUtteranceId) != TextToSpeech.SUCCESS) {
            pendingNavigationMessageUtteranceId = null;
            startNavigationCommandListening();
        }
        if (scheduleZeroReminder && stepDistanceEstimator != null && stepDistanceEstimator.canRemindAtZero()) {
            progressHandler.removeCallbacks(zeroDistanceReminderTick);
            progressHandler.postDelayed(zeroDistanceReminderTick, StepDistanceEstimator.ZERO_REMINDER_INTERVAL_MS);
        }
    }

    private void onNavigationTemplatePrimary(NavScreenModel model) {
        switch (model.primaryAction) {
            case START_NAVIGATION:
                instructionIndex = 0;
                announceRouteSummaryThenStart();
                break;
            case REPEAT:
                navRenderer.repeat();
                break;
            case RELOCATE:
                rescanStart();
                break;
            case NEW_DESTINATION:
                endNavigation();
                showDestinationMenuBeforeLocation();
                promptAndListen(getString(R.string.voice_demo_prompt_destination), MODE_DESTINATION);
                break;
            default:
                break;
        }
    }

    private void onNavigationTemplateSecondary(NavScreenModel model) {
        switch (model.secondaryAction) {
            case END_NAVIGATION:
            case RETURN_HOME:
                endNavigationAndReturnHome();
                break;
            case RELOCATE:
                rescanStart();
                break;
            case CALL_ASSISTANCE:
                new AlertDialog.Builder(this)
                        .setTitle(R.string.nav_assistance_title)
                        .setMessage(R.string.nav_assistance_message)
                        .setPositiveButton(R.string.nav_assistance_close, null)
                        .show();
                break;
            default:
                break;
        }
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
            if (navigationTemplateVisible) {
                if (event.type == NbB2NavigationProgress.EventType.PAUSED) renderTrackingLostState();
                else if (event.type == NbB2NavigationProgress.EventType.ARRIVED) renderArrivedState();
                else if (event.type == NbB2NavigationProgress.EventType.APPROACH_TURN) renderTurnAheadState(event.text);
                else if (event.type == NbB2NavigationProgress.EventType.PASSED_TURN
                        || event.type == NbB2NavigationProgress.EventType.STARTED
                        || event.type == NbB2NavigationProgress.EventType.RESUMED) renderInstructionState();
                continue;
            }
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

    /** Visual landmarks and QR starts both provide yaw in the shared NB B2 convention. */
    private double selectedStartYawDeg() {
        if (scannedQrStart != null) return scannedQrStart.yawDeg;
        return visualStart == null ? Double.NaN : visualStart.yawDeg;
    }

    private void promptAndListen(String prompt, int mode) {
        cancelListening();
        invalidatePendingPrompt();
        ttsManager.stop();
        listeningMode = mode;
        lastListeningPrompt = prompt;
        statusView.setText(prompt);
        repeatPromptButton.setVisibility(View.VISIBLE);
        if (!ttsReady) {
            statusView.setText(R.string.voice_demo_tts_unavailable);
            return;
        }
        String utteranceId = UTTERANCE_PROMPT_PREFIX + (++utteranceSequence);
        activePromptUtteranceId = utteranceId;
        promptAwaitingCompletion = true;
        if (ttsManager.speak(prompt, TextToSpeech.QUEUE_FLUSH, utteranceId) != TextToSpeech.SUCCESS) {
            handlePromptSpeechFailed(utteranceId);
        }
    }

    private boolean speak(String message) {
        return ttsReady && ttsManager.speak(message, TextToSpeech.QUEUE_FLUSH,
                UTTERANCE_MESSAGE_PREFIX + (++utteranceSequence)) == TextToSpeech.SUCCESS;
    }

    private void startListening() {
        if (speechRecognizer == null || listening || isFinishing() || destroyed
                || !voiceRecognitionGate.mayStartListening()
                || ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) return;
        Intent recognizerIntent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        recognizerIntent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        recognizerIntent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.TAIWAN.toLanguageTag());
        recognizerIntent.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false);
        voiceRecognitionGate.onListeningStarted(SystemClock.elapsedRealtime());
        speechRecognizer.startListening(recognizerIntent);
    }

    private void startNavigationCommandListening() {
        if (!activityVisible || !navigationCommandMode || !navigationTemplateVisible || currentRoute == null) return;
        listeningMode = MODE_NAVIGATION;
        startListening();
    }

    private boolean isVisualLocationEnabled() {
        return VisualLocationAvailability.isEnabled(getSharedPreferences("advanced_settings", MODE_PRIVATE)
                .getBoolean("visual_landmark_location", false));
    }

    private void requestStopConfirmation() {
        awaitingStopConfirmation = true;
        progressHandler.removeCallbacks(stopConfirmTimeout);
        progressHandler.postDelayed(stopConfirmTimeout, STOP_CONFIRM_TIMEOUT_MS);
        promptAndListen("確定要結束導航嗎？請說確定。", MODE_NAVIGATION);
    }

    private void scheduleNavigationCommandListening() {
        if (!navigationCommandMode || !navigationTemplateVisible || destroyed) return;
        progressHandler.removeCallbacks(navigationListenTick);
        progressHandler.postDelayed(navigationListenTick, 500L);
    }

    @Override public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (navigationTemplateVisible && currentRoute != null) {
            if (keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) { nextInstruction(); return true; }
            if (keyCode == KeyEvent.KEYCODE_VOLUME_UP) { replayCurrentInstruction(); return true; }
        }
        return super.onKeyDown(keyCode, event);
    }

    private void cancelListening() {
        listening = false;
        if (speechRecognizer != null) speechRecognizer.cancel();
    }

    private void stopSpeechAndTts() {
        cancelListening();
        navigationCommandMode = false;
        invalidatePendingPrompt();
        pendingQrRescanUtteranceId = null;
        pendingDestinationPlanUtteranceId = null;
        pendingRouteSummaryUtteranceId = null;
        pendingNavigationMessageUtteranceId = null;
        ttsManager.stop();
        voiceRecognitionGate.onTtsFinished();
    }

    private void invalidatePendingPrompt() {
        promptAwaitingCompletion = false;
        activePromptUtteranceId = null;
    }

    /** Accessible recovery when speech recognition times out or the prompt could not play. */
    private void replayCurrentPrompt() {
        if (currentRoute != null || lastListeningPrompt == null) return;
        promptAndListen(lastListeningPrompt, listeningMode);
    }

    private void showSpeechRetry() {
        if (destroyed || currentRoute != null) return;
        statusView.setText(R.string.voice_demo_no_speech);
        repeatPromptButton.setVisibility(View.VISIBLE);
    }

    private void handlePromptSpeechFailed(String utteranceId) {
        if (!utteranceId.equals(activePromptUtteranceId)) return;
        invalidatePendingPrompt();
        if (!destroyed && currentRoute == null) {
            runOnUiThread(() -> {
                statusView.setText(R.string.voice_demo_tts_unavailable);
                repeatPromptButton.setVisibility(View.VISIBLE);
            });
        }
    }

    @Override public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions,
                                                       @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_RECORD_AUDIO) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) beginDestinationFlowWhenReady();
            else { statusView.setText(R.string.voice_demo_permission_denied); speak(getString(R.string.voice_demo_permission_denied)); }
        } else if (requestCode == REQUEST_NAVIGATION_CAMERA) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED
                    && navigationTemplateVisible) startNavigationCameraPreview();
            else showNavigationCameraFallback("camera_permission_denied");
        } else if (requestCode == REQUEST_ACTIVITY_RECOGNITION) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) registerStepDetector();
            else Log.i(TAG, "step_estimate_permission_denied");
        }
    }

    @Override @SuppressWarnings("deprecation")
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_LOCATION_METHOD) {
            if (resultCode == RESULT_OK && data != null) {
                String method = data.getStringExtra(LocationMethodActivity.EXTRA_METHOD);
                if (LocationMethodActivity.METHOD_QR.equals(method)) openQrStartScanner(false);
                else openSurroundingsScanner();
            }
            return;
        }
        if (requestCode == REQUEST_SCAN_QR_START) {
            handleQrStartResult(resultCode, data);
            return;
        }
        if (requestCode != REQUEST_SCAN_SURROUNDINGS) return;
        if (resultCode == RESULT_OK && data != null && data.hasExtra(QrScanActivity.EXTRA_QR_VALUE)) {
            handleQrStartResult(resultCode, data);
            return;
        }
        // The scan screen temporarily owns the shared TTS listener; restore ours before any prompt.
        if (ttsReady) configureTtsListener();
        if (resultCode != RESULT_OK || data == null || landmarkStartProvider == null) {
            Log.i(TAG, "scan_result_not_available result_code=" + resultCode + "; returning_to_start_choice");
            if (locationMethodSelectionActive && requestedDestination == null) showLocationMethodChoice();
            else showLocationFallbackChoice();
            return;
        }
        String landmarkId = data.getStringExtra(EXTRA_VISUAL_LANDMARK_ID);
        double yaw = data.hasExtra(EXTRA_VISUAL_LANDMARK_YAW_DEG)
                ? data.getDoubleExtra(EXTRA_VISUAL_LANDMARK_YAW_DEG, Double.NaN) : Double.NaN;
        visualStart = landmarkStartProvider.resolve(landmarkId, yaw);
        if (!visualStart.available) {
            visualStart = null;
            if (locationMethodSelectionActive && requestedDestination == null) showLocationMethodChoice();
            else showLocationFallbackChoice();
            return;
        }
        scannedQrStart = null;
        startNavigationImmediatelyAfterPlanning = true;
        announceVisualStart = true;
        Log.i(TAG, "scan_result_received landmark=" + visualStart.landmarkId + " x=" + visualStart.x + " y=" + visualStart.y);
        selectedStart = new NbB2Destination(visualStart.landmarkId, "視覺地標 " + visualStart.landmarkId,
                "視覺地標", "", visualStart.x, visualStart.y, false);
        if (requestedDestination == null) {
            locationMethodSelectionActive = false;
            showDestinationMenuAfterLocation();
            promptAndListen(getString(R.string.voice_demo_prompt_destination_after_location, selectedStart.name), MODE_DESTINATION);
        } else {
            speak("已確認位置：" + selectedStart.name + "。開始導航。");
            planRouteFromManualStart();
        }
    }

    private void handleQrStartResult(int resultCode, Intent data) {
        if (resultCode != RESULT_OK || data == null || qrCodeData == null) {
            Log.i(TAG, "qr_start_not_available result_code=" + resultCode);
            if (locationMethodSelectionActive && requestedDestination == null) showLocationMethodChoice();
            else if (qrScanStartedFromDirectButton) resumeInterruptedVoiceStep(); else showStartChoice();
            return;
        }
        String rawPayload = data.getStringExtra(QrScanActivity.EXTRA_QR_VALUE);
        NbB2QrCode resolved = qrCodeData.resolvePayload(rawPayload);
        if (resolved == null) {
            Log.w(TAG, "qr_start_rejected payload=" + rawPayload);
            announceInvalidQrAndRescan();
            return;
        }
        visualStart = null;
        scannedQrStart = resolved;
        locationMethodSelectionActive = false;
        selectedStart = new NbB2Destination(resolved.destinationId, resolved.name,
                "QR 起點", "", resolved.x, resolved.y, false);
        Log.i(TAG, "qr_start_received code=" + resolved.code + " destination=" + resolved.destinationId
                + " x=" + resolved.x + " y=" + resolved.y + " yaw=" + resolved.yawDeg);
        if (requestedDestination != null) {
            // A QR code supplies a confirmed yaw, so it can begin the first route segment directly.
            startNavigationImmediatelyAfterPlanning = true;
            announceDestinationThenPlan();
        } else {
            showDestinationMenuAfterLocation();
            promptAndListen(getString(R.string.voice_demo_prompt_destination_after_location, resolved.name), MODE_DESTINATION);
        }
    }

    private void resumeInterruptedVoiceStep() {
        if (lastListeningPrompt != null) promptAndListen(lastListeningPrompt, listeningMode);
        else promptAndListen(getString(R.string.voice_demo_prompt_destination), MODE_DESTINATION);
    }

    private void announceInvalidQrAndRescan() {
        cancelListening();
        invalidatePendingPrompt();
        ttsManager.stop();
        String utteranceId = "voice_demo_qr_invalid_" + (++utteranceSequence);
        pendingQrRescanUtteranceId = utteranceId;
        statusView.setText(R.string.voice_demo_qr_not_navigation);
        if (!ttsReady || ttsManager.speak(getString(R.string.voice_demo_qr_not_navigation),
                TextToSpeech.QUEUE_FLUSH, utteranceId) != TextToSpeech.SUCCESS) {
            pendingQrRescanUtteranceId = null;
            openQrStartScanner(qrScanStartedFromDirectButton);
        }
    }

    @Override protected void onResume() {
        super.onResume();
        activityVisible = true;
        if (ttsReady) configureTtsListener();
        if (navigationTemplateVisible && currentRoute != null) startNavigationCameraPreview();
        if (navigationTemplateVisible && navigationCommandMode && !navigationArrived) {
            registerStepDetector();
            startNavigationCommandListening();
        }
    }

    @Override protected void onPause() {
        // Do not count steps taken while this activity is in the background.
        activityVisible = false;
        stopStepEstimation();
        super.onPause();
    }

    @Override protected void onStop() {
        // A delayed onDone callback must never reopen the microphone after this page is hidden;
        // preserve navigation state so a foreground return can continue the same segment.
        stopNavigationCameraPreview();
        cancelListening();
        ttsManager.stop();
        voiceRecognitionGate.onTtsFinished();
        super.onStop();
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

    /** Starts a preview-only CameraX use case. A failure deliberately leaves manual navigation usable. */
    private void startNavigationCameraPreview() {
        if (!navigationTemplateVisible || isFinishing() || destroyed) return;
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            showNavigationCameraFallback("camera_permission_missing");
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.CAMERA}, REQUEST_NAVIGATION_CAMERA);
            return;
        }
        navigationCameraController.start(new NavigationCameraPreviewController.Listener() {
            @Override public void onCameraPreviewReady() {
                if (!navigationTemplateVisible) return;
                findViewById(R.id.navigation_camera_preview).setVisibility(View.VISIBLE);
                navigationCameraOverlay.setVisibility(View.VISIBLE);
                navRenderer.setCameraPreviewActive(true);
            }
            @Override public void onCameraPreviewUnavailable(@NonNull String reason) {
                showNavigationCameraFallback(reason);
            }
        });
    }

    private void stopNavigationCameraPreview() {
        if (navigationCameraController != null) navigationCameraController.stop();
        View preview = findViewById(R.id.navigation_camera_preview);
        if (preview != null) preview.setVisibility(View.GONE);
        if (navigationCameraOverlay != null) navigationCameraOverlay.setVisibility(View.GONE);
        if (navRenderer != null) navRenderer.setCameraPreviewActive(false);
    }

    private void showNavigationCameraFallback(String reason) {
        Log.w(TAG, "navigation_camera_preview_unavailable reason=" + reason);
        if (navigationCameraController != null) navigationCameraController.stop();
        View preview = findViewById(R.id.navigation_camera_preview);
        if (preview != null) preview.setVisibility(View.GONE);
        if (navigationCameraOverlay != null) navigationCameraOverlay.setVisibility(View.GONE);
        if (navRenderer != null) navRenderer.setCameraPreviewActive(false);
    }

    private void configureTtsListener() {
        ttsManager.setProgressListener(this, new UtteranceProgressListener() {
            @Override public void onStart(String utteranceId) {
                voiceRecognitionGate.onTtsStarted();
                runOnUiThread(VoiceNavigationDemoActivity.this::cancelListening);
            }
            @Override public void onDone(String utteranceId) {
                voiceRecognitionGate.onTtsFinished();
                if (utteranceId.equals(activePromptUtteranceId) && promptAwaitingCompletion) {
                    invalidatePendingPrompt();
                    runOnUiThread(VoiceNavigationDemoActivity.this::startListening);
                } else if (utteranceId.equals(pendingQrRescanUtteranceId)) {
                    pendingQrRescanUtteranceId = null;
                    runOnUiThread(() -> openQrStartScanner(qrScanStartedFromDirectButton));
                } else if (utteranceId.equals(pendingDestinationPlanUtteranceId)) {
                    pendingDestinationPlanUtteranceId = null;
                    runOnUiThread(VoiceNavigationDemoActivity.this::planRouteFromManualStart);
                } else if (utteranceId.equals(pendingRouteSummaryUtteranceId)) {
                    pendingRouteSummaryUtteranceId = null;
                    runOnUiThread(VoiceNavigationDemoActivity.this::renderInstructionState);
                } else if (utteranceId.equals(pendingNavigationMessageUtteranceId)) {
                    pendingNavigationMessageUtteranceId = null;
                    runOnUiThread(VoiceNavigationDemoActivity.this::startNavigationCommandListening);
                } else if (utteranceId.startsWith("nav_template_") && navigationCommandMode) {
                    runOnUiThread(VoiceNavigationDemoActivity.this::startNavigationCommandListening);
                }
            }
            @Override public void onError(String utteranceId) {
                voiceRecognitionGate.onTtsFinished();
                if (utteranceId.equals(pendingQrRescanUtteranceId)) {
                    pendingQrRescanUtteranceId = null;
                    runOnUiThread(() -> openQrStartScanner(qrScanStartedFromDirectButton));
                    return;
                }
                if (utteranceId.equals(pendingDestinationPlanUtteranceId)) {
                    pendingDestinationPlanUtteranceId = null;
                    runOnUiThread(VoiceNavigationDemoActivity.this::planRouteFromManualStart);
                    return;
                }
                if (utteranceId.equals(pendingRouteSummaryUtteranceId)) {
                    pendingRouteSummaryUtteranceId = null;
                    runOnUiThread(VoiceNavigationDemoActivity.this::renderInstructionState);
                    return;
                }
                if (utteranceId.equals(pendingNavigationMessageUtteranceId)) {
                    pendingNavigationMessageUtteranceId = null;
                    runOnUiThread(VoiceNavigationDemoActivity.this::startNavigationCommandListening);
                    return;
                }
                handlePromptSpeechFailed(utteranceId);
            }
        });
    }

    private static String readableError(Exception error) {
        return error.getMessage() == null ? error.getClass().getSimpleName() : error.getMessage();
    }
}
