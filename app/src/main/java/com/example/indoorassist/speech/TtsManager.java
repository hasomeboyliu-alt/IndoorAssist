package com.example.indoorassist.speech;

import android.content.Context;
import android.media.AudioAttributes;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;

import java.util.IdentityHashMap;
import java.util.Locale;
import java.util.Map;

/** Shared lifecycle-safe Text-to-Speech manager for the explicitly invoked voice demo. */
public final class TtsManager {
    private static final TtsManager INSTANCE = new TtsManager();
    private final Map<Object, TextToSpeech.OnInitListener> owners = new IdentityHashMap<>();
    private TextToSpeech textToSpeech;
    private Integer initStatus;
    private Object listenerOwner;
    private int generation;

    private TtsManager() { }

    public static TtsManager getInstance() { return INSTANCE; }

    public void acquire(Context context, TextToSpeech.OnInitListener listener) {
        owners.put(context, listener);
        if (textToSpeech == null) {
            int currentGeneration = ++generation;
            textToSpeech = new TextToSpeech(context.getApplicationContext(),
                    status -> onInitialized(currentGeneration, status));
        } else if (initStatus != null) {
            listener.onInit(initStatus);
        }
    }

    private void onInitialized(int currentGeneration, int status) {
        if (textToSpeech == null || currentGeneration != generation) return;
        if (status == TextToSpeech.SUCCESS) {
            textToSpeech.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build());
            textToSpeech.setSpeechRate(0.9f);
            int result = textToSpeech.setLanguage(Locale.TAIWAN);
            if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                textToSpeech.setLanguage(Locale.TRADITIONAL_CHINESE);
            }
        }
        initStatus = status;
        for (TextToSpeech.OnInitListener listener : new java.util.ArrayList<>(owners.values())) {
            listener.onInit(status);
        }
    }

    public int speak(String text, int queueMode, String utteranceId) {
        return textToSpeech == null || initStatus == null || initStatus != TextToSpeech.SUCCESS
                ? TextToSpeech.ERROR : textToSpeech.speak(text, queueMode, null, utteranceId);
    }

    /** Stops an obsolete prompt or demo instruction before planning a new route. */
    public void stop() {
        if (textToSpeech != null) textToSpeech.stop();
    }

    public void setProgressListener(Object owner, UtteranceProgressListener listener) {
        if (textToSpeech != null && owners.containsKey(owner)) {
            listenerOwner = owner;
            textToSpeech.setOnUtteranceProgressListener(listener);
        }
    }

    public void release(Object owner) {
        owners.remove(owner);
        if (listenerOwner == owner && textToSpeech != null) {
            textToSpeech.setOnUtteranceProgressListener(null);
            listenerOwner = null;
        }
        if (owners.isEmpty() && textToSpeech != null) {
            textToSpeech.stop();
            textToSpeech.shutdown();
            textToSpeech = null;
            initStatus = null;
            generation++;
        }
    }
}
