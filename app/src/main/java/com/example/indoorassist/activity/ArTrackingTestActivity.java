package com.example.indoorassist.activity;

import android.Manifest;
import android.content.pm.PackageManager;
import android.opengl.GLSurfaceView;
import android.os.Bundle;
import android.view.Display;
import android.view.Surface;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.example.indoorassist.R;
import com.example.indoorassist.ar.ARCameraPreviewRenderer;
import com.example.indoorassist.ar.ArTrackingDisplayFormatter;
import com.google.ar.core.ArCoreApk;
import com.google.ar.core.Camera;
import com.google.ar.core.Config;
import com.google.ar.core.Frame;
import com.google.ar.core.Pose;
import com.google.ar.core.Session;
import com.google.ar.core.TrackingState;
import com.google.ar.core.exceptions.CameraNotAvailableException;
import com.google.ar.core.exceptions.UnavailableApkTooOldException;
import com.google.ar.core.exceptions.UnavailableArcoreNotInstalledException;
import com.google.ar.core.exceptions.UnavailableDeviceNotCompatibleException;
import com.google.ar.core.exceptions.UnavailableSdkTooOldException;
import com.google.ar.core.exceptions.UnavailableUserDeclinedInstallationException;

/**
 * ARCore relative-motion diagnostic only. It intentionally has no map transform or navigation output.
 */
public class ArTrackingTestActivity extends AppCompatActivity implements ARCameraPreviewRenderer.FrameCallback {
    private static final int REQUEST_CAMERA = 2003;
    private static final long UI_UPDATE_INTERVAL_MS = 100L;

    private GLSurfaceView surfaceView;
    private TextView trackingStateText;
    private TextView poseText;
    private TextView headingText;
    private TextView failureText;
    private Session session;
    private ARCameraPreviewRenderer renderer;
    private boolean installRequested;
    private long lastUiUpdateTime;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_ar_tracking_test);
        surfaceView = findViewById(R.id.ar_tracking_surface_view);
        trackingStateText = findViewById(R.id.text_tracking_state);
        poseText = findViewById(R.id.text_tracking_pose);
        headingText = findViewById(R.id.text_tracking_heading);
        failureText = findViewById(R.id.text_tracking_failure);
        View backButton = findViewById(R.id.button_tracking_back);
        backButton.setOnClickListener(view -> finish());

        renderer = new ARCameraPreviewRenderer(this);
        surfaceView.setPreserveEGLContextOnPause(true);
        surfaceView.setEGLContextClientVersion(2);
        surfaceView.setRenderer(renderer);
        surfaceView.setRenderMode(GLSurfaceView.RENDERMODE_CONTINUOUSLY);
        surfaceView.addOnLayoutChangeListener((view, left, top, right, bottom,
                oldLeft, oldTop, oldRight, oldBottom) -> updateRendererDisplayGeometry());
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
    protected void onDestroy() {
        renderer.setSession(null);
        if (session != null) {
            session.close();
            session = null;
        }
        super.onDestroy();
    }

    private boolean ensureCameraPermission() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED) {
            return true;
        }
        ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.CAMERA}, REQUEST_CAMERA);
        return false;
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

    private boolean ensureArCoreSession() {
        if (session != null) {
            return true;
        }
        try {
            ArCoreApk.InstallStatus installStatus = ArCoreApk.getInstance()
                    .requestInstall(this, !installRequested);
            if (installStatus == ArCoreApk.InstallStatus.INSTALL_REQUESTED) {
                installRequested = true;
                trackingStateText.setText(R.string.arcore_install_requested);
                return false;
            }
            session = new Session(this);
            Config config = new Config(session);
            config.setFocusMode(Config.FocusMode.AUTO);
            session.configure(config);
            return true;
        } catch (UnavailableArcoreNotInstalledException
                 | UnavailableUserDeclinedInstallationException
                 | UnavailableApkTooOldException
                 | UnavailableSdkTooOldException
                 | UnavailableDeviceNotCompatibleException exception) {
            showSessionError(exception);
            return false;
        }
    }

    @Override
    public void onFrame(Frame frame) {
        Camera camera = frame.getCamera();
        long now = System.currentTimeMillis();
        if (now - lastUiUpdateTime < UI_UPDATE_INTERVAL_MS) {
            return;
        }
        lastUiUpdateTime = now;
        TrackingState trackingState = camera.getTrackingState();
        if (trackingState != TrackingState.TRACKING) {
            String reason = trackingState == TrackingState.PAUSED
                    ? camera.getTrackingFailureReason().name() : "STOPPED";
            runOnUiThread(() -> showNonTrackingState(trackingState.name(), reason));
            return;
        }

        Pose pose = camera.getPose();
        float[] zAxis = pose.getZAxis();
        String position = ArTrackingDisplayFormatter.formatPosition(pose.tx(), pose.ty(), pose.tz());
        String heading = ArTrackingDisplayFormatter.formatRelativeHeading(
                ArTrackingDisplayFormatter.relativeHeadingDegrees(zAxis[0], zAxis[2])
        );
        runOnUiThread(() -> {
            trackingStateText.setText(getString(R.string.ar_tracking_state, trackingState.name()));
            poseText.setText(position);
            headingText.setText(heading);
            failureText.setText(R.string.ar_tracking_failure_none);
        });
    }

    @Override
    public void onRendererError(Exception exception) {
        runOnUiThread(() -> showSessionError(exception));
    }

    @Override
    public void onRequestPermissionsResult(
            int requestCode, String[] permissions, int[] grantResults
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_CAMERA
                && grantResults.length > 0
                && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            onResume();
            return;
        }
        Toast.makeText(this, R.string.ar_camera_permission_denied, Toast.LENGTH_LONG).show();
        trackingStateText.setText(R.string.ar_camera_permission_denied);
    }

    private void showNonTrackingState(String state, String reason) {
        trackingStateText.setText(getString(R.string.ar_tracking_state, state));
        poseText.setText(R.string.ar_tracking_pose_unavailable);
        headingText.setText(R.string.ar_tracking_heading_unavailable);
        failureText.setText(getString(R.string.ar_tracking_failure, reason));
    }

    private void showSessionError(Exception exception) {
        renderer.setSession(null);
        if (session != null) {
            session.close();
            session = null;
        }
        trackingStateText.setText(getString(R.string.arcore_unavailable, exception.getClass().getSimpleName()));
        poseText.setText(R.string.ar_tracking_pose_unavailable);
        headingText.setText(R.string.ar_tracking_heading_unavailable);
        failureText.setText(getString(R.string.ar_tracking_failure, exception.getClass().getSimpleName()));
    }
}
