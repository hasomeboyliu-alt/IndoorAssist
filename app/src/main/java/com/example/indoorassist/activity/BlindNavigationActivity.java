package com.example.indoorassist.activity;

import android.Manifest;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.example.indoorassist.R;
import com.example.indoorassist.map.MapData;
import com.example.indoorassist.map.MapNode;
import com.example.indoorassist.map.MapRepository;
import com.example.indoorassist.map.MapResourcePackage;
import com.example.indoorassist.speech.TtsManager;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.Locale;

public class BlindNavigationActivity extends AppCompatActivity {
    private static final int REQUEST_RECORD_AUDIO = 1001;
    private static final int SPEECH_MODE_DESTINATION = 1;
    private static final int SPEECH_MODE_CONFIRMATION = 2;
    private static final String PROMPT_UTTERANCE_ID = "blind_navigation_prompt";
    private static final String AR_SCAN_UTTERANCE_ID = "open_ar_scan";

    private final Handler handler = new Handler(Looper.getMainLooper());
    private MapResourcePackage mapResourcePackage;
    private MapData currentMap;
    private Map<String, String> destinationAliases;
    private MapNode selectedDestination;
    private SpeechRecognizer speechRecognizer;
    private final TtsManager ttsManager = TtsManager.getInstance();
    private TextView arStatusText;
    private int pendingSpeechMode = SPEECH_MODE_DESTINATION;
    private String pendingRecognizerPrompt;
    private boolean ttsReady;
    private boolean listenAfterCurrentSpeech;
    private boolean listening;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_blind_navigation);

        arStatusText = findViewById(R.id.text_ar_status);
        View bottomBackButton = findViewById(R.id.button_bottom_back);
        View openMapWebButton = findViewById(R.id.button_open_map_web);

        bottomBackButton.setOnClickListener(view -> finish());
        openMapWebButton.setOnClickListener(view -> openMapWebsite());

        loadMapResourcePackage();
        configureDestinationAliases();
        configureSpeechRecognizer();
        ttsManager.acquire(this, status -> {
            ttsReady = status == TextToSpeech.SUCCESS;
            if (ttsReady) {
                configureTextToSpeech();
                beginDestinationVoiceFlow();
            } else {
                arStatusText.setText(R.string.voice_recognizer_unavailable);
            }
        });
    }

    private void openMapWebsite() {
        Uri mapUri = Uri.parse(getString(R.string.map_website_url));
        Intent intent = new Intent(Intent.ACTION_VIEW, mapUri);
        try {
            startActivity(intent);
        } catch (ActivityNotFoundException exception) {
            Toast.makeText(this, R.string.browser_open_failed, Toast.LENGTH_LONG).show();
        }
    }

    private void loadMapResourcePackage() {
        try {
            mapResourcePackage = new MapRepository().loadFromAssets(this, "home_test");
            currentMap = mapResourcePackage.getMapData();
        } catch (Exception exception) {
            arStatusText.setText(R.string.map_load_failed);
        }
    }

    private void handleSpeechResult(String spokenText) {
        if (pendingSpeechMode == SPEECH_MODE_DESTINATION) {
            handleDestinationSpeech(spokenText);
        } else {
            handleConfirmationSpeech(spokenText);
        }
    }

    private void handleDestinationSpeech(String spokenText) {
        MapNode destination = findDestination(spokenText);
        if (destination == null) {
            speakThenListen(
                    getString(R.string.voice_destination_not_found),
                    getString(R.string.voice_listening_destination),
                    SPEECH_MODE_DESTINATION
            );
            return;
        }

        selectedDestination = destination;
        speakThenListen(
                getString(R.string.voice_prompt_confirm, destination.getName()),
                getString(R.string.voice_listening_confirmation),
                SPEECH_MODE_CONFIRMATION
        );
    }

    private void handleConfirmationSpeech(String spokenText) {
        if (spokenText.contains("開始")) {
            openArMarkerScannerAfterAnnouncement();
            return;
        }

        speakThenListen(
                getString(R.string.voice_confirmation_not_understood),
                getString(R.string.voice_listening_confirmation),
                SPEECH_MODE_CONFIRMATION
        );
    }

    private void openArMarkerScannerAfterAnnouncement() {
        if (selectedDestination == null) {
            return;
        }

        String message = getString(R.string.voice_opening_ar_scanner, selectedDestination.getName());
        arStatusText.setText(message);
        if (ttsReady) {
            int result = ttsManager.speak(
                    message,
                    TextToSpeech.QUEUE_FLUSH,
                    AR_SCAN_UTTERANCE_ID
            );
            if (result == TextToSpeech.SUCCESS) {
                return;
            }
        }
        openArMarkerScanner();
    }

    private void openArMarkerScanner() {
        if (isFinishing()) {
            return;
        }
        startActivity(new Intent(this, ArMarkerScanActivity.class));
    }

    private MapNode findDestination(String spokenText) {
        if (currentMap == null) {
            return null;
        }

        String normalizedSpeech = normalize(spokenText);
        MapNode aliasMatch = findNodeById(findAliasNodeId(normalizedSpeech));
        if (aliasMatch != null) {
            return aliasMatch;
        }

        for (MapNode node : currentMap.getNodes()) {
            if (normalizedSpeech.contains(normalize(node.getName()))
                    || normalizedSpeech.contains(normalize(node.getId()))) {
                return node;
            }
        }
        return null;
    }

    private void configureDestinationAliases() {
        destinationAliases = new HashMap<>();
        destinationAliases.put(normalize("入口"), "A");
        destinationAliases.put(normalize("大門"), "A");
        destinationAliases.put(normalize("走道"), "B");
        destinationAliases.put(normalize("客廳"), "C");
        destinationAliases.put(normalize("客廳中央"), "C");
        destinationAliases.put(normalize("目的地"), "D");
    }

    private String findAliasNodeId(String normalizedSpeech) {
        if (destinationAliases == null) {
            return null;
        }

        for (Map.Entry<String, String> alias : destinationAliases.entrySet()) {
            if (normalizedSpeech.contains(alias.getKey())) {
                return alias.getValue();
            }
        }
        return null;
    }

    private MapNode findNodeById(String nodeId) {
        if (currentMap == null || nodeId == null) {
            return null;
        }
        return currentMap.getNodeById(nodeId);
    }

    private String normalize(String value) {
        return value
                .replace(" ", "")
                .replace("_", "")
                .toLowerCase(Locale.TAIWAN);
    }

    private void restartCurrentListeningStep() {
        if (pendingSpeechMode == SPEECH_MODE_CONFIRMATION && selectedDestination != null) {
            speakThenListen(
                    getString(R.string.voice_confirmation_not_understood),
                    getString(R.string.voice_listening_confirmation),
                    SPEECH_MODE_CONFIRMATION
            );
        } else {
            speakThenListen(
                    getString(R.string.voice_prompt_destination),
                    getString(R.string.voice_listening_destination),
                    SPEECH_MODE_DESTINATION
            );
        }
    }

    private void beginDestinationVoiceFlow() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
            arStatusText.setText(R.string.voice_permission_denied);
            ActivityCompat.requestPermissions(
                    this,
                    new String[]{Manifest.permission.RECORD_AUDIO},
                    REQUEST_RECORD_AUDIO
            );
            return;
        }

        speakThenListen(
                getString(R.string.voice_prompt_destination),
                getString(R.string.voice_listening_destination),
                SPEECH_MODE_DESTINATION
        );
    }

    private void speakThenListen(String speechText, String recognizerPrompt, int speechMode) {
        pendingSpeechMode = speechMode;
        pendingRecognizerPrompt = recognizerPrompt;
        arStatusText.setText(speechText);
        listenAfterCurrentSpeech = true;
        if (!speak(speechText)) {
            handler.postDelayed(this::startSpeechRecognitionWithPermission, 1200);
        }
    }

    private boolean speak(String text) {
        if (!listenAfterCurrentSpeech) {
            handler.removeCallbacks(this::startSpeechRecognitionWithPermission);
        }
        if (ttsReady) {
            int result = ttsManager.speak(text, TextToSpeech.QUEUE_FLUSH, PROMPT_UTTERANCE_ID);
            return result == TextToSpeech.SUCCESS;
        }
        return false;
    }

    private void configureTextToSpeech() {
        ttsManager.setProgressListener(this, new UtteranceProgressListener() {
            @Override
            public void onStart(String utteranceId) {
                // No UI work needed when playback starts.
            }

            @Override
            public void onDone(String utteranceId) {
                if (AR_SCAN_UTTERANCE_ID.equals(utteranceId)) {
                    handler.post(BlindNavigationActivity.this::openArMarkerScanner);
                    return;
                }
                if (PROMPT_UTTERANCE_ID.equals(utteranceId) && listenAfterCurrentSpeech) {
                    listenAfterCurrentSpeech = false;
                    handler.postDelayed(
                            BlindNavigationActivity.this::startSpeechRecognitionWithPermission,
                            1200
                    );
                }
            }

            @Override
            public void onError(String utteranceId) {
                if (AR_SCAN_UTTERANCE_ID.equals(utteranceId)) {
                    handler.post(BlindNavigationActivity.this::openArMarkerScanner);
                    return;
                }
                if (PROMPT_UTTERANCE_ID.equals(utteranceId) && listenAfterCurrentSpeech) {
                    listenAfterCurrentSpeech = false;
                    handler.post(BlindNavigationActivity.this::startSpeechRecognitionWithPermission);
                }
            }
        });
    }

    private void configureSpeechRecognizer() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            arStatusText.setText(R.string.voice_recognizer_unavailable);
            return;
        }

        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this);
        speechRecognizer.setRecognitionListener(new RecognitionListener() {
            @Override
            public void onReadyForSpeech(Bundle params) {
                listening = true;
                arStatusText.setText(pendingRecognizerPrompt);
            }

            @Override
            public void onBeginningOfSpeech() {
                // Status already tells the user what to say.
            }

            @Override
            public void onRmsChanged(float rmsdB) {
                // No visual meter needed for blind-first MVP.
            }

            @Override
            public void onBufferReceived(byte[] buffer) {
                // Streaming audio buffer is not needed here.
            }

            @Override
            public void onEndOfSpeech() {
                listening = false;
            }

            @Override
            public void onError(int error) {
                listening = false;
                restartCurrentListeningStep();
            }

            @Override
            public void onResults(Bundle results) {
                listening = false;
                ArrayList<String> matches = results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                if (matches == null || matches.isEmpty()) {
                    restartCurrentListeningStep();
                    return;
                }
                handleSpeechResult(matches.get(0));
            }

            @Override
            public void onPartialResults(Bundle partialResults) {
                // Final result is enough for this first speech-flow version.
            }

            @Override
            public void onEvent(int eventType, Bundle params) {
                // No custom recognition events are used.
            }
        });
    }

    private void startSpeechRecognitionWithPermission() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                == PackageManager.PERMISSION_GRANTED) {
            startSpeechRecognition();
            return;
        }

        beginDestinationVoiceFlow();
    }

    private void startSpeechRecognition() {
        if (speechRecognizer == null) {
            arStatusText.setText(R.string.voice_recognizer_unavailable);
            Toast.makeText(this, R.string.voice_recognizer_unavailable, Toast.LENGTH_LONG).show();
            return;
        }
        if (listening) {
            return;
        }

        Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.TAIWAN.toLanguageTag());
        intent.putExtra(RecognizerIntent.EXTRA_PROMPT, pendingRecognizerPrompt);
        intent.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false);
        arStatusText.setText(pendingRecognizerPrompt);
        speechRecognizer.startListening(intent);
    }

    @Override
    public void onRequestPermissionsResult(
            int requestCode,
            String[] permissions,
            int[] grantResults
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode != REQUEST_RECORD_AUDIO) {
            return;
        }

        if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            beginDestinationVoiceFlow();
        } else {
            arStatusText.setText(R.string.voice_permission_denied);
            speak(getString(R.string.voice_permission_denied));
        }
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        if (speechRecognizer != null) {
            speechRecognizer.cancel();
            speechRecognizer.destroy();
            speechRecognizer = null;
        }
        ttsManager.release(this);
        super.onDestroy();
    }
}
