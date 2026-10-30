package com.example.indoorassist.activity;

import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.indoorassist.R;
import com.example.indoorassist.map.AStarPathFinder;
import com.example.indoorassist.map.Floor;
import com.example.indoorassist.map.IndoorMap;
import com.example.indoorassist.map.IndoorMapParser;
import com.example.indoorassist.map.MapData;
import com.example.indoorassist.map.MapNode;
import com.example.indoorassist.map.MapRepository;
import com.example.indoorassist.map.MapResourcePackage;
import com.example.indoorassist.map.MapSize;
import com.example.indoorassist.map.PathFinder;
import com.example.indoorassist.map.Route;

import java.util.List;
import java.util.Locale;

public class NavigationActivity extends AppCompatActivity {
    private Floor currentFloor;
    private PathFinder pathFinder;
    private Spinner startSpinner;
    private Spinner destinationSpinner;
    private TextView pathResultText;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_navigation);

        TextView mapSummaryText = findViewById(R.id.text_map_summary);
        TextView resourcePackSummaryText = findViewById(R.id.text_resource_pack_summary);
        startSpinner = findViewById(R.id.spinner_start);
        destinationSpinner = findViewById(R.id.spinner_destination);
        pathResultText = findViewById(R.id.text_path_result);
        Button findPathButton = findViewById(R.id.button_find_path);
        pathFinder = new PathFinder();

        try {
            IndoorMap indoorMap = new IndoorMapParser().parseAsset(this, "indoor_map.json");
            currentFloor = indoorMap.getFirstFloor();
            bindMap(indoorMap, currentFloor, mapSummaryText);
        } catch (Exception exception) {
            Toast.makeText(this, R.string.map_load_failed, Toast.LENGTH_LONG).show();
            pathResultText.setText(R.string.map_load_failed);
            findPathButton.setEnabled(false);
        }

        bindResourcePackSummary(resourcePackSummaryText);

        findPathButton.setOnClickListener(view -> showShortestPath());
    }

    private void bindMap(IndoorMap indoorMap, Floor floor, TextView mapSummaryText) {
        ArrayAdapter<MapNode> adapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_spinner_item,
                floor.getNodes()
        );
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        startSpinner.setAdapter(adapter);
        destinationSpinner.setAdapter(adapter);

        if (floor.getNodes().size() > 1) {
            destinationSpinner.setSelection(1);
        }

        String summary = String.format(
                Locale.TAIWAN,
                "%s - %s，已載入 %d 個地點、%d 條路線。",
                indoorMap.getBuilding(),
                floor.getName(),
                floor.getNodes().size(),
                floor.getEdges().size()
        );
        mapSummaryText.setText(summary);
    }

    private void bindResourcePackSummary(TextView resourcePackSummaryText) {
        try {
            MapResourcePackage resourcePackage = new MapRepository().loadFromAssets(this, "home_test");
            MapData mapData = resourcePackage.getMapData();
            resourcePackSummaryText.setText(formatResourcePackSummary(mapData));
        } catch (Exception exception) {
            resourcePackSummaryText.setText("home_test 地圖資源包載入失敗。");
        }
    }

    private String formatResourcePackSummary(MapData mapData) {
        MapSize mapSize = mapData.getMapSize();
        StringBuilder builder = new StringBuilder();
        builder.append(String.format(
                Locale.TAIWAN,
                "Resource Pack 測試\nMap ID: %s\nMap Size: %.0fm x %.0fm\nNodes: %d\nEdges: %d\n\n",
                mapData.getMapId(),
                mapSize.getWidth(),
                mapSize.getHeight(),
                mapData.getNodes().size(),
                mapData.getEdges().size()
        ));

        for (MapNode node : mapData.getNodes()) {
            builder.append(String.format(
                    Locale.TAIWAN,
                    "%s  %s  (%.1f, %.1f)\n",
                    node.getId(),
                    node.getName(),
                    node.getX(),
                    node.getY()
            ));
        }
        Route testRoute = new AStarPathFinder().findRoute(mapData, "A", "D");
        builder.append("\n\nA* 測試路線 A -> D\n");
        if (testRoute.isEmpty()) {
            builder.append("找不到路線");
        } else {
            builder.append(String.format(Locale.TAIWAN, "距離：約 %.0f 公尺\n", testRoute.getTotalDistance()));
            builder.append(formatRouteNodes(testRoute.getNodes()));
        }
        return builder.toString().trim();
    }

    private void showShortestPath() {
        MapNode startNode = (MapNode) startSpinner.getSelectedItem();
        MapNode destinationNode = (MapNode) destinationSpinner.getSelectedItem();
        if (startNode == null || destinationNode == null || currentFloor == null) {
            pathResultText.setText(R.string.path_result_empty);
            return;
        }

        List<MapNode> path = pathFinder.findShortestPath(
                currentFloor,
                startNode.getId(),
                destinationNode.getId()
        );
        if (path.isEmpty()) {
            pathResultText.setText(R.string.path_not_found);
            return;
        }

        double distance = pathFinder.calculateDistance(currentFloor, path);
        pathResultText.setText(formatPath(path, distance));
    }

    private String formatPath(List<MapNode> path, double distance) {
        StringBuilder builder = new StringBuilder();
        builder.append(String.format(Locale.TAIWAN, "總距離：約 %.0f 公尺\n\n", distance));
        builder.append(formatRouteNodes(path));
        return builder.toString();
    }

    private String formatRouteNodes(List<MapNode> path) {
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < path.size(); i++) {
            if (i > 0) {
                builder.append(" -> ");
            }
            builder.append(path.get(i).getName());
        }
        return builder.toString();
    }
}
