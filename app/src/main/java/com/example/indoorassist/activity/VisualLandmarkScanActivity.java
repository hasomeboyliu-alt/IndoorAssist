package com.example.indoorassist.activity;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.ImageFormat;
import android.graphics.Rect;
import android.graphics.YuvImage;
import android.hardware.Camera;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.speech.tts.TextToSpeech;
import android.util.Log;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.example.indoorassist.R;
import com.example.indoorassist.navigation.nbb2.NbB2VisualLandmarkIndex;
import com.example.indoorassist.navigation.nbb2.NbB2VisualLandmarkIndexRepository;
import com.example.indoorassist.navigation.nbb2.NbB2VisualLandmarkStartProvider;
import com.example.indoorassist.speech.TtsManager;
import com.example.indoorassist.vision.VisualLandmarkDecisionPolicy;
import com.example.indoorassist.vision.VisualLandmarkMatcher;
import com.example.indoorassist.vision.LandmarkClassifier;
import com.example.indoorassist.vision.LandmarkClassificationPolicy;

import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * On-device-only surroundings scan. Preview frames are throttled, encoded in memory for ORB,
 * matched on a single worker, and immediately discarded; no frame is persisted or uploaded.
 */
@SuppressWarnings("deprecation")
public final class VisualLandmarkScanActivity extends AppCompatActivity implements SurfaceHolder.Callback {
    public static final String EXTRA_SCAN_REQUESTED_AT_MS = "scan_requested_at_ms";
    private static final String TAG = "IA-LandmarkScan";
    private static final int CAMERA_PERMISSION_REQUEST = 3102;
    private static final int REQUEST_NAVIGATION_QR = 3103;
    private static final long ANALYSIS_INTERVAL_MS = 500L; // At most two latest frames per second.
    private static final int REQUIRED_STABLE_ANALYSES = 3;
    private static final long SCAN_TIMEOUT_MS = 30_000L;

    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final VisualLandmarkMatcher matcher = new VisualLandmarkMatcher();
    private final LandmarkClassifier classifier = new LandmarkClassifier();
    private final LandmarkClassificationPolicy.ConsecutiveTracker classifierTracker = new LandmarkClassificationPolicy.ConsecutiveTracker();
    private final TtsManager tts = TtsManager.getInstance();
    private final List<String> consecutiveIds = new ArrayList<>();
    private final Map<String, Integer> rejectionCounts = new HashMap<>();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private SurfaceHolder surfaceHolder;
    private Camera camera;
    private TextView statusView, candidateView, progressBadgeView;
    private boolean surfaceReady, announced;
    private volatile boolean matcherReady, analysisInProgress, scanPaused, resultDelivered;
    private long lastAnalysisMs;
    private long scanRequestedAtMs;
    private boolean firstPreviewLogged;
    private int previewWidth, previewHeight;
    private NbB2VisualLandmarkStartProvider startProvider;
    private NbB2VisualLandmarkStartProvider.Start pendingStart;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_visual_landmark_scan);
        scanRequestedAtMs = getIntent().getLongExtra(EXTRA_SCAN_REQUESTED_AT_MS, SystemClock.elapsedRealtime());
        statusView = findViewById(R.id.text_landmark_scan_status);
        candidateView = findViewById(R.id.text_landmark_scan_candidate);
        progressBadgeView = findViewById(R.id.text_landmark_scan_progress_badge);
        findViewById(R.id.button_landmark_scan_retry).setOnClickListener(view -> resumeScan());
        findViewById(R.id.button_landmark_scan_qr).setOnClickListener(view -> {
            scanPaused = true;
            startActivityForResult(new Intent(this, QrScanActivity.class), REQUEST_NAVIGATION_QR);
        });
        findViewById(R.id.button_landmark_scan_manual).setOnClickListener(view -> finish());
        SurfaceView preview = findViewById(R.id.landmark_scan_preview);
        surfaceHolder = preview.getHolder();
        surfaceHolder.addCallback(this);
        tts.acquire(this, status -> announceWhenReady());
        loadMatcherAndIndex();
    }

    private void loadMatcherAndIndex() {
        statusView.setText(R.string.landmark_scan_loading);
        worker.execute(() -> {
            try {
                VisualLandmarkMatcher.LoadSummary summary = matcher.load(getApplicationContext());
                Log.i(TAG, "reference_ready cache_hit=" + summary.cacheHit + " points=" + summary.pointCount
                        + " photos=" + summary.photoCount + " load_ms=" + summary.loadElapsedMs
                        + " asset_read_ms=" + summary.assetReadMs + " decode_ms=" + summary.bitmapDecodeMs
                        + " orb_ms=" + summary.orbFeatureMs);
                classifier.load(getApplicationContext());
                NbB2VisualLandmarkIndex index = new NbB2VisualLandmarkIndexRepository().load(getApplicationContext());
                startProvider = new NbB2VisualLandmarkStartProvider(index);
                matcherReady = true;
                runOnUiThread(this::announceWhenReady);
            } catch (Exception error) {
                runOnUiThread(() -> statusView.setText(getString(R.string.landmark_scan_load_failed, messageOf(error))));
            }
        });
    }

    private void announceWhenReady() {
        if (!matcherReady || camera == null || announced) return;
        announced = true;
        statusView.setText(R.string.landmark_scan_prompt);
        tts.speak(getString(R.string.landmark_scan_prompt), TextToSpeech.QUEUE_FLUSH, "landmark_scan_prompt");
        scheduleTimeout();
    }

    private void onPreviewFrame(byte[] data, Camera source) {
        if (!firstPreviewLogged) {
            firstPreviewLogged = true;
            Log.i(TAG, "first_preview_frame_after_scan_command_ms=" + (SystemClock.elapsedRealtime() - scanRequestedAtMs));
        }
        if (!matcherReady || startProvider == null || scanPaused || analysisInProgress) return;
        long now = SystemClock.elapsedRealtime();
        if (now - lastAnalysisMs < ANALYSIS_INTERVAL_MS) return;
        if (previewWidth <= 0 || previewHeight <= 0) return;
        long intervalMs = lastAnalysisMs == 0L ? -1L : now - lastAnalysisMs;
        lastAnalysisMs = now;
        analysisInProgress = true;
        Log.d(TAG, "analysis_scheduled interval_ms=" + intervalMs + " frame_bytes=" + data.length);
        byte[] latestFrame = data.clone(); // Camera reuses its preview buffer immediately.
        worker.execute(() -> analyzeLatestFrame(latestFrame));
    }

    private void analyzeLatestFrame(byte[] nv21) {
        try {
            byte[] jpeg = toJpeg(nv21, previewWidth, previewHeight);
            LandmarkClassifier.Result result = classifier.classifyJpeg(jpeg);
            runOnUiThread(() -> handleClassifierResult(result));
        } catch (Exception error) {
            runOnUiThread(() -> statusView.setText(getString(R.string.landmark_scan_analysis_failed, messageOf(error))));
        } finally {
            analysisInProgress = false;
        }
    }

    private static byte[] toJpeg(byte[] nv21, int width, int height) {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        new YuvImage(nv21, ImageFormat.NV21, width, height, null)
                .compressToJpeg(new Rect(0, 0, width, height), 85, output);
        return output.toByteArray();
    }

    private void handleResult(VisualLandmarkMatcher.MatchResult result) {
        if (scanPaused || resultDelivered || isFinishing()) return;
        Log.d(TAG, "analysis_result total_ms=" + result.totalMs + " decode_ms=" + result.queryDecodeMs
                + " orb_ms=" + result.queryOrbMs + " compare_ms=" + result.comparisonMs
                + " first=" + (result.first == null ? "-" : result.first.landmarkId)
                + " second=" + (result.second == null ? "-" : result.second.landmarkId)
                + " accepted=" + result.frameAccepted + " reason=" + result.rejectionReason);
        if (!result.frameAccepted || result.first == null) {
            recordRejection(result.rejectionReason);
            resetEvidence(getString(R.string.landmark_scan_unconfirmed));
            return;
        }
        NbB2VisualLandmarkStartProvider.Start start = startProvider.resolve(result.first.landmarkId,
                result.first.hasReferenceYaw() ? result.first.referenceYawDeg : Double.NaN);
        if (!start.available) {
            recordRejection("index_not_allowed:" + result.first.landmarkId);
            resetEvidence(getString(R.string.landmark_scan_start_not_allowed, result.first.landmarkId));
            return;
        }
        if (consecutiveIds.isEmpty() || consecutiveIds.get(0).equals(result.first.landmarkId)) {
            consecutiveIds.add(result.first.landmarkId);
        } else {
            consecutiveIds.clear();
            consecutiveIds.add(result.first.landmarkId);
        }
        statusView.setText(getString(R.string.landmark_scan_progress, consecutiveIds.size(), REQUIRED_STABLE_ANALYSES));
        progressBadgeView.setText("視覺地標 " + consecutiveIds.size() + "/" + REQUIRED_STABLE_ANALYSES);
        Log.d(TAG, "stable_evidence landmark=" + result.first.landmarkId + " count=" + consecutiveIds.size()
                + " reset_reasons=" + rejectionCounts);
        if (consecutiveIds.size() < REQUIRED_STABLE_ANALYSES) return;
        scanPaused = true;
        pendingStart = start;
        candidateView.setText(getString(R.string.landmark_scan_candidate, start.landmarkId, start.x, start.y));
        Log.i(TAG, "third_stable_frame landmark=" + start.landmarkId + " x=" + start.x + " y=" + start.y);
        returnStartOnce();
    }

    /** New classifier result gate; it never changes the retained ORB matcher implementation. */
    private void handleClassifierResult(LandmarkClassifier.Result result) {
        if (scanPaused || resultDelivered || isFinishing()) return;
        LandmarkClassifier.Candidate candidate = result.first();
        NbB2VisualLandmarkStartProvider.Start start = candidate == null || startProvider == null ? null
                : startProvider.resolve(candidate.label, Double.NaN);
        boolean accepted = candidate != null && start != null && LandmarkClassificationPolicy.frameAccepted(
                candidate.label, candidate.probability, result.margin, start.available);
        int count = classifierTracker.accept(candidate == null ? null : candidate.label, accepted);
        if (!accepted) {
            recordRejection(candidate == null ? "classifier_no_candidate" : "classifier_rejected");
            resetEvidence(getString(R.string.landmark_scan_unconfirmed));
            return;
        }
        statusView.setText(getString(R.string.landmark_scan_progress, count, REQUIRED_STABLE_ANALYSES));
        progressBadgeView.setText("視覺地標 " + count + "/" + REQUIRED_STABLE_ANALYSES);
        if (!classifierTracker.confirmed()) return;
        scanPaused = true;
        pendingStart = start;
        candidateView.setText(getString(R.string.landmark_scan_candidate, start.landmarkId, start.x, start.y));
        Log.i(TAG, "classifier_confirmed landmark=" + start.landmarkId + " confidence=" + candidate.probability
                + " margin=" + result.margin + " inference_ms=" + result.inferenceMs);
        returnStartOnce();
    }

    private void resetEvidence(String message) {
        consecutiveIds.clear();
        classifierTracker.reset();
        if (progressBadgeView != null) progressBadgeView.setText("視覺地標 0/" + REQUIRED_STABLE_ANALYSES);
        pendingStart = null;
        candidateView.setText("");
        statusView.setText(message);
    }

    private void resumeScan() {
        if (resultDelivered) return;
        scanPaused = false;
        resetEvidence(getString(R.string.landmark_scan_prompt));
        tts.speak(getString(R.string.landmark_scan_prompt), TextToSpeech.QUEUE_FLUSH, "landmark_scan_retry");
        scheduleTimeout();
    }

    private void returnStartOnce() {
        if (pendingStart == null || !pendingStart.available) return;
        if (resultDelivered) return;
        resultDelivered = true;
        Log.i(TAG, "return_landmark_once landmark=" + pendingStart.landmarkId + " scan_elapsed_ms="
                + (SystemClock.elapsedRealtime() - scanRequestedAtMs));
        mainHandler.removeCallbacksAndMessages(null);
        releaseCamera();
        Intent data = new Intent()
                .putExtra(VoiceNavigationDemoActivity.EXTRA_VISUAL_LANDMARK_ID, pendingStart.landmarkId);
        if (pendingStart.hasYaw()) {
            data.putExtra(VoiceNavigationDemoActivity.EXTRA_VISUAL_LANDMARK_YAW_DEG, pendingStart.yawDeg);
        }
        setResult(RESULT_OK, data);
        finish();
    }

    private void scheduleTimeout() {
        mainHandler.removeCallbacksAndMessages(null);
        mainHandler.postDelayed(() -> {
            if (resultDelivered || isFinishing()) return;
            scanPaused = true;
            Log.w(TAG, "scan_timeout_ms=" + SCAN_TIMEOUT_MS + " rejection_counts=" + rejectionCounts);
            statusView.setText(R.string.landmark_scan_timeout);
            setResult(RESULT_CANCELED);
            finish();
        }, SCAN_TIMEOUT_MS);
    }

    private void recordRejection(String reason) {
        String key = reason == null || reason.isEmpty() ? "unknown" : reason;
        rejectionCounts.put(key, rejectionCounts.containsKey(key) ? rejectionCounts.get(key) + 1 : 1);
    }

    private void openBackCameraIfReady() {
        if (!surfaceReady || camera != null || ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) return;
        int back = findBackCamera();
        if (back < 0) { statusView.setText(R.string.landmark_scan_no_camera); return; }
        try {
            camera = Camera.open(back);
            camera.setDisplayOrientation(90);
            camera.setPreviewDisplay(surfaceHolder);
            Camera.Size size = camera.getParameters().getPreviewSize();
            previewWidth = size.width;
            previewHeight = size.height;
            camera.setPreviewCallback(this::onPreviewFrame);
            camera.startPreview();
            announceWhenReady();
        } catch (Exception error) {
            releaseCamera();
            statusView.setText(getString(R.string.landmark_scan_camera_failed, messageOf(error)));
        }
    }

    private int findBackCamera() {
        Camera.CameraInfo info = new Camera.CameraInfo();
        for (int index = 0; index < Camera.getNumberOfCameras(); index++) {
            Camera.getCameraInfo(index, info);
            if (info.facing == Camera.CameraInfo.CAMERA_FACING_BACK) return index;
        }
        return -1;
    }

    private void ensureCameraPermission() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) openBackCameraIfReady();
        else ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.CAMERA}, CAMERA_PERMISSION_REQUEST);
    }

    @Override public void surfaceCreated(@NonNull SurfaceHolder holder) { surfaceReady = true; ensureCameraPermission(); }
    @Override public void surfaceChanged(@NonNull SurfaceHolder holder, int format, int width, int height) { }
    @Override public void surfaceDestroyed(@NonNull SurfaceHolder holder) { surfaceReady = false; releaseCamera(); }
    @Override protected void onResume() { super.onResume(); ensureCameraPermission(); }
    @Override protected void onPause() { releaseCamera(); super.onPause(); }
    @Override protected void onDestroy() { mainHandler.removeCallbacksAndMessages(null); tts.stop(); tts.release(this); matcher.close(); classifier.close(); worker.shutdownNow(); super.onDestroy(); }
    private void releaseCamera() { if (camera == null) return; camera.setPreviewCallback(null); try { camera.stopPreview(); } catch (RuntimeException ignored) { } camera.release(); camera = null; }
    @Override public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] results) {
        super.onRequestPermissionsResult(requestCode, permissions, results);
        if (requestCode == CAMERA_PERMISSION_REQUEST && results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) openBackCameraIfReady();
        else if (requestCode == CAMERA_PERMISSION_REQUEST) { statusView.setText(R.string.landmark_scan_permission_denied); setResult(RESULT_CANCELED); finish(); }
    }
    @Override @SuppressWarnings("deprecation")
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQUEST_NAVIGATION_QR) return;
        if (resultCode == RESULT_OK && data != null && data.hasExtra(QrScanActivity.EXTRA_QR_VALUE)) {
            Intent result = new Intent().putExtra(QrScanActivity.EXTRA_QR_VALUE,
                    data.getStringExtra(QrScanActivity.EXTRA_QR_VALUE));
            setResult(RESULT_OK, result);
            finish();
        } else resumeScan();
    }
    private static String messageOf(Exception error) { return error.getMessage() == null ? error.getClass().getSimpleName() : error.getMessage(); }
}
