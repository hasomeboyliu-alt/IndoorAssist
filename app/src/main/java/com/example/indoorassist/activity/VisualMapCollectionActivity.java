package com.example.indoorassist.activity;

import android.Manifest;
import android.content.pm.PackageManager;
import android.media.Image;
import android.opengl.GLSurfaceView;
import android.os.Bundle;
import android.os.Environment;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Display;
import android.view.Surface;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.example.indoorassist.R;
import com.example.indoorassist.ar.ARCameraPreviewRenderer;
import com.example.indoorassist.ar.ArTrackingDisplayFormatter;
import com.example.indoorassist.map.MapData;
import com.example.indoorassist.map.MapNode;
import com.example.indoorassist.map.MapRepository;
import com.example.indoorassist.map.MapResourcePackage;
import com.example.indoorassist.vision.CapturedCameraImage;
import com.example.indoorassist.vision.VisualMapRepository;
import com.example.indoorassist.vision.VisualMapSample;
import com.google.ar.core.ArCoreApk;
import com.google.ar.core.Camera;
import com.google.ar.core.CameraIntrinsics;
import com.google.ar.core.Config;
import com.google.ar.core.Frame;
import com.google.ar.core.Pose;
import com.google.ar.core.Session;
import com.google.ar.core.TrackingState;
import com.google.ar.core.exceptions.CameraNotAvailableException;
import com.google.ar.core.exceptions.NotYetAvailableException;
import com.google.ar.core.exceptions.UnavailableApkTooOldException;
import com.google.ar.core.exceptions.UnavailableArcoreNotInstalledException;
import com.google.ar.core.exceptions.UnavailableDeviceNotCompatibleException;
import com.google.ar.core.exceptions.UnavailableSdkTooOldException;
import com.google.ar.core.exceptions.UnavailableUserDeclinedInstallationException;

import java.io.File;
import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Offline capture tool. It gathers observations only and intentionally performs no localization. */
public class VisualMapCollectionActivity extends AppCompatActivity implements ARCameraPreviewRenderer.FrameCallback {
    private static final int REQUEST_CAMERA = 2004;
    private static final String SAVED_SESSION_ID = "visual_map_session_id";
    private static final long UI_UPDATE_INTERVAL_MS = 150L;

    private GLSurfaceView surfaceView;
    private TextView trackingText;
    private TextView captureStatusText;
    private Spinner referenceSpinner;
    private EditText stationIdInput;
    private EditText referenceIdInput;
    private EditText mapXInput;
    private EditText mapYInput;
    private EditText mapHeadingInput;
    private CheckBox coordinateVerifiedCheck;
    private TextView stationCoverageText;
    private LinearLayout sampleContainer;
    private final List<VisualMapSample> samples = new ArrayList<>();
    private final ExecutorService diskExecutor = Executors.newSingleThreadExecutor();

