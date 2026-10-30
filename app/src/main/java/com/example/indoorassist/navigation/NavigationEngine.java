package com.example.indoorassist.navigation;

import com.example.indoorassist.map.MapNode;
import com.example.indoorassist.map.Route;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public class NavigationEngine {
    private final double straightToleranceDegrees;

    public NavigationEngine() {
        this(15.0);
    }

    public NavigationEngine(double straightToleranceDegrees) {
        if (!Double.isFinite(straightToleranceDegrees) || straightToleranceDegrees < 0
                || straightToleranceDegrees >= 90) {
            throw new IllegalArgumentException("Straight tolerance must be between 0 and 90 degrees.");
        }
        this.straightToleranceDegrees = straightToleranceDegrees;
    }

    public List<NavigationInstruction> createInstructions(Route route) {
        if (route == null || route.isEmpty()) {
            return Collections.emptyList();
        }
        List<MapNode> nodes = route.getNodes();
        List<Double> distances = route.getSegmentDistances();
        if (nodes.size() > 1 && distances.size() != nodes.size() - 1) {
            return Collections.emptyList();
        }
        for (int index = 0; index < nodes.size(); index++) {
            if (nodes.get(index) == null || !Double.isFinite(nodes.get(index).getX())
                    || !Double.isFinite(nodes.get(index).getY())) {
                return Collections.emptyList();
            }
            if (index > 0 && (!Double.isFinite(distances.get(index - 1))
                    || distances.get(index - 1) < 0
                    || Math.hypot(nodes.get(index).getX() - nodes.get(index - 1).getX(),
                    nodes.get(index).getY() - nodes.get(index - 1).getY()) < 1e-9)) {
                return Collections.emptyList();
            }
        }

        List<NavigationInstruction> instructions = new ArrayList<>();
        MapNode start = nodes.get(0);
        instructions.add(new NavigationInstruction(NavigationInstruction.Type.START, null,
                start.getId(), 0, "路線預覽開始；此功能不會追蹤即時位置，請勿依此獨自行走。"));
        for (int index = 0; index < nodes.size() - 1; index++) {
            MapNode from = nodes.get(index);
            MapNode to = nodes.get(index + 1);
            double distance = distances.get(index);
            NavigationInstruction.Type type = index == 0 ? NavigationInstruction.Type.STRAIGHT
                    : direction(nodes.get(index - 1), from, to);
            String directionText = index == 0 ? "首段，起始朝向未確認"
                    : directionText(type);
            String message = String.format(Locale.TAIWAN, "%s：%s至%s，約%.1f公尺。",
                    directionText, from.getName(), to.getName(), distance);
            instructions.add(new NavigationInstruction(type, from.getId(), to.getId(), distance, message));
        }
        MapNode destination = nodes.get(nodes.size() - 1);
        instructions.add(new NavigationInstruction(NavigationInstruction.Type.ARRIVED, null,
                destination.getId(), 0, "路線終點：" + destination.getName() + "；尚未確認抵達。"));
        return Collections.unmodifiableList(instructions);
    }

    private NavigationInstruction.Type direction(MapNode previous, MapNode current, MapNode next) {
        double firstX = current.getX() - previous.getX();
        double firstY = current.getY() - previous.getY();
        double secondX = next.getX() - current.getX();
        double secondY = next.getY() - current.getY();
        double cross = firstX * secondY - firstY * secondX;
        double dot = firstX * secondX + firstY * secondY;
        double angle = Math.toDegrees(Math.atan2(cross, dot));
        if (Math.abs(angle) <= straightToleranceDegrees) {
            return NavigationInstruction.Type.STRAIGHT;
        }
        if (Math.abs(angle) >= 180 - straightToleranceDegrees) {
            return NavigationInstruction.Type.U_TURN;
        }
        return angle > 0 ? NavigationInstruction.Type.TURN_LEFT : NavigationInstruction.Type.TURN_RIGHT;
    }

    private String directionText(NavigationInstruction.Type type) {
        switch (type) {
            case TURN_LEFT: return "路線左轉";
            case TURN_RIGHT: return "路線右轉";
            case U_TURN: return "路線掉頭";
            default: return "路線直行";
        }
    }
}
