package com.example.indoorassist.navigation;

import com.example.indoorassist.map.AStarPathFinder;
import com.example.indoorassist.map.MapCoordinateSystem;
import com.example.indoorassist.map.MapData;
import com.example.indoorassist.map.MapEdge;
import com.example.indoorassist.map.MapNode;
import com.example.indoorassist.map.MapSize;
import com.example.indoorassist.map.Route;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class NavigationEngineTest {
    private final NavigationEngine engine = new NavigationEngine();

    @Test
    public void homeRouteUsesEdgeDistancesAndExpectedTurns() {
        MapData map = new MapData("home_test", new MapSize(6, 8, "meter"),
                new MapCoordinateSystem("bottom_left"), Arrays.asList(
                node("A", 1, 1), node("B", 1, 3), node("C", 3, 3), node("D", 3, 7)),
                Arrays.asList(new MapEdge("A", "B", 2, true),
                        new MapEdge("B", "C", 2, true), new MapEdge("C", "D", 4, true)));
        Route route = new AStarPathFinder().findRoute(map, "A", "D");
        List<NavigationInstruction> instructions = engine.createInstructions(route);
        assertEquals(8.0, route.getTotalDistance(), 0.001);
        assertEquals(5, instructions.size());
        assertEquals(NavigationInstruction.Type.START, instructions.get(0).getType());
        assertEquals(NavigationInstruction.Type.STRAIGHT, instructions.get(1).getType());
        assertEquals(NavigationInstruction.Type.TURN_RIGHT, instructions.get(2).getType());
        assertEquals(NavigationInstruction.Type.TURN_LEFT, instructions.get(3).getType());
        assertEquals(NavigationInstruction.Type.ARRIVED, instructions.get(4).getType());
        assertEquals(4.0, instructions.get(3).getDistanceMeters(), 0.001);
    }

    @Test
    public void straightRouteIsStraight() {
        assertTurn(NavigationInstruction.Type.STRAIGHT, 2, 0);
    }

    @Test
    public void leftTurnUsesCrossProduct() {
        assertTurn(NavigationInstruction.Type.TURN_LEFT, 1, 1);
    }

    @Test
    public void rightTurnUsesCrossProduct() {
        assertTurn(NavigationInstruction.Type.TURN_RIGHT, 1, -1);
    }

    @Test
    public void smallAngleUsesConfiguredTolerance() {
        assertTurn(NavigationInstruction.Type.STRAIGHT, 2, 0.1);
        List<NavigationInstruction> strict = new NavigationEngine(2).createInstructions(
                route(node("A", 0, 0), node("B", 1, 0), node("C", 2, 0.1)));
        assertEquals(NavigationInstruction.Type.TURN_LEFT, strict.get(2).getType());
    }

    @Test
    public void startEqualsDestinationDoesNotInventMovementOrArrival() {
        List<NavigationInstruction> instructions = engine.createInstructions(
                new Route(Collections.singletonList(node("A", 0, 0)), 0));
        assertEquals(2, instructions.size());
        assertEquals(NavigationInstruction.Type.START, instructions.get(0).getType());
        assertEquals(NavigationInstruction.Type.ARRIVED, instructions.get(1).getType());
        assertTrue(instructions.get(1).getMessage().contains("尚未確認抵達"));
    }

    @Test
    public void emptyRouteProducesNoInstructions() {
        assertTrue(engine.createInstructions(new Route(Collections.emptyList(), 0)).isEmpty());
        assertTrue(engine.createInstructions(null).isEmpty());
    }

    @Test
    public void missingSegmentDistancesAreRejected() {
        assertTrue(engine.createInstructions(new Route(Arrays.asList(
                node("A", 0, 0), node("B", 1, 0)), 1)).isEmpty());
    }

    @Test
    public void zeroLengthSegmentIsRejected() {
        assertTrue(engine.createInstructions(route(node("A", 0, 0),
                node("B", 0, 0), node("C", 1, 0))).isEmpty());
    }

    @Test
    public void uTurnIsNotMisreportedAsLeftOrRight() {
        assertTurn(NavigationInstruction.Type.U_TURN, 0, 0);
    }

    private void assertTurn(NavigationInstruction.Type expected, double x, double y) {
        List<NavigationInstruction> instructions = engine.createInstructions(
                route(node("A", 0, 0), node("B", 1, 0), node("C", x, y)));
        assertEquals(expected, instructions.get(2).getType());
    }

    private Route route(MapNode first, MapNode second, MapNode third) {
        return new Route(Arrays.asList(first, second, third), 2, Arrays.asList(1.0, 1.0));
    }

    private MapNode node(String id, double x, double y) {
        return new MapNode(id, id, x, y, 1, "path");
    }
}
