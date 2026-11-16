package com.example.indoorassist.navigation.nbb2;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Runs potentially expensive route, nearest-group, and alternative calculations off the UI thread. */
public final class NbB2RoutePlanner implements AutoCloseable {
    private final NbB2GridAStar aStar;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    public NbB2RoutePlanner(NbB2GridAStar aStar) { this.aStar = aStar; }
    public CompletableFuture<NbB2Route> route(String destinationId, double x, double y) { return CompletableFuture.supplyAsync(() -> aStar.route(destinationId, x, y), executor); }
    public CompletableFuture<NbB2Route> nearestInGroup(String group, double x, double y) { return CompletableFuture.supplyAsync(() -> aStar.nearestInGroup(group, x, y), executor); }
    public CompletableFuture<NbB2Route> routeToPlace(String place, double x, double y) { return CompletableFuture.supplyAsync(() -> aStar.routeToPlace(place, x, y), executor); }
    /** Uses the index-provided landmark coordinate only; unavailable landmarks never reach A*. */
    public CompletableFuture<NbB2Route> nearestInGroupFromVisualLandmark(NbB2VisualLandmarkStartProvider.Start start, String group) {
        if (start == null || !start.available) return CompletableFuture.completedFuture(null);
        return nearestInGroup(group, start.x, start.y);
    }
    public CompletableFuture<java.util.List<NbB2Route>> alternatives(String destinationId, double x, double y, int k) { return CompletableFuture.supplyAsync(() -> aStar.alternatives(destinationId, x, y, k), executor); }
    @Override public void close() { executor.shutdownNow(); }
}
