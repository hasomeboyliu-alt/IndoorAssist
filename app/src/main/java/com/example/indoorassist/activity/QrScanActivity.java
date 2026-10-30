package com.example.indoorassist.activity;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.example.indoorassist.R;
import com.google.android.gms.tasks.Task;
import com.google.mlkit.vision.barcode.common.Barcode;
import com.google.mlkit.vision.codescanner.GmsBarcodeScanner;
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions;
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning;

public class QrScanActivity extends AppCompatActivity {
    public static final String EXTRA_QR_VALUE = "qr_value";
    public static final String EXTRA_ERROR_MESSAGE = "error_message";

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        startQrScan();
    }

    private void startQrScan() {
        GmsBarcodeScannerOptions options = new GmsBarcodeScannerOptions.Builder()
                .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
                .enableAutoZoom()
                .build();
        GmsBarcodeScanner scanner = GmsBarcodeScanning.getClient(this, options);
        Task<Barcode> scanTask = scanner.startScan();
        scanTask.addOnSuccessListener(this::returnQrValue);
        scanTask.addOnCanceledListener(() -> setResultAndFinish(Activity.RESULT_CANCELED, null));
        scanTask.addOnFailureListener(exception ->
                setResultAndFinish(Activity.RESULT_CANCELED, exception.getMessage()));
    }

    private void returnQrValue(Barcode barcode) {
        String rawValue = barcode.getRawValue();
        if (rawValue == null || rawValue.trim().isEmpty()) {
            setResultAndFinish(Activity.RESULT_CANCELED, getString(R.string.qr_scan_empty));
            return;
        }

        Intent result = new Intent();
        result.putExtra(EXTRA_QR_VALUE, rawValue);
        setResult(Activity.RESULT_OK, result);
        finish();
    }

    private void setResultAndFinish(int resultCode, String errorMessage) {
        Intent result = new Intent();
        if (errorMessage != null) {
            result.putExtra(EXTRA_ERROR_MESSAGE, errorMessage);
        }
        setResult(resultCode, result);
        finish();
    }
}
