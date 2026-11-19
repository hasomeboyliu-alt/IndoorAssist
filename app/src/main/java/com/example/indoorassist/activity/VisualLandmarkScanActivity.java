package com.example.indoorassist.activity;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.ImageFormat;
import android.graphics.Rect;
import android.graphics.YuvImage;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.ImageAnalysis;
import androidx.camera.core.ImageProxy;
import androidx.camera.core.Preview;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.example.indoorassist.R;
import com.example.indoorassist.navigation.nbb2.NbB2QrCode;
import com.example.indoorassist.navigation.nbb2.NbB2QrCodeData;
import com.example.indoorassist.navigation.nbb2.NbB2QrCodeRepository;
import com.example.indoorassist.navigation.nbb2.NbB2QrScanPolicy;
import com.example.indoorassist.navigation.nbb2.NbB2LocatorStart;
import com.example.indoorassist.navigation.nbb2.NbB2VisualLandmarkIndex;
import com.example.indoorassist.navigation.nbb2.NbB2VisualLandmarkIndexRepository;
import com.example.indoorassist.navigation.nbb2.NbB2VisualLandmarkStartProvider;
import com.example.indoorassist.speech.TtsManager;
import com.example.indoorassist.vision.LandmarkClassificationPolicy;
import com.example.indoorassist.vision.LandmarkClassifier;
import com.google.android.gms.tasks.Task;
import com.google.common.util.concurrent.ListenableFuture;
import com.google.mlkit.vision.barcode.BarcodeScanner;
import com.google.mlkit.vision.barcode.BarcodeScannerOptions;
import com.google.mlkit.vision.barcode.BarcodeScanning;
import com.google.mlkit.vision.barcode.common.Barcode;
import com.google.mlkit.vision.common.InputImage;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * One in-app CameraX locator. QR is always analysed; optional landmark classification uses the
 * same latest ImageAnalysis frame, never opens the Google code-scanner UI and never stores frames.
 */
