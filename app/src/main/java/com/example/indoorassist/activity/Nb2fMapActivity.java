package com.example.indoorassist.activity;

import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.example.indoorassist.R;
import com.example.indoorassist.map.AStarPathFinder;
import com.example.indoorassist.map.MapData;
import com.example.indoorassist.map.MapNode;
import com.example.indoorassist.map.MapRepository;
import com.example.indoorassist.map.MapResourcePackage;
import com.example.indoorassist.map.Nb2fMapView;
import com.example.indoorassist.map.Nb2fRouteSafetyReviewer;
import com.example.indoorassist.map.Route;
import com.example.indoorassist.map.RouteSafetyReview;

import java.util.List;
import java.util.Locale;

/** Visual route preview only. It does not establish a user's live location or heading. */
public class Nb2fMapActivity extends AppCompatActivity {
    private final AStarPathFinder pathFinder = new AStarPathFinder();
    private final Nb2fRouteSafetyReviewer safetyReviewer = new Nb2fRouteSafetyReviewer();
    private Nb2fMapView mapView;
    private Spinner startSpinner;
    private Spinner destinationSpinner;
    private TextView routeSummary;
    private MapData mapData;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_nb2f_map);
        mapView = findViewById(R.id.nb2f_map_view);
        startSpinner = findViewById(R.id.spinner_nb2f_start);
        destinationSpinner = findViewById(R.id.spinner_nb2f_destination);
        routeSummary = findViewById(R.id.text_nb2f_route_summary);
        Button showRouteButton = findViewById(R.id.button_nb2f_show_route);
        findViewById(R.id.button_nb2f_reset_view).setOnClickListener(view -> mapView.resetViewport());
        findViewById(R.id.button_nb2f_back).setOnClickListener(view -> finish());
        showRouteButton.setOnClickListener(view -> showSelectedRoute());
        loadMap();
    }

    private void loadMap() {
        try {
            MapResourcePackage resourcePackage = new MapRepository().loadFromAssets(this, "nb2f");
            mapData = resourcePackage.getMapData();
            mapView.loadFloorPlan();
            mapView.setMapData(mapData);
            ArrayAdapter<MapNode> adapter = new ArrayAdapter<>(this,
                    android.R.layout.simple_spinner_item, mapData.getNodes());
            adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
            startSpinner.setAdapter(adapter);
            destinationSpinner.setAdapter(new ArrayAdapter<>(this,
                    android.R.layout.simple_spinner_dropdown_item, mapData.getNodes()));
            selectNode(startSpinner, "elevator_w");
            selectNode(destinationSpinner, "water");
            showSelectedRoute();
        } catch (Exception exception) {
            routeSummary.setText(R.string.nb2f_map_load_failed);
        }
    }

    private void selectNode(Spinner spinner, String nodeId) {
        for (int index = 0; index < spinner.getCount(); index++) {
            MapNode node = (MapNode) spinner.getItemAtPosition(index);
            if (nodeId.equals(node.getId())) {
                spinner.setSelection(index);
                return;
            }
        }
    }

    private void showSelectedRoute() {
        if (mapData == null) {
            return;
        }
        MapNode start = (MapNode) startSpinner.getSelectedItem();
        MapNode destination = (MapNode) destinationSpinner.getSelectedItem();
        if (start == null || destination == null) {
            routeSummary.setText(R.string.path_result_empty);
            return;
        }
        Route route = pathFinder.findRoute(mapData, start.getId(), destination.getId());
        if (route.isEmpty()) {
            mapView.setRoute(null, null, null);
            routeSummary.setText(R.string.path_not_found);
            return;
        }
        mapView.setRoute(route, start.getId(), destination.getId());
        routeSummary.setText(formatRoute(route.getNodes(), route.getTotalDistance()));
    }

    private String formatRoute(List<MapNode> nodes, double distance) {
        StringBuilder builder = new StringBuilder();
        builder.append(String.format(Locale.TAIWAN, "總路線長度：約 %.1f 公尺\n", distance));
        builder.append("經過節點：");
        for (int index = 0; index < nodes.size(); index++) {
            if (index > 0) {
                builder.append(" → ");
            }
            builder.append(nodes.get(index).getName());
        }
        Route route = new Route(nodes, distance);
        RouteSafetyReview routeReview = safetyReviewer.review(route);
        MapNode start = nodes.get(0);
        MapNode destination = nodes.get(nodes.size() - 1);
        RouteSafetyReview directReview = safetyReviewer.reviewDirectCandidate(start, destination);
        double directDistance = Math.hypot(destination.getX() - start.getX(), destination.getY() - start.getY());
        builder.append(String.format(Locale.TAIWAN,
                "\n\n目前圖網最小障礙淨距：%.2f 公尺（%s）",
                routeReview.getMinimumClearanceMeters(), routeReview.getNearestObstacle()));
        if (isDefaultNorthCorridorRoute(nodes)) {
            builder.append("\n主線：沿北側牆面與柱列之間通道直行，最後轉向飲水機。");
            builder.append(String.format(Locale.TAIWAN,
                    "\n相較保留的南側備援路網縮短約 %.1f 公尺。", 92.507 - distance));
        } else {
            builder.append(String.format(Locale.TAIWAN,
                    "\n兩點直線距離：%.1f 公尺；最小淨距 %.2f 公尺（%s）。",
                    directDistance, directReview.getMinimumClearanceMeters(), directReview.getNearestObstacle()));
        }
        builder.append("\n").append(getString(R.string.nb2f_route_data_notice));
        return builder.toString();
    }

    private boolean isDefaultNorthCorridorRoute(List<MapNode> nodes) {
        return nodes.size() == 5
                && "elevator_w".equals(nodes.get(0).getId())
                && "north_corridor_w".equals(nodes.get(1).getId())
                && "north_corridor_mid".equals(nodes.get(2).getId())
                && "north_corridor_e".equals(nodes.get(3).getId())
                && "water".equals(nodes.get(4).getId());
    }
}
