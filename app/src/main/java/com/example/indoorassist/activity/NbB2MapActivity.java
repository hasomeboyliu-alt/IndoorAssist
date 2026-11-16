package com.example.indoorassist.activity;

import android.os.Bundle;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.example.indoorassist.R;
import com.example.indoorassist.map.NbB2GeometryData;
import com.example.indoorassist.map.NbB2GeometryRepository;
import com.example.indoorassist.map.NbB2MapView;

/** Pure NB B2 visual map preview. It has no location, route, graph, or navigation behavior. */
public final class NbB2MapActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_nb_b2_map);

        NbB2MapView mapView = findViewById(R.id.nb_b2_map_view);
        TextView geometryStatus = findViewById(R.id.text_nb_b2_geometry_status);
        findViewById(R.id.button_nb_b2_zoom_in).setOnClickListener(view -> mapView.zoomIn());
        findViewById(R.id.button_nb_b2_zoom_out).setOnClickListener(view -> mapView.zoomOut());
        findViewById(R.id.button_nb_b2_reset_view).setOnClickListener(view -> mapView.resetViewport());
        findViewById(R.id.button_nb_b2_back).setOnClickListener(view -> finish());

        try {
            NbB2GeometryData data = new NbB2GeometryRepository().loadFromAssets(this);
            geometryStatus.setText(getString(R.string.nb_b2_geometry_loaded,
                    data.getPillars().size(), data.getZones().size()));
            mapView.loadFloorPlan();
        } catch (Exception exception) {
            geometryStatus.setText(R.string.nb_b2_geometry_load_failed);
        }
    }
}
