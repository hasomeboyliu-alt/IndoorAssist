package com.example.indoorassist.activity;

import android.Manifest;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.hardware.Camera;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.example.indoorassist.R;
import com.example.indoorassist.vision.VisualLandmarkDecisionPolicy;
import com.example.indoorassist.vision.VisualLandmarkMatcher;
import com.example.indoorassist.vision.LandmarkClassifier;
import com.example.indoorassist.vision.LandmarkClassificationPolicy;
import com.example.indoorassist.navigation.nbb2.NbB2VisualLandmarkIndex;
import com.example.indoorassist.navigation.nbb2.NbB2VisualLandmarkIndexRepository;
import com.example.indoorassist.navigation.nbb2.NbB2VisualLandmarkStartProvider;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Offline NB B2 visual-landmark experiment. It deliberately does not emit navigation instructions. */
@SuppressWarnings("deprecation")
public final class VisualLandmarkTestActivity extends AppCompatActivity implements SurfaceHolder.Callback {
    private static final int CAMERA_PERMISSION_REQUEST = 3101;
    private static final String LOG_PREFERENCES = "visual_landmark_test_log";
    private static final String LOG_KEY = "records";

    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final VisualLandmarkMatcher matcher = new VisualLandmarkMatcher();
    private final LandmarkClassifier classifier = new LandmarkClassifier();
    private final LandmarkClassificationPolicy.ConsecutiveTracker classifierTracker = new LandmarkClassificationPolicy.ConsecutiveTracker();
    private final List<VisualLandmarkMatcher.MatchResult> burstResults = new ArrayList<>();
    private final List<LandmarkClassifier.Result> classifierResults = new ArrayList<>();
    private SurfaceHolder surfaceHolder;
    private Camera camera;
    private Button captureButton, useAsNavigationStartButton;
    private Spinner actualPointSpinner;
    private TextView loadedText, positionText, firstCandidateText, secondCandidateText, elapsedText, statusText, debugText, statisticsText;
    private TextView classifierTop3Text, classifierProgressText, classifierResultText, classifierReportText;
    private boolean surfaceReady, matcherReady, captureInProgress;
    private int completedFrames;
    private long burstStartedAt;
    private int positionGeneration;
    private NbB2VisualLandmarkStartProvider visualLandmarkStartProvider;
    private NbB2VisualLandmarkStartProvider.Start acceptedNavigationStart;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_visual_landmark_test);
        SurfaceView preview = findViewById(R.id.visual_landmark_camera_preview);
        captureButton = findViewById(R.id.button_visual_landmark_capture);
        useAsNavigationStartButton = findViewById(R.id.button_visual_landmark_use_as_start);
        actualPointSpinner = findViewById(R.id.spinner_visual_landmark_actual_point);
        loadedText = findViewById(R.id.text_visual_landmark_loaded);
        positionText = findViewById(R.id.text_visual_landmark_position);
        firstCandidateText = findViewById(R.id.text_visual_landmark_first);
        secondCandidateText = findViewById(R.id.text_visual_landmark_second);
        elapsedText = findViewById(R.id.text_visual_landmark_elapsed);
        statusText = findViewById(R.id.text_visual_landmark_status);
        debugText = findViewById(R.id.text_visual_landmark_debug);
        statisticsText = findViewById(R.id.text_visual_landmark_statistics);
        classifierTop3Text = findViewById(R.id.text_landmark_classifier_top3);
        classifierProgressText = findViewById(R.id.text_landmark_classifier_progress);
        classifierResultText = findViewById(R.id.text_landmark_classifier_result);
        classifierReportText = findViewById(R.id.text_landmark_classifier_report);
        captureButton.setEnabled(false);
        useAsNavigationStartButton.setEnabled(false);
        useAsNavigationStartButton.setOnClickListener(view -> openVoiceDemoFromAcceptedStart());
        captureButton.setOnClickListener(view -> startBurst());
        findViewById(R.id.button_visual_landmark_back).setOnClickListener(view -> finish());
        surfaceHolder = preview.getHolder();
        surfaceHolder.addCallback(this);
        clearEstimatedPosition();
        refreshStatistics();
        loadReferences();
    }

    private void loadReferences() {
        statusText.setText(R.string.visual_landmark_loading);
        worker.execute(() -> {
            try {
                VisualLandmarkMatcher.LoadSummary summary = matcher.load(getApplicationContext());
                classifier.load(getApplicationContext());
                NbB2VisualLandmarkIndex index = new NbB2VisualLandmarkIndexRepository().load(getApplicationContext());
                runOnUiThread(() -> {
                    matcherReady = true;
                    visualLandmarkStartProvider = new NbB2VisualLandmarkStartProvider(index);
                    loadedText.setText(getString(R.string.visual_landmark_loaded, summary.pointCount, summary.photoCount)
                            + "\n" + getString(R.string.landmark_classifier_loaded, classifier.labels().size(), classifier.isNchw() ? "NCHW" : "NHWC"));
                    classifierReportText.setText(getString(R.string.landmark_classifier_report, readModelReport()));
                    loadActualPointChoices(summary.landmarks);
                    if (!summary.warnings.isEmpty()) {
                        debugText.setText(getString(R.string.visual_landmark_library_warnings, String.join("；", summary.warnings)));
                    }
                    statusText.setText(R.string.visual_landmark_ready);
                    updateCaptureAvailability();
                });
            } catch (Exception exception) {
                runOnUiThread(() -> showLoadError(getString(R.string.visual_landmark_load_error, messageOf(exception))));
            }
        });
    }

    /** Actual point is only a test label; it never filters the candidate library. */
    private void loadActualPointChoices(List<VisualLandmarkMatcher.LandmarkInfo> landmarks) {
        List<String> choices = new ArrayList<>();
        choices.add(getString(R.string.visual_landmark_outside));
        for (VisualLandmarkMatcher.LandmarkInfo landmark : landmarks) choices.add(landmark.landmarkId);
        actualPointSpinner.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, choices));
    }

    private void startBurst() {
        if (!matcherReady || camera == null || captureInProgress) return;
        captureInProgress = true;
        acceptedNavigationStart = null;
        useAsNavigationStartButton.setEnabled(false);
        completedFrames = 0;
        burstResults.clear();
        classifierResults.clear();
        classifierTracker.reset();
        burstStartedAt = SystemClock.elapsedRealtime();
        clearEstimatedPosition();
        firstCandidateText.setText(R.string.visual_landmark_first_waiting);
        secondCandidateText.setText(R.string.visual_landmark_second_waiting);
        debugText.setText("");
        classifierTop3Text.setText(R.string.landmark_classifier_waiting);
        classifierProgressText.setText(getString(R.string.landmark_classifier_progress, 0, LandmarkClassificationPolicy.CONSECUTIVE));
        classifierResultText.setText(R.string.landmark_classifier_not_confirmed);
        statusText.setText(getString(R.string.visual_landmark_burst_start, VisualLandmarkDecisionPolicy.REQUIRED_CONSECUTIVE_FRAMES));
        updateCaptureAvailability();
        captureBurstFrame(0);
    }

    private void captureBurstFrame(int index) {
        if (!captureInProgress || camera == null) { finishBurstWithError(getString(R.string.visual_landmark_camera_error, "相機預覽已停止")); return; }
        try {
            camera.takePicture(null, null, (jpeg, ignored) -> {
                try { if (camera != null) camera.startPreview(); } catch (RuntimeException ignoredStart) { }
                worker.execute(() -> matchFrame(index, jpeg));
                if (index + 1 < VisualLandmarkDecisionPolicy.REQUIRED_CONSECUTIVE_FRAMES) {
                    mainHandler.postDelayed(() -> captureBurstFrame(index + 1), VisualLandmarkDecisionPolicy.FRAME_INTERVAL_MS);
                }
            });
        } catch (RuntimeException exception) {
            finishBurstWithError(getString(R.string.visual_landmark_camera_error, messageOf(exception)));
        }
    }

    private void matchFrame(int index, byte[] jpeg) {
        try {
            VisualLandmarkMatcher.MatchResult result = matcher.match(jpeg);
            LandmarkClassifier.Result classification = classifier.classifyJpeg(jpeg);
            runOnUiThread(() -> onFrameMatched(index, result, classification));
        } catch (Exception exception) {
            runOnUiThread(() -> finishBurstWithError(getString(R.string.visual_landmark_match_error, messageOf(exception))));
        }
    }

    private void onFrameMatched(int index, VisualLandmarkMatcher.MatchResult result, LandmarkClassifier.Result classification) {
        if (!captureInProgress) return;
        burstResults.add(result);
        classifierResults.add(classification);
        updateClassifierUi(classification);
        completedFrames++;
        statusText.setText(getString(R.string.visual_landmark_burst_progress, completedFrames,
                VisualLandmarkDecisionPolicy.REQUIRED_CONSECUTIVE_FRAMES));
        if (completedFrames == VisualLandmarkDecisionPolicy.REQUIRED_CONSECUTIVE_FRAMES) finishBurst();
    }

    private void finishBurst() {
        long elapsedMs = SystemClock.elapsedRealtime() - burstStartedAt;
        VisualLandmarkMatcher.MatchResult finalFrame = burstResults.get(burstResults.size() - 1);
        LandmarkClassifier.Result finalClassification = classifierResults.get(classifierResults.size() - 1);
        List<String> candidateIds = new ArrayList<>();
        boolean everyFrameAccepted = true;
        List<String> reasons = new ArrayList<>();
        for (VisualLandmarkMatcher.MatchResult frame : burstResults) {
            candidateIds.add(frame.first == null ? null : frame.first.landmarkId);
            if (!frame.frameAccepted) { everyFrameAccepted = false; reasons.add(frame.rejectionReason); }
        }
        boolean stable = VisualLandmarkDecisionPolicy.hasStableConsensus(candidateIds);
        if (!stable) reasons.add("連續影格未支持同一採集點");
        VisualLandmarkMatcher.Candidate candidate = finalFrame.first;
        boolean coordinateValid = candidate != null && candidate.hasValidPosition();
        if (!coordinateValid) reasons.add("候選點缺少有效 XY 座標");
        boolean accepted = everyFrameAccepted && stable && coordinateValid;
        String reason = accepted ? "" : joinUnique(reasons);
        firstCandidateText.setText(candidateText(R.string.visual_landmark_first, finalFrame.first));
        secondCandidateText.setText(candidateText(R.string.visual_landmark_second, finalFrame.second));
        elapsedText.setText(getString(R.string.visual_landmark_elapsed, elapsedMs));
        debugText.setText(debugText(finalFrame, candidateIds, reason));
        if (accepted) {
            showEstimatedPosition(candidate, confidenceFor(candidate));
            statusText.setText(R.string.visual_landmark_confirmed_test_only);
            acceptedNavigationStart = visualLandmarkStartProvider == null ? null : visualLandmarkStartProvider.resolve(
                    candidate.landmarkId, candidate.hasReferenceYaw() ? candidate.referenceYawDeg : Double.NaN);
            useAsNavigationStartButton.setEnabled(acceptedNavigationStart != null && acceptedNavigationStart.available);
        } else {
            clearEstimatedPosition();
            statusText.setText(R.string.visual_landmark_unconfirmed);
        }
        recordResult(finalFrame, elapsedMs, accepted, reason, candidateIds);
        updateClassifierFinalResult(finalClassification);
        captureInProgress = false;
        updateCaptureAvailability();
    }

    private String candidateText(int label, VisualLandmarkMatcher.Candidate candidate) {
        return candidate == null ? getString(label, getString(R.string.visual_landmark_no_candidate), "-", "-", "-")
                : getString(label, candidate.landmarkId, String.valueOf(candidate.rawScore), String.valueOf(candidate.inliers),
                String.format(java.util.Locale.US, "%.2f", candidate.inlierRatio));
    }

    private String debugText(VisualLandmarkMatcher.MatchResult frame, List<String> ids, String reason) {
        String first = frame.first == null ? "-" : frame.first.landmarkId;
        String second = frame.second == null ? "-" : frame.second.landmarkId;
        List<String> printableIds = new ArrayList<>();
        for (String id : ids) printableIds.add(id == null ? "-" : id);
        return getString(R.string.visual_landmark_debug, first, second, String.join(", ", printableIds),
                reason.isEmpty() ? getString(R.string.visual_landmark_debug_passed) : reason);
    }

    private void showEstimatedPosition(VisualLandmarkMatcher.Candidate candidate, String confidence) {
        positionGeneration++;
        int generation = positionGeneration;
        String z = candidate.hasZ() ? getString(R.string.visual_landmark_z_value, candidate.getZ())
                : getString(R.string.visual_landmark_z_unavailable);
        positionText.setText(getString(R.string.visual_landmark_estimated_position, displayMapId(candidate.mapId),
                candidate.landmarkId, candidate.getX(), candidate.getY(), z, confidence));
        mainHandler.postDelayed(() -> {
            if (generation == positionGeneration) {
                clearEstimatedPosition();
                statusText.setText(R.string.visual_landmark_result_expired);
            }
        }, VisualLandmarkDecisionPolicy.RESULT_TTL_MS);
    }

    private void clearEstimatedPosition() {
        positionGeneration++;
        positionText.setText(R.string.visual_landmark_lost);
        acceptedNavigationStart = null;
        if (useAsNavigationStartButton != null) useAsNavigationStartButton.setEnabled(false);
    }

    private void openVoiceDemoFromAcceptedStart() {
        if (acceptedNavigationStart == null || !acceptedNavigationStart.available) return;
        Intent intent = new Intent(this, VoiceNavigationDemoActivity.class)
                .putExtra(VoiceNavigationDemoActivity.EXTRA_VISUAL_LANDMARK_ID, acceptedNavigationStart.landmarkId);
        if (acceptedNavigationStart.hasYaw()) {
            intent.putExtra(VoiceNavigationDemoActivity.EXTRA_VISUAL_LANDMARK_YAW_DEG, acceptedNavigationStart.yawDeg);
        }
        startActivity(intent);
    }

    private String confidenceFor(VisualLandmarkMatcher.Candidate candidate) {
        return candidate.inliers >= VisualLandmarkDecisionPolicy.MIN_RANSAC_INLIERS * 2
                && candidate.inlierRatio >= 0.65d ? "HIGH" : "MEDIUM";
    }

    private String displayMapId(String mapId) {
        return "nb_b2".equalsIgnoreCase(mapId) ? "NB B2" : mapId;
    }

    private void updateClassifierUi(LandmarkClassifier.Result result) {
        LandmarkClassifier.Candidate first = result.first();
        boolean indexed = first != null && visualLandmarkStartProvider != null
                && visualLandmarkStartProvider.resolve(first.label, Double.NaN).available;
        boolean frameAccepted = first != null && LandmarkClassificationPolicy.frameAccepted(first.label,
                first.probability, result.margin, indexed);
        int consecutive = classifierTracker.accept(first == null ? null : first.label, frameAccepted);
        classifierTop3Text.setText(getString(R.string.landmark_classifier_top3, topLabels(result)));
        classifierProgressText.setText(getString(R.string.landmark_classifier_progress, consecutive,
                LandmarkClassificationPolicy.CONSECUTIVE));
        classifierResultText.setText(frameAccepted ? getString(R.string.landmark_classifier_frame_accepted)
                : getString(R.string.landmark_classifier_not_confirmed));
    }

    private void updateClassifierFinalResult(LandmarkClassifier.Result result) {
        LandmarkClassifier.Candidate first = result.first();
        if (!classifierTracker.confirmed() || first == null) return;
        NbB2VisualLandmarkStartProvider.Start start = visualLandmarkStartProvider.resolve(first.label, Double.NaN);
        if (!start.available) return;
        classifierResultText.setText(getString(R.string.landmark_classifier_confirmed, first.label, start.x, start.y,
                result.inferenceMs));
    }

    private String topLabels(LandmarkClassifier.Result result) {
        StringBuilder text = new StringBuilder();
        int limit = Math.min(3, result.top.size());
        for (int i = 0; i < limit; i++) {
            LandmarkClassifier.Candidate item = result.top.get(i);
            if (i > 0) text.append("\n");
            text.append(i + 1).append(". ").append(item.label).append(" ")
                    .append(String.format(java.util.Locale.US, "%.3f", item.probability));
        }
        text.append("\nmargin ").append(String.format(java.util.Locale.US, "%.3f", result.margin));
        return text.toString();
    }

    private String readModelReport() {
        try (java.io.InputStream input = getAssets().open("report.json"); java.io.ByteArrayOutputStream output = new java.io.ByteArrayOutputStream()) {
            byte[] buffer = new byte[1024]; int read;
            while ((read = input.read(buffer)) != -1) output.write(buffer, 0, read);
            return new String(output.toByteArray(), StandardCharsets.UTF_8);
        } catch (Exception error) { return getString(R.string.landmark_classifier_report_unavailable); }
    }

    private void recordResult(VisualLandmarkMatcher.MatchResult result, long elapsedMs, boolean accepted,
                              String rejectionReason, List<String> frameCandidates) {
        try {
            SharedPreferences preferences = getSharedPreferences(LOG_PREFERENCES, MODE_PRIVATE);
            JSONArray records = new JSONArray(preferences.getString(LOG_KEY, "[]"));
            String actual = String.valueOf(actualPointSpinner.getSelectedItem());
            String predicted = result.first == null ? null : result.first.landmarkId;
            String outcome = !accepted ? "UNRECOGNIZED" : getString(R.string.visual_landmark_outside).equals(actual)
                    ? "OUTSIDE_FALSE_POSITIVE" : actual.equals(predicted) ? "CORRECT" : "WRONG";
            JSONObject record = new JSONObject();
            record.put("timestamp_ms", System.currentTimeMillis());
            record.put("actual_point", actual); record.put("first_candidate", predicted == null ? JSONObject.NULL : predicted);
            record.put("first_raw_score", result.first == null ? JSONObject.NULL : result.first.rawScore);
            record.put("first_inliers", result.first == null ? JSONObject.NULL : result.first.inliers);
            record.put("first_inlier_ratio", result.first == null ? JSONObject.NULL : result.first.inlierRatio);
            record.put("second_candidate", result.second == null ? JSONObject.NULL : result.second.landmarkId);
            record.put("second_raw_score", result.second == null ? JSONObject.NULL : result.second.rawScore);
            record.put("second_inliers", result.second == null ? JSONObject.NULL : result.second.inliers);
            record.put("accepted", accepted); record.put("rejection_reason", rejectionReason);
            record.put("frame_candidates", new JSONArray(frameCandidates)); record.put("elapsed_ms", elapsedMs); record.put("outcome", outcome);
            records.put(record); preferences.edit().putString(LOG_KEY, records.toString()).apply();
            refreshStatistics();
        } catch (Exception ignored) { }
    }

    private void refreshStatistics() {
        try {
            JSONArray records = new JSONArray(getSharedPreferences(LOG_PREFERENCES, MODE_PRIVATE).getString(LOG_KEY, "[]"));
            int correct = 0, wrong = 0, unrecognized = 0, outsideFalsePositive = 0;
            for (int i = 0; i < records.length(); i++) {
                JSONObject record = records.getJSONObject(i);
                String actual = record.optString("actual_point", "");
                String outcome = record.optString("outcome", "");
                if (getString(R.string.visual_landmark_outside).equals(actual)) {
                    if ("OUTSIDE_FALSE_POSITIVE".equals(outcome)) outsideFalsePositive++;
                } else if ("CORRECT".equals(outcome)) correct++;
                else if ("WRONG".equals(outcome)) wrong++;
                else if ("UNRECOGNIZED".equals(outcome)) unrecognized++;
            }
            statisticsText.setText(getString(R.string.visual_landmark_statistics, correct, wrong, unrecognized, outsideFalsePositive));
        } catch (Exception exception) {
            statisticsText.setText(R.string.visual_landmark_statistics_unavailable);
        }
    }

    private String joinUnique(List<String> values) {
        List<String> unique = new ArrayList<>();
        for (String value : values) if (value != null && !value.isEmpty() && !unique.contains(value)) unique.add(value);
        return unique.isEmpty() ? "證據不足" : String.join("；", unique);
    }

    private void finishBurstWithError(String message) {
        if (!captureInProgress) { showStatusError(message); return; }
        captureInProgress = false; clearEstimatedPosition(); statusText.setText(message); updateCaptureAvailability();
    }

    private void openBackCameraIfReady() {
        if (!surfaceReady || camera != null || ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) return;
        int backCamera = findBackCamera();
        if (backCamera < 0) { showStatusError(getString(R.string.visual_landmark_camera_error, getString(R.string.visual_landmark_no_back_camera))); return; }
        try {
            camera = Camera.open(backCamera); camera.setDisplayOrientation(90); camera.setPreviewDisplay(surfaceHolder); camera.startPreview(); updateCaptureAvailability();
        } catch (Exception exception) { releaseCamera(); showStatusError(getString(R.string.visual_landmark_camera_error, messageOf(exception))); }
    }

    private int findBackCamera() {
        Camera.CameraInfo info = new Camera.CameraInfo();
        for (int index = 0; index < Camera.getNumberOfCameras(); index++) { Camera.getCameraInfo(index, info); if (info.facing == Camera.CameraInfo.CAMERA_FACING_BACK) return index; }
        return -1;
    }
    private void updateCaptureAvailability() { captureButton.setEnabled(matcherReady && camera != null && !captureInProgress); }
    private void showLoadError(String text) { matcherReady = false; captureInProgress = false; clearEstimatedPosition(); statusText.setText(text); updateCaptureAvailability(); }
    private void showStatusError(String text) { statusText.setText(text); }
    private static String messageOf(Exception exception) { return exception.getMessage() == null ? exception.getClass().getSimpleName() : exception.getMessage(); }
    @Override public void surfaceCreated(@NonNull SurfaceHolder holder) { surfaceReady = true; ensureCameraPermission(); }
    @Override public void surfaceChanged(@NonNull SurfaceHolder holder, int format, int width, int height) { }
    @Override public void surfaceDestroyed(@NonNull SurfaceHolder holder) { surfaceReady = false; releaseCamera(); }
    @Override protected void onResume() { super.onResume(); ensureCameraPermission(); }
    @Override protected void onPause() { mainHandler.removeCallbacksAndMessages(null); releaseCamera(); super.onPause(); }
    @Override protected void onDestroy() { matcher.close(); classifier.close(); worker.shutdownNow(); super.onDestroy(); }
    private void ensureCameraPermission() { if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) openBackCameraIfReady(); else ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.CAMERA}, CAMERA_PERMISSION_REQUEST); }
    @Override public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] results) {
        super.onRequestPermissionsResult(requestCode, permissions, results);
        if (requestCode == CAMERA_PERMISSION_REQUEST && results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) openBackCameraIfReady();
        else if (requestCode == CAMERA_PERMISSION_REQUEST) showStatusError(getString(R.string.visual_landmark_camera_permission_denied));
    }
    private void releaseCamera() { if (camera == null) return; try { camera.stopPreview(); } catch (RuntimeException ignored) { } camera.release(); camera = null; updateCaptureAvailability(); }
}
