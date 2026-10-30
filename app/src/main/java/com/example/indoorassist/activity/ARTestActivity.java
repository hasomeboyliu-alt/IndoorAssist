package com.example.indoorassist.activity;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.example.indoorassist.R;
import com.example.indoorassist.location.QrLocation;
import com.example.indoorassist.location.QrLocationResolver;
import com.example.indoorassist.map.MapRepository;
import com.example.indoorassist.map.MapResourcePackage;

public class ARTestActivity extends AppCompatActivity {
    private static final int REQUEST_QR_SCAN = 3001;

    private TextView statusText;
    private boolean scannerLaunched;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_ar_test);

        statusText = findViewById(R.id.text_ar_status);
        View preview = findViewById(R.id.ar_surface_view);
        View backButton = findViewById(R.id.button_ar_back);
        preview.setVisibility(View.GONE);
        backButton.setOnClickListener(view -> finish());
        statusText.setText(R.string.qr_test_ready);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!scannerLaunched) {
            scannerLaunched = true;
            startActivityForResult(new Intent(this, QrScanActivity.class), REQUEST_QR_SCAN);
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQUEST_QR_SCAN) {
            return;
        }

        String scannedValue = data == null ? null : data.getStringExtra(QrScanActivity.EXTRA_QR_VALUE);
        if (resultCode == RESULT_OK && scannedValue != null) {
            showQrLocation(scannedValue);
        } else {
            statusText.setText(R.string.qr_test_failed);
        }
    }

    private void showQrLocation(String scannedValue) {
        try {
            MapResourcePackage resourcePackage = new MapRepository().loadFromAssets(this, "home_test");
            QrLocation location = new QrLocationResolver().resolve(resourcePackage, scannedValue);
            if (location != null) {
                statusText.setText(getString(R.string.qr_test_location, location.getNode().getName()));
                return;
            }
            statusText.setText(R.string.qr_test_unknown);
        } catch (Exception exception) {
            statusText.setText(R.string.map_load_failed);
        }
    }
}
