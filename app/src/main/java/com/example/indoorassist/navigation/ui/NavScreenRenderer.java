package com.example.indoorassist.navigation.ui;

import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.View;
import android.view.accessibility.AccessibilityManager;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import com.example.indoorassist.R;
import com.example.indoorassist.speech.TtsManager;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.progressindicator.LinearProgressIndicator;

/** Renders one state into the shared accessible navigation-template layout. */
public final class NavScreenRenderer {
    public interface ActionListener {
        void onPrimary(NavScreenModel model);
        void onSecondary(NavScreenModel model);
    }

    private final View root;
    private final TtsManager tts;
    private final NavHaptics haptics;
    private final TextView title, badge, instructionMain, instructionSub, distanceHint, segment, remaining, caption;
    private final ImageView icon;
    private final View instructionZone, progressZone;
    private final LinearProgressIndicator progress;
    private final MaterialButton primary, secondary;
    private NavScreenModel current;
    private ActionListener actionListener;

    public NavScreenRenderer(View root, TtsManager tts, NavHaptics haptics) {
        this.root = root;
        this.tts = tts;
        this.haptics = haptics;
        title = root.findViewById(R.id.tvNavTitle);
        badge = root.findViewById(R.id.tvTrackingBadge);
        icon = root.findViewById(R.id.ivInstructionIcon);
        instructionZone = root.findViewById(R.id.navInstructionZone);
        instructionMain = root.findViewById(R.id.tvInstructionMain);
        instructionSub = root.findViewById(R.id.tvInstructionSub);
        distanceHint = root.findViewById(R.id.tvDistanceHint);
        progressZone = root.findViewById(R.id.navProgressZone);
        segment = root.findViewById(R.id.tvSegment);
        remaining = root.findViewById(R.id.tvRemaining);
        progress = root.findViewById(R.id.progressRoute);
        caption = root.findViewById(R.id.tvTtsCaption);
        primary = root.findViewById(R.id.btnNavPrimary);
        secondary = root.findViewById(R.id.btnNavSecondary);
        // With TalkBack, its standard double tap is delivered as a click. Without TalkBack we
        // deliberately reserve repeat for a physical double tap, so a single touch does not talk.
        instructionZone.setOnClickListener(view -> {
            if (isTouchExplorationEnabled()) repeat();
        });
        GestureDetector detector = new GestureDetector(root.getContext(), new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onDoubleTap(MotionEvent event) { repeat(); return true; }
        });
        instructionZone.setOnTouchListener((view, event) -> {
            return isTouchExplorationEnabled() ? false : detector.onTouchEvent(event);
        });
        primary.setOnClickListener(view -> { if (actionListener != null && current != null) actionListener.onPrimary(current); });
        secondary.setOnClickListener(view -> { if (actionListener != null && current != null) actionListener.onSecondary(current); });
    }

    public void setActionListener(ActionListener listener) { actionListener = listener; }

    public void render(NavScreenModel model) {
        current = model;
        title.setText(model.title);
        badge.setText(model.trackingBadge);
        instructionMain.setText(model.instructionMain);
        setOptionalText(instructionSub, model.instructionSub);
        setOptionalText(distanceHint, model.distanceHint);
        caption.setText(model.ttsText == null ? "" : model.ttsText);
        instructionZone.setContentDescription(root.getContext().getString(R.string.nav_instruction_description,
                model.ttsText == null ? "" : model.ttsText));
        icon.setImageResource(iconFor(model.icon));
        tintForState(model);
        primary.setText(actionText(model.primaryAction));
        secondary.setText(actionText(model.secondaryAction));
        if (model.showsProgress()) {
            progressZone.setVisibility(View.VISIBLE);
            setOptionalText(segment, model.segment);
            setOptionalText(remaining, model.remaining);
            progress.setProgressCompat(model.progressPercent == null ? 0 : model.progressPercent, false);
        } else progressZone.setVisibility(View.GONE);
        tts.stop();
        if (model.ttsText != null && !model.ttsText.isEmpty()) {
            tts.speak(model.ttsText, android.speech.tts.TextToSpeech.QUEUE_FLUSH,
                    "nav_template_" + System.nanoTime());
        }
        haptics.play(model.haptic);
    }

    public void repeat() {
        if (current == null || current.ttsText == null || current.ttsText.isEmpty()) return;
        tts.stop();
        tts.speak(current.ttsText, android.speech.tts.TextToSpeech.QUEUE_FLUSH,
                "nav_template_repeat_" + System.nanoTime());
    }

    private void tintForState(NavScreenModel model) {
        int fill, stroke, iconColor, primaryColor, primaryText;
        if (model.state == NavUiState.TURN_AHEAD) {
            fill = color(R.color.nav_turn); stroke = color(R.color.nav_turn); iconColor = color(R.color.nav_primary_btn_text);
            primaryColor = color(R.color.nav_primary_btn); primaryText = color(R.color.nav_primary_btn_text);
        } else if (model.state == NavUiState.TRACKING_LOST) {
            fill = color(R.color.nav_warn_bg); stroke = color(R.color.nav_warn); iconColor = color(R.color.nav_warn);
            primaryColor = color(R.color.nav_warn); primaryText = color(R.color.nav_primary_btn_text);
        } else {
            fill = color(R.color.nav_teal); stroke = color(R.color.nav_card_border); iconColor = Color.WHITE;
            primaryColor = color(R.color.nav_primary_btn); primaryText = color(R.color.nav_primary_btn_text);
        }
        instructionZone.setBackground(rounded(fill, stroke));
        icon.setImageTintList(ColorStateList.valueOf(iconColor));
        int instructionText = model.state == NavUiState.TURN_AHEAD ? color(R.color.nav_primary_btn_text) : Color.WHITE;
        instructionMain.setTextColor(instructionText);
        instructionSub.setTextColor(instructionText);
        distanceHint.setTextColor(instructionText);
        primary.setBackgroundTintList(ColorStateList.valueOf(primaryColor));
        primary.setTextColor(primaryText);
        badge.setBackground(rounded(fill, fill));
    }

    private int iconFor(NavScreenModel.Icon value) {
        if (value == null) return R.drawable.ic_nav_straight;
        switch (value) {
            case LOCATE: return R.drawable.ic_nav_locate;
            case TURN_LEFT: return R.drawable.ic_nav_turn_left;
            case TURN_RIGHT: return R.drawable.ic_nav_turn_right;
            case WARNING: return R.drawable.ic_nav_warning;
            case ARRIVED: return R.drawable.ic_nav_arrived;
            case STRAIGHT:
            default: return R.drawable.ic_nav_straight;
        }
    }

    private String actionText(NavScreenModel.Action action) {
        if (action == null) return "";
        switch (action) {
            case START_NAVIGATION: return root.getContext().getString(R.string.nav_action_start);
            case REPEAT: return root.getContext().getString(R.string.nav_action_repeat);
            case RELOCATE: return root.getContext().getString(R.string.nav_action_relocate);
            case END_NAVIGATION: return root.getContext().getString(R.string.nav_action_end);
            case CALL_ASSISTANCE: return root.getContext().getString(R.string.nav_action_assistance);
            case NEW_DESTINATION: return root.getContext().getString(R.string.nav_action_new_destination);
            case RETURN_HOME: return root.getContext().getString(R.string.nav_action_home);
            default: return "";
        }
    }

    private void setOptionalText(TextView view, String value) {
        if (value == null || value.isEmpty()) view.setVisibility(View.GONE);
        else { view.setText(value); view.setVisibility(View.VISIBLE); }
    }
    private GradientDrawable rounded(int fill, int stroke) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(fill); drawable.setCornerRadius(28f * root.getResources().getDisplayMetrics().density);
        drawable.setStroke((int) root.getResources().getDisplayMetrics().density, stroke);
        return drawable;
    }
    private int color(int id) { return ContextCompat.getColor(root.getContext(), id); }
    private boolean isTouchExplorationEnabled() {
        AccessibilityManager manager = (AccessibilityManager) root.getContext()
                .getSystemService(android.content.Context.ACCESSIBILITY_SERVICE);
        return manager != null && manager.isTouchExplorationEnabled();
    }
}
