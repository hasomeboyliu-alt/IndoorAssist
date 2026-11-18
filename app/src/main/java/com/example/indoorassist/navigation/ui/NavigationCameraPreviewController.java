package com.example.indoorassist.navigation.ui;

import android.util.Log;

import androidx.annotation.NonNull;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.Preview;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.LifecycleOwner;

import com.google.common.util.concurrent.ListenableFuture;

/**
 * Lifecycle-bound, preview-only CameraX surface for the manual navigation screen.
 * It deliberately binds no ImageAnalysis or ARCore use case.
 */
public final class NavigationCameraPreviewController {
    private static final String TAG = "NavCameraPreview";

    public interface Listener {
        void onCameraPreviewReady();
        void onCameraPreviewUnavailable(@NonNull String reason);
    }

    private final LifecycleOwner lifecycleOwner;
    private final PreviewView previewView;
    private ProcessCameraProvider provider;
    private boolean requested;

    public NavigationCameraPreviewController(LifecycleOwner lifecycleOwner, PreviewView previewView) {
        this.lifecycleOwner = lifecycleOwner;
        this.previewView = previewView;
    }

    public void start(Listener listener) {
        requested = true;
        ListenableFuture<ProcessCameraProvider> future = ProcessCameraProvider.getInstance(previewView.getContext());
        future.addListener(() -> {
            if (!requested) return;
            try {
                provider = future.get();
                provider.unbindAll();
                Preview preview = new Preview.Builder().build();
                preview.setSurfaceProvider(previewView.getSurfaceProvider());
                provider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview);
                if (!requested) {
                    provider.unbindAll();
                    return;
                }
                Log.i(TAG, "preview_bound");
                listener.onCameraPreviewReady();
            } catch (Exception error) {
                Log.w(TAG, "preview_unavailable", error);
                listener.onCameraPreviewUnavailable(error.getClass().getSimpleName() + ": "
                        + (error.getMessage() == null ? "" : error.getMessage()));
            }
        }, ContextCompat.getMainExecutor(previewView.getContext()));
    }

    public void stop() {
        requested = false;
        if (provider != null) {
            provider.unbindAll();
            Log.i(TAG, "preview_unbound");
        }
    }
}