    private Session session;
    private ARCameraPreviewRenderer renderer;
    private VisualMapRepository repository;
    private String sessionId;
    private boolean installRequested;
    private volatile CaptureRequest pendingCapture;
    private volatile long lastUiUpdateTime;
    private String selectedSampleId;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_visual_map_collection);
        sessionId = savedInstanceState == null ? null : savedInstanceState.getString(SAVED_SESSION_ID);
        repository = new VisualMapRepository(getVisualMapRoot());
        if (sessionId == null) {
            sessionId = repository.createSessionId();
        }
        bindViews();
        configureArPreview();
        loadNb2fReferences();
        loadSamples();
    }

    private void bindViews() {
        surfaceView = findViewById(R.id.visual_map_surface_view);
        trackingText = findViewById(R.id.text_visual_tracking);
        captureStatusText = findViewById(R.id.text_visual_capture_status);
        referenceSpinner = findViewById(R.id.spinner_visual_reference);
        stationIdInput = findViewById(R.id.input_visual_station_id);
        referenceIdInput = findViewById(R.id.input_visual_reference_id);
        mapXInput = findViewById(R.id.input_visual_map_x);
        mapYInput = findViewById(R.id.input_visual_map_y);
        mapHeadingInput = findViewById(R.id.input_visual_map_heading);
        coordinateVerifiedCheck = findViewById(R.id.check_visual_coordinate_verified);
        stationCoverageText = findViewById(R.id.text_visual_station_coverage);
        sampleContainer = findViewById(R.id.container_visual_samples);
        findViewById(R.id.button_visual_capture).setOnClickListener(view -> requestCapture());
        findViewById(R.id.button_visual_verify_station).setOnClickListener(
                view -> verifyExistingStationSamples());
        findViewById(R.id.button_visual_delete).setOnClickListener(view -> deleteSelectedSample());
        findViewById(R.id.button_visual_export).setOnClickListener(view -> exportSession());
        findViewById(R.id.button_visual_back).setOnClickListener(view -> finish());
        referenceSpinner.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            @Override public void onNothingSelected(android.widget.AdapterView<?> parent) { }
            @Override public void onItemSelected(android.widget.AdapterView<?> parent, View view, int position, long id) {
                MapNode node = (MapNode) parent.getItemAtPosition(position);
                stationIdInput.setText(node.getId());
                referenceIdInput.setText(node.getId());
                mapXInput.setText(String.valueOf(node.getX()));
                mapYInput.setText(String.valueOf(node.getY()));
                mapHeadingInput.setText("");
                coordinateVerifiedCheck.setChecked(false);
                captureStatusText.setText(R.string.visual_coordinate_unverified);
                refreshStationCoverage();
            }
        });
        stationIdInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence value, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence value, int start, int before, int count) {
                refreshStationCoverage();
            }
            @Override public void afterTextChanged(Editable value) { }
        });
    }

    private void configureArPreview() {
        renderer = new ARCameraPreviewRenderer(this);
        surfaceView.setPreserveEGLContextOnPause(true);
        surfaceView.setEGLContextClientVersion(2);
        surfaceView.setRenderer(renderer);
        surfaceView.setRenderMode(GLSurfaceView.RENDERMODE_CONTINUOUSLY);
        surfaceView.addOnLayoutChangeListener((view, left, top, right, bottom,
                oldLeft, oldTop, oldRight, oldBottom) -> updateRendererDisplayGeometry());
    }

    private void loadNb2fReferences() {
        try {
            MapResourcePackage resourcePackage = new MapRepository().loadFromAssets(this, "nb2f");
            MapData map = resourcePackage.getMapData();
            ArrayAdapter<MapNode> adapter = new ArrayAdapter<>(this,
                    R.layout.item_visual_spinner, map.getNodes());
            adapter.setDropDownViewResource(R.layout.item_visual_spinner_dropdown);
            referenceSpinner.setAdapter(adapter);
        } catch (Exception exception) {
            captureStatusText.setText(R.string.nb2f_map_load_failed);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!ensureCameraPermission() || !ensureArCoreSession()) {
            return;
        }
        try {
            session.resume();
            renderer.setSession(session);
            updateRendererDisplayGeometry();
            surfaceView.onResume();
        } catch (CameraNotAvailableException exception) {
            showSessionError(exception);
        }
    }

    @Override
    protected void onPause() {
        surfaceView.onPause();
        if (session != null) {
            session.pause();
        }
        super.onPause();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) {
            updateRendererDisplayGeometry();
        }
    }

    private void updateRendererDisplayGeometry() {
        Display display = surfaceView.getDisplay();
        int rotation = display == null ? Surface.ROTATION_0 : display.getRotation();
        renderer.setDisplayGeometry(rotation, surfaceView.getWidth(), surfaceView.getHeight());
    }

    @Override
    protected void onDestroy() {
        pendingCapture = null;
        renderer.setSession(null);
        if (session != null) {
            session.close();
            session = null;
        }
        diskExecutor.shutdown();
        super.onDestroy();
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(SAVED_SESSION_ID, sessionId);
    }

    private boolean ensureCameraPermission() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED) {
            return true;
        }
        ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.CAMERA}, REQUEST_CAMERA);
        return false;
    }

    private boolean ensureArCoreSession() {
        if (session != null) {
            return true;
        }
        try {
            ArCoreApk.InstallStatus installStatus = ArCoreApk.getInstance().requestInstall(this, !installRequested);
            if (installStatus == ArCoreApk.InstallStatus.INSTALL_REQUESTED) {
                installRequested = true;
                trackingText.setText(R.string.arcore_install_requested);
                return false;
            }
            session = new Session(this);
            Config config = new Config(session);
            config.setFocusMode(Config.FocusMode.AUTO);
            session.configure(config);
            return true;
        } catch (UnavailableArcoreNotInstalledException | UnavailableUserDeclinedInstallationException
                 | UnavailableApkTooOldException | UnavailableSdkTooOldException
                 | UnavailableDeviceNotCompatibleException exception) {
            showSessionError(exception);
            return false;
        }
    }

    private void requestCapture() {
        try {
            pendingCapture = readCaptureRequest();
            captureStatusText.setText(R.string.visual_capture_waiting_for_frame);
        } catch (NumberFormatException exception) {
            captureStatusText.setText(R.string.visual_reference_input_invalid);
        }
    }

    private CaptureRequest readCaptureRequest() {
        String stationId = stationIdInput.getText().toString().trim();
        String referenceId = referenceIdInput.getText().toString().trim();
        double mapX = Double.parseDouble(mapXInput.getText().toString().trim());
        double mapY = Double.parseDouble(mapYInput.getText().toString().trim());
        double mapHeading = Double.parseDouble(mapHeadingInput.getText().toString().trim());
        if (stationId.isEmpty() || referenceId.isEmpty() || !Double.isFinite(mapX) || !Double.isFinite(mapY)
                || !Double.isFinite(mapHeading)) {
            throw new NumberFormatException();
        }
        return new CaptureRequest(stationId, referenceId, mapX, mapY, mapHeading,
                coordinateVerifiedCheck.isChecked());
    }

    private void verifyExistingStationSamples() {
        if (!coordinateVerifiedCheck.isChecked()) {
            captureStatusText.setText(R.string.visual_station_verify_requires_checkbox);
            return;
        }
        final CaptureRequest request;
        try {
            request = readCaptureRequest();
        } catch (NumberFormatException exception) {
            captureStatusText.setText(R.string.visual_reference_input_invalid);
            return;
        }
        diskExecutor.execute(() -> {
            try {
                int updated = repository.verifyStationSamples(sessionId, request.stationId,
                        request.referenceId, request.mapX, request.mapY, request.mapHeading);
                List<VisualMapSample> loaded = repository.loadSamples(sessionId);
                runOnUiThread(() -> {
                    samples.clear();
                    samples.addAll(loaded);
                    refreshSampleList();
                    refreshStationCoverage();
                    captureStatusText.setText(getString(R.string.visual_station_verified_existing, updated));
                });
            } catch (Exception exception) {
                runOnUiThread(() -> captureStatusText.setText(getString(R.string.visual_capture_failed,
                        exception.getClass().getSimpleName())));
            }
        });
    }

    @Override
    public void onFrame(Frame frame) {
        Camera camera = frame.getCamera();
        updateTrackingUi(camera);
        CaptureRequest request = pendingCapture;
        if (request == null) {
            return;
        }
        pendingCapture = null;
        if (camera.getTrackingState() != TrackingState.TRACKING) {
            runOnUiThread(() -> captureStatusText.setText(R.string.visual_capture_requires_tracking));
            return;
        }
        captureFrame(frame, camera, request);
    }

    private void updateTrackingUi(Camera camera) {
        long now = System.currentTimeMillis();
        if (now - lastUiUpdateTime < UI_UPDATE_INTERVAL_MS) {
            return;
        }
        lastUiUpdateTime = now;
        TrackingState state = camera.getTrackingState();
        String message = state == TrackingState.TRACKING
                ? getString(R.string.ar_tracking_state, state.name())
                : getString(R.string.ar_tracking_failure,
                state == TrackingState.PAUSED ? camera.getTrackingFailureReason().name() : "STOPPED");
        runOnUiThread(() -> trackingText.setText(message));
    }

    private void captureFrame(Frame frame, Camera camera, CaptureRequest request) {
        try (Image image = frame.acquireCameraImage()) {
            CapturedCameraImage captured = CapturedCameraImage.from(image);
            Pose pose = camera.getPose();
            CameraIntrinsics intrinsics = camera.getImageIntrinsics();
            float[] focalLength = intrinsics.getFocalLength();
            float[] principalPoint = intrinsics.getPrincipalPoint();
            float[] rotation = pose.getRotationQuaternion();
            float[] zAxis = pose.getZAxis();
            String sampleId = UUID.randomUUID().toString();
            VisualMapSample sample = new VisualMapSample(sampleId, "images/" + sampleId + ".jpg",
                    System.currentTimeMillis(), "NB2F", request.referenceId, request.stationId,
                    request.coordinateVerified ? VisualMapSample.STATION_VERIFIED
                            : VisualMapSample.STATION_UNVERIFIED,
                    request.mapX, request.mapY, request.mapHeading, pose.tx(), pose.ty(), pose.tz(),
                    rotation[0], rotation[1], rotation[2], rotation[3],
                    ArTrackingDisplayFormatter.relativeHeadingDegrees(zAxis[0], zAxis[2]),
                    TrackingState.TRACKING.name(), request.coordinateVerified, sessionId, captured.getWidth(),
                    captured.getHeight(), captured.getAverageLuma(), captured.getQuality(),
                    captured.getSharpness(), displayRotationDegrees(), focalLength[0], focalLength[1],
                    principalPoint[0], principalPoint[1], VisualMapSample.CALIBRATION_NOT_CALIBRATED,
                    request.coordinateVerified ? "FIELD_MEASUREMENT" : "UNVERIFIED_INPUT", -1d,
                    sha256(captured.getJpegBytes()));
            saveCapturedSample(sample, captured.getJpegBytes());
        } catch (NotYetAvailableException exception) {
            runOnUiThread(() -> captureStatusText.setText(R.string.visual_capture_frame_unavailable));
        } catch (Exception exception) {
            runOnUiThread(() -> captureStatusText.setText(getString(R.string.visual_capture_failed,
                    exception.getClass().getSimpleName())));
        }
    }

    private void saveCapturedSample(VisualMapSample sample, byte[] jpegBytes) {
        diskExecutor.execute(() -> {
            try {
                List<VisualMapSample> existing = repository.loadSamples(sessionId);
                boolean duplicate = repository.isLikelyDuplicate(sample, existing);
                repository.saveSample(sample, jpegBytes);
                runOnUiThread(() -> {
                    samples.add(sample);
                    refreshSampleList();
                    refreshStationCoverage();
                    captureStatusText.setText(duplicate ? R.string.visual_capture_duplicate_warning
                            : sample.isValidForLocalization() ? R.string.visual_capture_saved_valid
                            : R.string.visual_capture_saved_unverified);
                });
            } catch (Exception exception) {
                runOnUiThread(() -> captureStatusText.setText(getString(R.string.visual_capture_failed,
                        exception.getClass().getSimpleName())));
            }
        });
    }

    private void loadSamples() {
        diskExecutor.execute(() -> {
            try {
                List<VisualMapSample> loaded = repository.loadSamples(sessionId);
                runOnUiThread(() -> {
                    samples.clear();
                    samples.addAll(loaded);
                    refreshSampleList();
                    refreshStationCoverage();
                });
            } catch (Exception exception) {
                runOnUiThread(() -> captureStatusText.setText(getString(R.string.visual_capture_failed,
                        exception.getClass().getSimpleName())));
            }
        });
    }

    private void deleteSelectedSample() {
        if (selectedSampleId == null) {
            captureStatusText.setText(R.string.visual_delete_select_sample);
            return;
        }
        String sampleId = selectedSampleId;
        diskExecutor.execute(() -> {
            try {
                repository.deleteSample(sessionId, sampleId);
                runOnUiThread(() -> {
                    for (int index = 0; index < samples.size(); index++) {
                        if (sampleId.equals(samples.get(index).getSampleId())) {
                            samples.remove(index);
                            break;
                        }
                    }
                    selectedSampleId = null;
                    refreshSampleList();
                    refreshStationCoverage();
                    captureStatusText.setText(R.string.visual_delete_success);
                });
            } catch (Exception exception) {
                runOnUiThread(() -> captureStatusText.setText(getString(R.string.visual_capture_failed,
                        exception.getClass().getSimpleName())));
            }
        });
    }

    private void exportSession() {
        diskExecutor.execute(() -> {
            try {
                File zip = repository.exportSession(sessionId);
                runOnUiThread(() -> captureStatusText.setText(getString(R.string.visual_export_success,
                        zip.getAbsolutePath())));
            } catch (IOException exception) {
                runOnUiThread(() -> captureStatusText.setText(getString(R.string.visual_capture_failed,
                        exception.getClass().getSimpleName())));
            }
        });
    }

    private void refreshSampleList() {
        sampleContainer.removeAllViews();
        for (VisualMapSample sample : samples) {
            TextView row = new TextView(this);
            row.setText(getString(R.string.visual_sample_item, sample.getReferencePointId(),
                    sample.getStationId(), describeSampleStatus(sample)));
            row.setTextColor(getColor(R.color.indoor_text_primary));
            row.setPadding(12, 16, 12, 16);
            row.setMinHeight((int) (48 * getResources().getDisplayMetrics().density));
            row.setClickable(true);
            row.setFocusable(true);
            row.setBackgroundResource(R.drawable.indoor_input_background);
            row.setContentDescription(row.getText());
            row.setOnClickListener(view -> {
                selectedSampleId = sample.getSampleId();
                captureStatusText.setText(getString(R.string.visual_sample_selected,
                        sample.getReferencePointId()));
            });
            sampleContainer.addView(row);
        }
    }

    private File getVisualMapRoot() {
        File pictures = getExternalFilesDir(Environment.DIRECTORY_PICTURES);
        return new File(pictures == null ? getFilesDir() : pictures, "visual_map");
    }

    private void refreshStationCoverage() {
        if (stationCoverageText == null || stationIdInput == null) {
            return;
        }
        String stationId = stationIdInput.getText().toString().trim();
        if (stationId.isEmpty()) {
            stationCoverageText.setText("");
            return;
        }
        VisualMapRepository.StationCoverage coverage = repository.getStationCoverage(stationId, samples);
        stationCoverageText.setText(getString(R.string.visual_station_coverage,
                coverage.getCoveredDirectionCount(), coverage.getStoredSampleCount(),
                coverage.getUsableSampleCount(), describeCoverageGap(coverage)));
        if (coverage.isComplete()) {
            captureStatusText.setText(R.string.visual_station_complete);
        }
    }

    private String describeSampleStatus(VisualMapSample sample) {
        if (sample.isValidForLocalization()) return getString(R.string.visual_sample_usable);
        if (!sample.isCoordinateVerified()
                || !VisualMapSample.STATION_VERIFIED.equals(sample.getStationMeasurementStatus())) {
            return getString(R.string.visual_sample_pending_coordinate);
        }
        if (!VisualMapSample.QUALITY_PASS.equals(sample.getImageQuality())) {
            return getString(R.string.visual_sample_pending_quality, sample.getImageQuality());
        }
        if (!VisualMapSample.TRACKING.equals(sample.getTrackingState())) {
            return getString(R.string.visual_sample_pending_tracking, sample.getTrackingState());
        }
        return getString(R.string.visual_sample_pending);
    }

    private String describeCoverageGap(VisualMapRepository.StationCoverage coverage) {
        if (coverage.getStoredSampleCount() == 0) return getString(R.string.visual_coverage_missing_samples);
        if (coverage.getMeasuredSampleCount() == 0) return getString(R.string.visual_coverage_missing_measurement);
        if (coverage.getQualityPassSampleCount() == 0) return getString(R.string.visual_coverage_missing_quality);
        if (coverage.getUsableSampleCount() == 0) return getString(R.string.visual_coverage_missing_tracking);
        if (coverage.getCoveredDirectionCount() < 8) {
            return getString(R.string.visual_coverage_missing_directions,
                    8 - coverage.getCoveredDirectionCount());
        }
        return getString(R.string.visual_coverage_ready);
    }

    private int displayRotationDegrees() {
        Display display = surfaceView.getDisplay();
        int rotation = display == null ? Surface.ROTATION_0 : display.getRotation();
        return rotation == Surface.ROTATION_90 ? 90 : rotation == Surface.ROTATION_180 ? 180
                : rotation == Surface.ROTATION_270 ? 270 : 0;
    }

    private String sha256(byte[] bytes) throws NoSuchAlgorithmException {
        byte[] hash = MessageDigest.getInstance("SHA-256").digest(bytes);
        StringBuilder builder = new StringBuilder(hash.length * 2);
        for (byte value : hash) {
            builder.append(String.format(java.util.Locale.US, "%02x", value & 0xff));
        }
        return builder.toString();
    }

    @Override
    public void onRendererError(Exception exception) {
        runOnUiThread(() -> showSessionError(exception));
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_CAMERA && grantResults.length > 0
                && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            onResume();
            return;
        }
        Toast.makeText(this, R.string.ar_camera_permission_denied, Toast.LENGTH_LONG).show();
        trackingText.setText(R.string.ar_camera_permission_denied);
    }

    private void showSessionError(Exception exception) {
        renderer.setSession(null);
        if (session != null) {
            session.close();
            session = null;
        }
        trackingText.setText(getString(R.string.arcore_unavailable, exception.getClass().getSimpleName()));
    }

    private static class CaptureRequest {
        private final String stationId;
        private final String referenceId;
        private final double mapX;
        private final double mapY;
        private final double mapHeading;
        private final boolean coordinateVerified;

        private CaptureRequest(String stationId, String referenceId, double mapX, double mapY, double mapHeading,
                boolean coordinateVerified) {
            this.stationId = stationId;
            this.referenceId = referenceId;
            this.mapX = mapX;
            this.mapY = mapY;
            this.mapHeading = mapHeading;
            this.coordinateVerified = coordinateVerified;
        }
    }
}
