package com.example.indoorassist.activity;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.example.indoorassist.R;
import com.example.indoorassist.speech.TtsManager;
import com.example.indoorassist.speech.VoiceRecognitionGate;
import com.example.indoorassist.vision.VisualLocationAvailability;

import java.util.ArrayList;
import java.util.Locale;

/** The sole formal choice point for a navigation start source. */
public final class LocationMethodActivity extends AppCompatActivity {
    public static final String EXTRA_DESTINATION_NAME = "destination_name";
    public static final String EXTRA_METHOD = "location_method";
    public static final String METHOD_QR = "qr";
    public static final String METHOD_CAMERA = "camera";
    public static final String METHOD_MANUAL = "manual";
    private static final int REQUEST_RECORD_AUDIO = 605;
    private static final long SPEECH_TIMEOUT_MS = 8_000L;

    private final TtsManager tts = TtsManager.getInstance();
    private final VoiceRecognitionGate recognitionGate = new VoiceRecognitionGate();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private SpeechRecognizer recognizer;
    private boolean ttsReady, listening, visualEnabled, repeatedPrompt, destroyed;
    private String promptUtteranceId;
    private long utteranceId;
    private final Runnable speechTimeout = this::onSpeechTimeout;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_location_method);
        String destination = getIntent().getStringExtra(EXTRA_DESTINATION_NAME);
        ((android.widget.TextView) findViewById(R.id.text_location_method_destination)).setText(destination == null ? "" : destination);
        visualEnabled = VisualLocationAvailability.isEnabled(getSharedPreferences("advanced_settings", MODE_PRIVATE)
                .getBoolean("visual_landmark_location", false));
        findViewById(R.id.button_location_method_back).setOnClickListener(view -> finish());
        findViewById(R.id.button_location_method_qr).setOnClickListener(view -> finishWith(METHOD_QR));
        findViewById(R.id.button_location_method_manual).setOnClickListener(view -> finishWith(METHOD_MANUAL));
        View camera = findViewById(R.id.button_location_method_camera);
        camera.setVisibility(visualEnabled ? View.VISIBLE : View.GONE);
        if (visualEnabled) camera.setOnClickListener(view -> finishWith(METHOD_CAMERA));
        configureRecognizer();
        tts.acquire(this, status -> {
            ttsReady = status == TextToSpeech.SUCCESS;
            if (ttsReady) { configureTts(); promptAndListen(); }
        });
    }

    private void configureRecognizer() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) return;
        recognizer = SpeechRecognizer.createSpeechRecognizer(this);
        recognizer.setRecognitionListener(new RecognitionListener() {
            @Override public void onReadyForSpeech(Bundle params) { listening = true; handler.postDelayed(speechTimeout, SPEECH_TIMEOUT_MS); }
            @Override public void onBeginningOfSpeech() { }
            @Override public void onRmsChanged(float rmsdB) { }
            @Override public void onBufferReceived(byte[] buffer) { }
            @Override public void onEndOfSpeech() { listening = false; handler.removeCallbacks(speechTimeout); }
            @Override public void onError(int error) { listening = false; handler.removeCallbacks(speechTimeout); if (recognitionGate.mayStartListening()) replayOrWait(); }
            @Override public void onResults(Bundle results) {
                listening = false; handler.removeCallbacks(speechTimeout);
                if (!recognitionGate.acceptsResult(SystemClock.elapsedRealtime())) return;
                ArrayList<String> values = results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                if (values == null || values.isEmpty()) { replayOrWait(); return; }
                handleVoice(values.get(0));
            }
            @Override public void onPartialResults(Bundle partialResults) { }
            @Override public void onEvent(int eventType, Bundle params) { }
        });
    }

    private String prompt() {
        return visualEnabled ? "請說『掃描 QR』、『掃描周圍』，或『手動選擇起點』。"
                : "請說『掃描 QR』，或『手動選擇起點』。";
    }

    private void promptAndListen() {
        stopListening();
        if (!ttsReady) return;
        promptUtteranceId = "location_method_prompt_" + (++utteranceId);
        if (tts.speak(prompt(), TextToSpeech.QUEUE_FLUSH, promptUtteranceId) != TextToSpeech.SUCCESS) promptUtteranceId = null;
    }

    private void configureTts() {
        tts.setProgressListener(this, new UtteranceProgressListener() {
            @Override public void onStart(String id) { recognitionGate.onTtsStarted(); runOnUiThread(LocationMethodActivity.this::stopListening); }
            @Override public void onDone(String id) {
                recognitionGate.onTtsFinished();
                if (id.equals(promptUtteranceId)) runOnUiThread(LocationMethodActivity.this::startListening);
            }
            @Override public void onError(String id) { recognitionGate.onTtsFinished(); }
        });
    }

    private void startListening() {
        if (destroyed || recognizer == null || listening || !recognitionGate.mayStartListening()) return;
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.RECORD_AUDIO}, REQUEST_RECORD_AUDIO);
            return;
        }
        recognitionGate.onListeningStarted(SystemClock.elapsedRealtime());
        Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.TAIWAN.toLanguageTag());
        recognizer.startListening(intent);
    }

    private void handleVoice(String phrase) {
        String upper = phrase.toUpperCase(Locale.ROOT);
        if (upper.contains("QR")) { finishWith(METHOD_QR); return; }
        if (phrase.contains("手動")) { finishWith(METHOD_MANUAL); return; }
        if (visualEnabled && (phrase.contains("掃描周圍") || phrase.contains("鏡頭"))) { finishWith(METHOD_CAMERA); return; }
        replayOrWait();
    }

    private void onSpeechTimeout() { if (listening) { stopListening(); replayOrWait(); } }
    private void replayOrWait() { if (!repeatedPrompt) { repeatedPrompt = true; promptAndListen(); } }
    private void stopListening() { handler.removeCallbacks(speechTimeout); listening = false; if (recognizer != null) recognizer.cancel(); }

    private void finishWith(String method) {
        stopListening(); tts.stop();
        setResult(Activity.RESULT_OK, new Intent().putExtra(EXTRA_METHOD, method));
        finish();
    }

    @Override public void onRequestPermissionsResult(int request, @NonNull String[] permissions, @NonNull int[] grants) {
        super.onRequestPermissionsResult(request, permissions, grants);
        if (request == REQUEST_RECORD_AUDIO && grants.length > 0 && grants[0] == PackageManager.PERMISSION_GRANTED) startListening();
    }

    @Override protected void onDestroy() {
        destroyed = true; stopListening(); handler.removeCallbacksAndMessages(null);
        if (recognizer != null) recognizer.destroy(); tts.release(this); super.onDestroy();
    }
}