public final class VisualLandmarkScanActivity extends AppCompatActivity implements SensorEventListener {
    public static final String EXTRA_SCAN_REQUESTED_AT_MS = "scan_requested_at_ms";
    public static final String EXTRA_ENABLE_VISUAL = "enable_visual_landmarks";
    public static final String EXTRA_MANUAL_START_REQUESTED = "manual_start_requested";
    public static final String EXTRA_RESULT_TYPE = "locator_result_type";
    public static final String EXTRA_START_ID = "locator_start_id";
    public static final String EXTRA_START_X = "locator_start_x";
    public static final String EXTRA_START_Y = "locator_start_y";
    public static final String EXTRA_START_YAW = "locator_start_yaw";
    public static final String EXTRA_QR_PAYLOAD = "locator_qr_payload";
    private static final String TAG = "IA-LocatorScan";
    private static final int CAMERA_PERMISSION_REQUEST = 3102;
    private static final long ANALYSIS_INTERVAL_MS = LandmarkClassificationPolicy.MIN_SAMPLE_INTERVAL_MS;
    private static final int REQUIRED_STABLE_ANALYSES = LandmarkClassificationPolicy.CONSECUTIVE;

    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final AtomicBoolean frameBusy = new AtomicBoolean(false);
    private final LandmarkClassifier classifier = new LandmarkClassifier();
    private final LandmarkClassificationPolicy.ConsecutiveTracker classifierTracker = new LandmarkClassificationPolicy.ConsecutiveTracker();
    private final TtsManager tts = TtsManager.getInstance();
    private final Map<String, Integer> rejectionCounts = new HashMap<>();
    private final Runnable progressReminder = this::announceStillSearching;
    private final Runnable assistanceReminder = this::showAssistanceNeeded;
    private BarcodeScanner barcodeScanner;
    private ProcessCameraProvider cameraProvider;
    private PreviewView previewView;
    private TextView statusView, candidateView, progressBadgeView, qrBadgeView;
    private boolean visualEnabled, cameraBound, announced, resultDelivered, manualHelpShown, destroyed;
    private volatile boolean resourcesReady, classifierReady;
    private long requestedAtMs, lastClassifierAnalysisMs;
    private NbB2QrCodeData qrCodeData;
    private NbB2VisualLandmarkStartProvider startProvider;
    private SensorManager sensorManager;
    private Sensor rotationVector;
    private double rotationYawDeg = Double.NaN;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_visual_landmark_scan);
        requestedAtMs = getIntent().getLongExtra(EXTRA_SCAN_REQUESTED_AT_MS, SystemClock.elapsedRealtime());
        visualEnabled = getIntent().getBooleanExtra(EXTRA_ENABLE_VISUAL, false);
        statusView = findViewById(R.id.text_landmark_scan_status);
        candidateView = findViewById(R.id.text_landmark_scan_candidate);
        progressBadgeView = findViewById(R.id.text_landmark_scan_progress_badge);
        qrBadgeView = findViewById(R.id.text_landmark_scan_qr_badge);
        previewView = findViewById(R.id.landmark_scan_preview);
        sensorManager = (SensorManager) getSystemService(SENSOR_SERVICE);
        rotationVector = sensorManager == null ? null : sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR);
        progressBadgeView.setVisibility(visualEnabled ? View.VISIBLE : View.GONE);
        qrBadgeView.setText("QR code 搜尋中");
        findViewById(R.id.button_landmark_scan_manual).setOnClickListener(view -> requestManualStart());
        findViewById(R.id.button_landmark_scan_retry).setOnClickListener(view -> restartFeedbackClock());
        BarcodeScannerOptions options = new BarcodeScannerOptions.Builder()
                .setBarcodeFormats(Barcode.FORMAT_QR_CODE).build();
        barcodeScanner = BarcodeScanning.getClient(options);
        loadResources();
        tts.acquire(this, status -> announceWhenReady());
    }

    private void loadResources() {
        statusView.setText(R.string.landmark_scan_loading);
        worker.execute(() -> {
            try {
                qrCodeData = new NbB2QrCodeRepository().load(getApplicationContext());
                if (visualEnabled) {
                    classifier.load(getApplicationContext());
                    NbB2VisualLandmarkIndex index = new NbB2VisualLandmarkIndexRepository().load(getApplicationContext());
                    startProvider = new NbB2VisualLandmarkStartProvider(index);
                    classifierReady = true;
                    Log.d("LandmarkCls", "model_loaded " + classifier.modelInfo());
                }
                resourcesReady = true;
                runOnUiThread(this::announceWhenReady);
            } catch (Exception error) {
                runOnUiThread(() -> statusView.setText(getString(R.string.landmark_scan_load_failed, messageOf(error))));
            }
        });
    }

    private void announceWhenReady() {
        if (!resourcesReady || !cameraBound || announced || destroyed) return;
        announced = true;
        statusView.setText("正在找牆上的 QR code。");
        tts.speak("請把手機舉在胸前，站在原地慢慢轉動，正在找牆上的 QR code。",
                android.speech.tts.TextToSpeech.QUEUE_FLUSH, "locator_scan_prompt");
        restartFeedbackClock();
    }

    private void restartFeedbackClock() {
        mainHandler.removeCallbacks(progressReminder);
        mainHandler.removeCallbacks(assistanceReminder);
        if (resultDelivered || destroyed) return;
        manualHelpShown = false;
        findViewById(R.id.button_landmark_scan_manual).setVisibility(View.GONE);
        mainHandler.postDelayed(progressReminder, NbB2QrScanPolicy.PROGRESS_INTERVAL_MS);
        mainHandler.postDelayed(assistanceReminder, NbB2QrScanPolicy.ASSISTANCE_AFTER_MS);
    }

    private void announceStillSearching() {
        if (resultDelivered || destroyed || manualHelpShown) return;
        tts.speak("還沒找到，請繼續慢慢轉動。", android.speech.tts.TextToSpeech.QUEUE_ADD, "locator_scan_wait");
        mainHandler.postDelayed(progressReminder, NbB2QrScanPolicy.PROGRESS_INTERVAL_MS);
    }

    private void showAssistanceNeeded() {
        if (resultDelivered || destroyed) return;
        mainHandler.removeCallbacks(progressReminder);
        manualHelpShown = true;
        statusView.setText("找不到位置，請改用 QR code，或請旁邊的人協助。仍會繼續掃描。");
        findViewById(R.id.button_landmark_scan_manual).setVisibility(View.VISIBLE);
        tts.speak("找不到位置，請改用 QR code，或請旁邊的人協助。", android.speech.tts.TextToSpeech.QUEUE_ADD, "locator_scan_assist");
    }

    private void bindCamera() {
        if (destroyed || resultDelivered || ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) return;
        ListenableFuture<ProcessCameraProvider> future = ProcessCameraProvider.getInstance(this);
        future.addListener(() -> {
            try {
                if (destroyed || resultDelivered) return;
                cameraProvider = future.get();
                cameraProvider.unbindAll();
                Preview preview = new Preview.Builder().build();
                preview.setSurfaceProvider(previewView.getSurfaceProvider());
                ImageAnalysis analysis = new ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build();
                analysis.setAnalyzer(worker, this::analyzeFrame);
                cameraProvider.bindToLifecycle(this, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis);
                cameraBound = true;
                announceWhenReady();
            } catch (Exception error) {
                statusView.setText(getString(R.string.landmark_scan_camera_failed, messageOf(error)));
            }
        }, ContextCompat.getMainExecutor(this));
    }

    private void analyzeFrame(@NonNull ImageProxy imageProxy) {
        if (resultDelivered || !resourcesReady || !frameBusy.compareAndSet(false, true)) { imageProxy.close(); return; }
        if (imageProxy.getImage() == null) { frameBusy.set(false); imageProxy.close(); return; }
        InputImage image = InputImage.fromMediaImage(imageProxy.getImage(), imageProxy.getImageInfo().getRotationDegrees());
        Task<List<Barcode>> task = barcodeScanner.process(image);
        task.addOnSuccessListener(worker, barcodes -> {
            for (Barcode barcode : barcodes) {
                String raw = barcode.getRawValue();
                if (!NbB2QrScanPolicy.hasNbB2Prefix(raw)) continue;
                NbB2QrCode code = qrCodeData == null ? null : qrCodeData.resolvePayload(raw);
                if (code != null) {
                    runOnUiThread(() -> deliverQrStart(code));
                    return;
                }
            }
            classifyIfEnabled(imageProxy);
        }).addOnFailureListener(error -> Log.w(TAG, "qr_analysis_failed", error))
                .addOnCompleteListener(worker, ignored -> { frameBusy.set(false); imageProxy.close(); });
    }

    private void classifyIfEnabled(ImageProxy imageProxy) {
        if (!visualEnabled || !classifierReady || resultDelivered) return;
        long now = SystemClock.elapsedRealtime();
        if (!LandmarkClassificationPolicy.shouldSample(lastClassifierAnalysisMs, now)) return;
        lastClassifierAnalysisMs = now;
        try {
            LandmarkClassifier.Result result = classifier.classifyJpeg(toJpeg(imageProxy));
            runOnUiThread(() -> handleClassifierResult(result));
        } catch (Exception error) {
            Log.w(TAG, "landmark_analysis_failed", error);
        }
    }

    private void handleClassifierResult(LandmarkClassifier.Result result) {
        if (resultDelivered || isFinishing()) return;
        LandmarkClassifier.Candidate candidate = result.first();
        NbB2VisualLandmarkStartProvider.Start start = candidate == null || startProvider == null ? null
                : startProvider.resolve(candidate.label, Double.NaN);
        boolean accepted = candidate != null && start != null && LandmarkClassificationPolicy.frameAccepted(
                candidate.label, candidate.probability, result.margin, start.available);
        int count = classifierTracker.accept(candidate == null ? null : candidate.label, accepted);
        Log.d("LandmarkCls", "top1=" + (candidate == null ? "-" : candidate.label) + " conf="
                + (candidate == null ? 0f : candidate.probability) + " margin=" + result.margin
                + " consecutive=" + count + "/" + REQUIRED_STABLE_ANALYSES + " accepted=" + accepted
                + " inference_ms=" + result.inferenceMs);
        progressBadgeView.setText("視覺地標 " + count + "/" + REQUIRED_STABLE_ANALYSES);
        if (!accepted) { recordRejection("classifier_rejected"); return; }
        if (classifierTracker.confirmed()) deliverLandmarkStart(start);
    }

    private void deliverQrStart(NbB2QrCode code) {
        if (resultDelivered) return;
        resultDelivered = true;
        qrBadgeView.setText("QR code 已確認");
        finishWithResult(new Intent()
                .putExtra(EXTRA_RESULT_TYPE, NbB2LocatorStart.Type.QR.name())
                .putExtra(EXTRA_START_ID, code.destinationId)
                .putExtra(EXTRA_START_X, code.x)
                .putExtra(EXTRA_START_Y, code.y)
                .putExtra(EXTRA_START_YAW, code.yawDeg)
                .putExtra(EXTRA_QR_PAYLOAD, code.payload));
    }

    private void deliverLandmarkStart(NbB2VisualLandmarkStartProvider.Start start) {
        if (resultDelivered || start == null || !start.available) return;
        resultDelivered = true;
        double yaw = start.hasYaw() ? start.yawDeg : NbB2LocatorStart.safeYaw(Double.isFinite(rotationYawDeg) ? rotationYawDeg : null);
        if (!start.hasYaw() && !Double.isFinite(rotationYawDeg)) Log.w(TAG, "landmark_yaw_missing_using_zero landmark=" + start.landmarkId);
        Intent data = new Intent()
                .putExtra(EXTRA_RESULT_TYPE, NbB2LocatorStart.Type.LANDMARK.name())
                .putExtra(EXTRA_START_ID, start.landmarkId)
                .putExtra(EXTRA_START_X, start.x)
                .putExtra(EXTRA_START_Y, start.y)
                .putExtra(EXTRA_START_YAW, yaw);
        finishWithResult(data);
    }

    private void requestManualStart() {
        if (resultDelivered) return;
        resultDelivered = true;
        finishWithResult(new Intent().putExtra(EXTRA_MANUAL_START_REQUESTED, true));
    }

    private void finishWithResult(Intent data) {
        mainHandler.removeCallbacksAndMessages(null);
        unbindCamera();
        setResult(RESULT_OK, data);
        finish();
    }

    private void requestCameraPermission() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) bindCamera();
        else ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.CAMERA}, CAMERA_PERMISSION_REQUEST);
    }

    private void returnToDestinationAfterPermissionDenied() {
        tts.speak("需要相機權限才能定位", android.speech.tts.TextToSpeech.QUEUE_FLUSH, "locator_camera_denied");
        mainHandler.postDelayed(() -> { if (!isFinishing()) finish(); }, 1600L);
    }

    @Override protected void onResume() {
        super.onResume();
        if (sensorManager != null && rotationVector != null) sensorManager.registerListener(this, rotationVector, SensorManager.SENSOR_DELAY_GAME);
        requestCameraPermission();
    }
    @Override protected void onPause() {
        if (sensorManager != null) sensorManager.unregisterListener(this);
        unbindCamera(); super.onPause();
    }
    @Override protected void onDestroy() {
        destroyed = true; mainHandler.removeCallbacksAndMessages(null); unbindCamera();
        if (barcodeScanner != null) barcodeScanner.close(); classifier.close();
        // On a successful result the parent immediately owns the shared TTS engine again.
        // Stopping it here used to cancel the parent's confirmation utterance before its onDone
        // callback could launch A*, leaving the destination screen stuck in "planning".
        if (!resultDelivered) tts.stop();
        tts.release(this); worker.shutdownNow();
        super.onDestroy();
    }

    private void unbindCamera() {
        cameraBound = false;
        if (cameraProvider != null) cameraProvider.unbindAll();
    }

    @Override public void onSensorChanged(SensorEvent event) {
        if (event.sensor.getType() != Sensor.TYPE_ROTATION_VECTOR) return;
        float[] matrix = new float[9]; float[] orientation = new float[3];
        SensorManager.getRotationMatrixFromVector(matrix, event.values);
        SensorManager.getOrientation(matrix, orientation);
        rotationYawDeg = (Math.toDegrees(orientation[0]) + 360d) % 360d;
    }
    @Override public void onAccuracyChanged(Sensor sensor, int accuracy) { }

    @Override public void onBackPressed() { setResult(RESULT_CANCELED); super.onBackPressed(); }
    @Override public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] results) {
        super.onRequestPermissionsResult(requestCode, permissions, results);
        if (requestCode == CAMERA_PERMISSION_REQUEST && results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) bindCamera();
        else if (requestCode == CAMERA_PERMISSION_REQUEST) returnToDestinationAfterPermissionDenied();
    }

    private static byte[] toJpeg(ImageProxy image) {
        int width = image.getWidth(), height = image.getHeight();
        byte[] nv21 = new byte[width * height * 3 / 2];
        copyPlane(image.getPlanes()[0], width, height, nv21, 0);
        copyChroma(image.getPlanes()[2], image.getPlanes()[1], width, height, nv21, width * height);
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        new YuvImage(nv21, ImageFormat.NV21, width, height, null).compressToJpeg(new Rect(0, 0, width, height), 85, output);
        return output.toByteArray();
    }

    private static void copyPlane(ImageProxy.PlaneProxy plane, int width, int height, byte[] output, int offset) {
        ByteBuffer buffer = plane.getBuffer(); int rowStride = plane.getRowStride(), pixelStride = plane.getPixelStride();
        for (int row = 0; row < height; row++) for (int col = 0; col < width; col++)
            output[offset + row * width + col] = buffer.get(row * rowStride + col * pixelStride);
    }
    private static void copyChroma(ImageProxy.PlaneProxy v, ImageProxy.PlaneProxy u, int width, int height, byte[] output, int offset) {
        ByteBuffer vb = v.getBuffer(), ub = u.getBuffer(); int vw = width / 2, vh = height / 2;
        for (int row = 0; row < vh; row++) for (int col = 0; col < vw; col++) {
            int dest = offset + (row * vw + col) * 2;
            output[dest] = vb.get(row * v.getRowStride() + col * v.getPixelStride());
            output[dest + 1] = ub.get(row * u.getRowStride() + col * u.getPixelStride());
        }
    }

    private void recordRejection(String reason) { rejectionCounts.put(reason, rejectionCounts.containsKey(reason) ? rejectionCounts.get(reason) + 1 : 1); }
    private static String messageOf(Exception error) { return error.getMessage() == null ? error.getClass().getSimpleName() : error.getMessage(); }
}
