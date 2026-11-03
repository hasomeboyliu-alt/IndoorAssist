package com.example.indoorassist.activity;

import android.content.Intent;
import android.os.Bundle;
import android.os.Environment;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.example.indoorassist.R;
import com.example.indoorassist.vision.LandmarkObject;
import com.example.indoorassist.vision.LandmarkRepository;

import java.io.File;
import java.util.List;

import org.json.JSONObject;

/** Offline object-library entry point. It does not connect recognition results to navigation. */
public class VisualLandmarkActivity extends AppCompatActivity {
    private LandmarkRepository repository;
    private LinearLayout container;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state); setContentView(R.layout.activity_visual_landmark);
        repository = new LandmarkRepository(new File(getExternalFilesDir(Environment.DIRECTORY_PICTURES), "visual_landmarks"));
        container = findViewById(R.id.container_landmark_objects);
        findViewById(R.id.button_landmark_teach).setOnClickListener(v -> startActivity(new Intent(this, LandmarkTeachingActivity.class)));
        findViewById(R.id.button_landmark_recognize).setOnClickListener(v -> startActivity(new Intent(this, LandmarkRecognitionActivity.class)));
        findViewById(R.id.button_landmark_logs).setOnClickListener(v -> showRecognitionLogs());
        findViewById(R.id.button_landmark_back).setOnClickListener(v -> finish());
    }
    @Override protected void onResume() { super.onResume(); refresh(); }

    private void refresh() {
        container.removeAllViews();
        try {
            List<LandmarkObject> objects = repository.loadObjects();
            for (LandmarkObject object : objects) addRow(object);
        } catch (Exception exception) { addMessage("無法讀取本機物件資料：" + exception.getClass().getSimpleName()); }
    }
    private void addRow(LandmarkObject object) {
        LinearLayout row = new LinearLayout(this); row.setOrientation(LinearLayout.VERTICAL); row.setPadding(12,16,12,16);
        TextView title = new TextView(this); title.setText(object.getObjectName() + " · " + object.getObjectType() + " · " + object.getSamples().size() + " 張"); title.setTextSize(17); row.addView(title);
        LinearLayout actions = new LinearLayout(this); actions.setOrientation(LinearLayout.HORIZONTAL);
        android.widget.Button teach = new android.widget.Button(this); teach.setText(R.string.landmark_teach); teach.setOnClickListener(v -> { Intent i=new Intent(this, LandmarkTeachingActivity.class); i.putExtra("object_id", object.getObjectId()); startActivity(i); }); actions.addView(teach);
        android.widget.Button edit = new android.widget.Button(this); edit.setText(R.string.landmark_edit_name); edit.setOnClickListener(v -> rename(object)); actions.addView(edit);
        android.widget.Button delete = new android.widget.Button(this); delete.setText(R.string.landmark_delete); delete.setOnClickListener(v -> delete(object)); actions.addView(delete);
        row.addView(actions); container.addView(row);
    }
    private void addMessage(String message) { TextView text=new TextView(this); text.setText(message); container.addView(text); }
    private void rename(LandmarkObject object) {
        EditText input = new EditText(this); input.setText(object.getObjectName());
        new AlertDialog.Builder(this).setTitle(R.string.landmark_edit_name).setView(input).setPositiveButton(android.R.string.ok, (d,w) -> {
            String value=input.getText().toString().trim(); if (!value.isEmpty()) try { object.rename(value); repository.saveObject(object); refresh(); } catch (Exception ignored) { }
        }).setNegativeButton(android.R.string.cancel,null).show();
    }
    private void delete(LandmarkObject object) { new AlertDialog.Builder(this).setTitle(R.string.landmark_delete).setMessage(object.getObjectName()).setPositiveButton(android.R.string.ok,(d,w)->{ try {repository.deleteObject(object.getObjectId());refresh();}catch(Exception ignored){} }).setNegativeButton(android.R.string.cancel,null).show(); }

    private void showRecognitionLogs() {
        try {
            List<JSONObject> entries = repository.loadRecognitionLogs(20);
            StringBuilder text = new StringBuilder();
            for (JSONObject entry : entries) {
                text.append(entry.optLong("timestamp")).append(" · ")
                        .append(entry.optString("object_name", entry.optString("object_id", "未知")))
                        .append(" · ").append(entry.optBoolean("accepted") ? "RANSAC 通過" : "未確認")
                        .append('\n');
            }
            new AlertDialog.Builder(this).setTitle(R.string.landmark_recognition_logs)
                    .setMessage(text.length() == 0 ? "尚無本機辨識紀錄" : text.toString())
                    .setPositiveButton(android.R.string.ok, null).show();
        } catch (Exception error) { addMessage("無法讀取辨識紀錄：" + error.getClass().getSimpleName()); }
    }
}
