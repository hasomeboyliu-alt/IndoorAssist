package com.example.indoorassist.activity;

import android.Manifest;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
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
import com.google.ar.core.ArCoreApk;
import com.google.ar.core.AugmentedImage;
import com.google.ar.core.AugmentedImageDatabase;
import com.google.ar.core.Camera;
import com.google.ar.core.Config;
import com.google.ar.core.Frame;
import com.google.ar.core.Session;
import com.google.ar.core.TrackingState;
import com.google.ar.core.exceptions.CameraNotAvailableException;
import com.google.ar.core.exceptions.UnavailableApkTooOldException;
import com.google.ar.core.exceptions.UnavailableArcoreNotInstalledException;
import com.google.ar.core.exceptions.UnavailableDeviceNotCompatibleException;
import com.google.ar.core.exceptions.UnavailableSdkTooOldException;
import com.google.ar.core.exceptions.UnavailableUserDeclinedInstallationException;

import java.io.IOException;
import java.io.InputStream;

public class ArMarkerScanActivity extends AppCompatActivity implements ARCameraPreviewRenderer.FrameCallback {
    private static final int REQUEST_CAMERA = 2002;
    private static final float MARKER_WIDTH_METERS = 0.20f;

    private GLSurfaceView surfaceView;
    private TextView statusText;
    private Session session;
    private ARCameraPreviewRenderer renderer;
    private boolean installRequested;
    private boolean scanningStatusShown;
    private String trackedMarkerName;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_ar_test);

        statusText = findViewById(R.id.text_ar_status);
        surfaceView = findViewById(R.id.ar_surface_view);
        View backButton = findViewById(R.id.button_ar_back);
        backButton.setOnClickListener(view -> finish());

        renderer = new ARCameraPreviewRenderer(this);
        surfaceView.setPreserveEGLContextOnPause(true);
        surfaceView.setEGLContextClientVersion(2);
        surfaceView.setRenderer(renderer);
        surfaceView.setRenderMode(GLSurfaceView.RENDERMODE_CONTINUOUSLY);
        surfaceView.addOnLayoutChangeListener((view, left, top, right, bottom,
                oldLeft, oldTop, oldRight, oldBottom) -> updateRendererDisplayGeometry());
        setTitle(R.string.ar_marker_scan_title);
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
            setStatus(getString(R.string.arcore_unavailable, exception.getClass().getSimpleName()));
            session = null;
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
                setStatus(getString(R.string.arcore_install_requested));
                return false;
            }

            session = new Session(this);
            Config config = new Config(session);
            config.setFocusMode(Config.FocusMode.AUTO);
            config.setAugmentedImageDatabase(createMarkerDatabase(session));
            session.configure(config);
            return true;
        } catch (UnavailableArcoreNotInstalledException
                 | UnavailableUserDeclinedInstallationException
                 | UnavailableApkTooOldException
                 | UnavailableSdkTooOldException
                 | UnavailableDeviceNotCompatibleException
                 | IOException exception) {
            setStatus(getString(R.string.arcore_unavailable, exception.getClass().getSimpleName()));
            return false;
        }
    }

    private AugmentedImageDatabase createMarkerDatabase(Session arSession) throws IOException {
        AugmentedImageDatabase database = new AugmentedImageDatabase(arSession);
        addMarkerImage(database, "entrance_marker", "markers/ar_marker_entrance.png");
        addMarkerImage(database, "living_room_marker", "markers/ar_marker_living_room.png");
        return database;
    }

    private void addMarkerImage(AugmentedImageDatabase database, String markerName, String assetPath)
            throws IOException {
        try (InputStream inputStream = getAssets().open(assetPath)) {
            Bitmap bitmap = BitmapFactory.decodeStream(inputStream);
            if (bitmap == null) {
                throw new IOException("Unable to decode marker image: " + assetPath);
            }
            database.addImage(markerName, bitmap, MARKER_WIDTH_METERS);
        }
    }

    private void setStatus(String message) {
        runOnUiThread(() -> statusText.setText(message));
    }

    @Override
    public void onFrame(Frame frame) {
        Camera camera = frame.getCamera();
        if (camera.getTrackingState() != TrackingState.TRACKING) {
            setStatus(getString(R.string.ar_status_paused, camera.getTrackingFailureReason().name()));
            return;
        }

        for (AugmentedImage image : frame.getUpdatedTrackables(AugmentedImage.class)) {
            if (image.getTrackingState() == TrackingState.TRACKING) {
                updateTrackedMarker(image.getName());
                return;
            }
        }
        if (!scanningStatusShown) {
            scanningStatusShown = true;
            setStatus(getString(R.string.ar_marker_scanning));
        }
    }

    private void updateTrackedMarker(String markerName) {
        if (markerName.equals(trackedMarkerName)) {
            return;
        }
        trackedMarkerName = markerName;
        setStatus(getString(R.string.ar_marker_tracking, markerName));
    }

    @Override
    public void onRendererError(Exception exception) {
        setStatus(getString(R.string.arcore_unavailable, exception.getClass().getSimpleName()));
    }

    @Override
    public void onRequestPermissionsResult(
            int requestCode,
            String[] permissions,
            int[] grantResults
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_CAMERA
                && grantResults.length > 0
                && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            onResume();
            return;
        }
        Toast.makeText(this, R.string.ar_camera_permission_denied, Toast.LENGTH_LONG).show();
        setStatus(getString(R.string.ar_camera_permission_denied));
    }
}
