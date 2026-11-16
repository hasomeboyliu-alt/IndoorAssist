package com.example.indoorassist.vision;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.SystemClock;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;
import org.opencv.android.OpenCVLoader;
import org.opencv.android.Utils;
import org.opencv.calib3d.Calib3d;
import org.opencv.core.Core;
import org.opencv.core.DMatch;
import org.opencv.core.KeyPoint;
import org.opencv.core.Mat;
import org.opencv.core.MatOfDMatch;
import org.opencv.core.MatOfKeyPoint;
import org.opencv.core.MatOfPoint2f;
import org.opencv.core.Point;
import org.opencv.features2d.BFMatcher;
import org.opencv.features2d.ORB;
import org.opencv.imgproc.Imgproc;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Offline ORB + RANSAC evidence matcher; it never on its own emits a navigation position. */
public final class VisualLandmarkMatcher implements AutoCloseable {
    private static final String TAG = "IA-LandmarkMatch";
    private static final String ROOT = "visual_landmarks";
    private static final int ORB_FEATURES = 600;
    private static final float LOWE_RATIO = 0.75f;
    private static final Object CACHE_LOCK = new Object();
    private static CachedLibrary processCache;
    private final List<Reference> references = new ArrayList<>();
    private int pointCount;
    private boolean referencesAreCached;

    public LoadSummary load(Context context) throws Exception {
        if (!OpenCVLoader.initLocal()) throw new IllegalStateException("OpenCV 無法載入。");
        close();
        long startedAt = SystemClock.elapsedRealtime();
        synchronized (CACHE_LOCK) {
            if (processCache != null) {
                references.addAll(processCache.references);
                pointCount = processCache.pointCount;
                referencesAreCached = true;
                LoadSummary summary = processCache.summary(true, SystemClock.elapsedRealtime() - startedAt);
                Log.i(TAG, "reference_cache_hit points=" + summary.pointCount + " photos=" + summary.photoCount
                        + " load_ms=" + summary.loadElapsedMs);
                return summary;
            }
            String[] points = context.getAssets().list(ROOT);
            if (points == null || points.length == 0) throw new IllegalStateException("找不到視覺地標資料。");
            Arrays.sort(points);
            int photos = 0;
            List<LandmarkInfo> landmarks = new ArrayList<>();
            List<String> warnings = new ArrayList<>();
            Set<String> landmarkIds = new HashSet<>();
            Timing loadTiming = new Timing();
            for (String directory : points) {
                List<Reference> pointReferences = new ArrayList<>();
                try {
                    JSONObject metadata = new JSONObject(readAsset(context, ROOT + "/" + directory + "/metadata.json"));
                    String landmarkId = metadata.getString("landmark_id");
                    if (landmarkId.trim().isEmpty() || landmarkIds.contains(landmarkId)) {
                        throw new IllegalStateException("地標 ID 缺失或重複：" + landmarkId);
                    }
                    String mapId = metadata.getString("map_id");
                    String floor = metadata.optString("floor", "");
                    Position position = parsePosition(metadata.optJSONObject("position"));
                    JSONArray imageList = metadata.getJSONArray("photos");
                    if (metadata.optInt("photo_count", -1) != imageList.length()) {
                        throw new IllegalStateException(landmarkId + " 的 photo_count 與 photos 清單不一致。");
                    }
                    Set<String> declaredFiles = new HashSet<>();
                    for (int i = 0; i < imageList.length(); i++) {
                        JSONObject photo = imageList.getJSONObject(i);
                        String file = photo.getString("file");
                        double yaw = photo.isNull("yaw") ? Double.NaN : photo.optDouble("yaw", Double.NaN);
                        if (!declaredFiles.add(file)) throw new IllegalStateException(landmarkId + " 的照片檔名重複：" + file);
                        long readAt = SystemClock.elapsedRealtimeNanos();
                        byte[] imageBytes = readAssetBytes(context, ROOT + "/" + directory + "/images/" + file);
                        loadTiming.assetReadNanos += SystemClock.elapsedRealtimeNanos() - readAt;
                        FeatureSet features = extract(imageBytes, loadTiming);
                        if (features.descriptors.empty()) {
                            features.close();
                            throw new IllegalStateException(landmarkId + " 的照片無法擷取 ORB 特徵：" + file);
                        }
                        pointReferences.add(new Reference(landmarkId, mapId, floor, position, file, yaw, features));
                    }
                    String[] imageFiles = context.getAssets().list(ROOT + "/" + directory + "/images");
                    if (imageFiles != null) for (String imageFile : imageFiles) {
                        if (isImageFile(imageFile) && !declaredFiles.contains(imageFile)) warnings.add(landmarkId + " 未登錄影像：" + imageFile);
                    }
                    landmarkIds.add(landmarkId);
                    references.addAll(pointReferences);
                    pointCount++;
                    photos += imageList.length();
                    landmarks.add(new LandmarkInfo(landmarkId, mapId, floor, position, imageList.length()));
                } catch (Exception exception) {
                    for (Reference reference : pointReferences) reference.features.close();
                    warnings.add(directory + " 已略過：" + safeMessage(exception));
                }
            }
            if (references.isEmpty()) throw new IllegalStateException("沒有資料完整且可用的視覺地標。");
            processCache = new CachedLibrary(references, pointCount, photos, landmarks, warnings, loadTiming);
            referencesAreCached = true;
            LoadSummary summary = processCache.summary(false, SystemClock.elapsedRealtime() - startedAt);
            Log.i(TAG, "reference_cache_build points=" + summary.pointCount + " photos=" + summary.photoCount
                    + " asset_read_ms=" + summary.assetReadMs + " decode_ms=" + summary.bitmapDecodeMs
                    + " orb_ms=" + summary.orbFeatureMs + " total_ms=" + summary.loadElapsedMs);
            return summary;
        }
    }

    /** Returns the strongest reference per distinct landmark ID, so first and second never share a point. */
    public MatchResult match(byte[] jpeg) throws Exception {
        if (references.isEmpty()) throw new IllegalStateException("尚未載入任何參考照片。");
        long startedAt = SystemClock.elapsedRealtimeNanos();
        Timing timing = new Timing();
        FeatureSet query = extract(jpeg, timing);
        if (query.descriptors.empty()) {
            query.close();
            return MatchResult.noEvidence("鏡頭影像特徵不足", timing, elapsedMs(startedAt));
        }
        try {
            long comparisonAt = SystemClock.elapsedRealtimeNanos();
            Map<String, Candidate> bestByPoint = new HashMap<>();
            for (Reference reference : references) {
                Evidence evidence = compare(query, reference.features);
                Candidate candidate = new Candidate(reference.landmarkId, evidence.goodMatches, evidence.inliers,
                        evidence.inlierRatio, reference.mapId, reference.floor, reference.position,
                        reference.file, reference.yawDeg);
                Candidate previous = bestByPoint.get(reference.landmarkId);
                if (previous == null || Candidate.ORDER.compare(candidate, previous) < 0) bestByPoint.put(reference.landmarkId, candidate);
            }
            List<Candidate> candidates = new ArrayList<>(bestByPoint.values());
            Collections.sort(candidates, Candidate.ORDER);
            Candidate first = candidates.isEmpty() ? null : candidates.get(0);
            Candidate second = candidates.size() < 2 ? null : candidates.get(1);
            VisualLandmarkDecisionPolicy.Decision decision = VisualLandmarkDecisionPolicy.evaluate(first, second);
            timing.comparisonNanos = SystemClock.elapsedRealtimeNanos() - comparisonAt;
            return new MatchResult(first, second, decision.accepted, decision.rejectionReason, timing, elapsedMs(startedAt));
        } finally {
            query.close();
        }
    }

    private Evidence compare(FeatureSet query, FeatureSet reference) {
        if (query.descriptors.empty() || reference.descriptors.empty()) return Evidence.NONE;
        BFMatcher matcher = BFMatcher.create(Core.NORM_HAMMING, false);
        List<MatOfDMatch> pairs = new ArrayList<>();
        List<DMatch> good = new ArrayList<>();
        try {
            matcher.knnMatch(query.descriptors, reference.descriptors, pairs, 2);
            for (MatOfDMatch pair : pairs) {
                DMatch[] values = pair.toArray();
                if (values.length >= 2 && values[0].distance < LOWE_RATIO * values[1].distance) good.add(values[0]);
                pair.release();
            }
            if (good.size() < 4) return new Evidence(good.size(), 0, 0d);
            Point[] queryPoints = new Point[good.size()];
            Point[] referencePoints = new Point[good.size()];
            for (int i = 0; i < good.size(); i++) {
                DMatch match = good.get(i);
                queryPoints[i] = query.keyPoints[match.queryIdx].pt;
                referencePoints[i] = reference.keyPoints[match.trainIdx].pt;
            }
            MatOfPoint2f source = new MatOfPoint2f(queryPoints);
            MatOfPoint2f destination = new MatOfPoint2f(referencePoints);
            Mat inlierMask = new Mat();
            Mat homography = new Mat();
            try {
                homography = Calib3d.findHomography(source, destination, Calib3d.RANSAC, 3.0, inlierMask);
                int inliers = homography.empty() || inlierMask.empty() ? 0 : Core.countNonZero(inlierMask);
                return new Evidence(good.size(), inliers, (double) inliers / good.size());
            } catch (RuntimeException ignored) {
                return new Evidence(good.size(), 0, 0d);
            } finally {
                source.release(); destination.release(); inlierMask.release(); homography.release();
            }
        } finally {
            matcher.clear();
        }
    }

    private FeatureSet extract(byte[] jpeg, Timing timing) {
        long decodeAt = SystemClock.elapsedRealtimeNanos();
        Bitmap bitmap = BitmapFactory.decodeByteArray(jpeg, 0, jpeg.length);
        if (timing != null) timing.bitmapDecodeNanos += SystemClock.elapsedRealtimeNanos() - decodeAt;
        if (bitmap == null) throw new IllegalArgumentException("照片無法解碼。");
        Mat rgba = new Mat(); Mat gray = new Mat(); Mat mask = new Mat(); MatOfKeyPoint keys = new MatOfKeyPoint(); Mat descriptors = new Mat();
        try {
            long orbAt = SystemClock.elapsedRealtimeNanos();
            Utils.bitmapToMat(bitmap, rgba);
            Imgproc.cvtColor(rgba, gray, Imgproc.COLOR_RGBA2GRAY);
            ORB.create(ORB_FEATURES).detectAndCompute(gray, mask, keys, descriptors);
            if (timing != null) timing.orbFeatureNanos += SystemClock.elapsedRealtimeNanos() - orbAt;
            return new FeatureSet(descriptors.clone(), keys.toArray());
        } finally {
            rgba.release(); gray.release(); mask.release(); keys.release(); descriptors.release(); bitmap.recycle();
        }
    }

    private Position parsePosition(JSONObject object) {
        if (object == null || object.isNull("x") || object.isNull("y")) return Position.UNKNOWN;
        double x = object.optDouble("x", Double.NaN), y = object.optDouble("y", Double.NaN);
        double z = object.isNull("z") ? Double.NaN : object.optDouble("z", Double.NaN);
        return Double.isFinite(x) && Double.isFinite(y) ? new Position(x, y, z) : Position.UNKNOWN;
    }

    private static boolean isImageFile(String name) {
        String lower = name.toLowerCase(java.util.Locale.ROOT);
        return lower.endsWith(".jpg") || lower.endsWith(".jpeg") || lower.endsWith(".png");
    }

    private static String safeMessage(Exception exception) {
        return exception.getMessage() == null ? exception.getClass().getSimpleName() : exception.getMessage();
    }

    private String readAsset(Context context, String path) throws Exception {
        return new String(readAssetBytes(context, path), java.nio.charset.StandardCharsets.UTF_8);
    }

    private byte[] readAssetBytes(Context context, String path) throws Exception {
        try (InputStream input = context.getAssets().open(path); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192]; int read;
            while ((read = input.read(buffer)) != -1) output.write(buffer, 0, read);
            return output.toByteArray();
        }
    }

    @Override public void close() {
        if (!referencesAreCached) for (Reference reference : references) reference.features.close();
        references.clear(); pointCount = 0;
        referencesAreCached = false;
    }

    /** Builds the process cache without blocking voice input; subsequent scanners log cache hits. */
    public static void prewarm(Context context) {
        VisualLandmarkMatcher matcher = new VisualLandmarkMatcher();
        try { matcher.load(context.getApplicationContext()); }
        catch (Exception error) { Log.w(TAG, "reference_prewarm_failed reason=" + safeMessage(error)); }
        finally { matcher.close(); }
    }

    private static long elapsedMs(long startedAtNanos) { return (SystemClock.elapsedRealtimeNanos() - startedAtNanos) / 1_000_000L; }
    private static final class Timing {
        long assetReadNanos, bitmapDecodeNanos, orbFeatureNanos, comparisonNanos;
    }
    private static final class CachedLibrary {
        final List<Reference> references; final int pointCount, photoCount;
        final List<LandmarkInfo> landmarks; final List<String> warnings; final Timing buildTiming;
        CachedLibrary(List<Reference> references, int points, int photos, List<LandmarkInfo> landmarks, List<String> warnings, Timing timing) {
            this.references = Collections.unmodifiableList(new ArrayList<>(references)); this.pointCount = points; this.photoCount = photos;
            this.landmarks = Collections.unmodifiableList(new ArrayList<>(landmarks)); this.warnings = Collections.unmodifiableList(new ArrayList<>(warnings)); this.buildTiming = timing;
        }
        LoadSummary summary(boolean cacheHit, long elapsedMs) { return new LoadSummary(pointCount, photoCount, landmarks, warnings, cacheHit,
                elapsedMs, buildTiming.assetReadNanos / 1_000_000L, buildTiming.bitmapDecodeNanos / 1_000_000L,
                buildTiming.orbFeatureNanos / 1_000_000L); }
    }

    private static final class FeatureSet implements AutoCloseable {
        final Mat descriptors; final KeyPoint[] keyPoints;
        FeatureSet(Mat descriptors, KeyPoint[] keyPoints) { this.descriptors = descriptors; this.keyPoints = keyPoints; }
        @Override public void close() { descriptors.release(); }
    }
    private static final class Reference { final String landmarkId, mapId, floor, file; final Position position; final double yawDeg; final FeatureSet features;
        Reference(String id, String mapId, String floor, Position position, String file, double yawDeg, FeatureSet features) { this.landmarkId = id; this.mapId = mapId; this.floor = floor; this.position = position; this.file = file; this.yawDeg = yawDeg; this.features = features; } }
    private static final class Evidence { static final Evidence NONE = new Evidence(0, 0, 0d); final int goodMatches, inliers; final double inlierRatio;
        Evidence(int goodMatches, int inliers, double inlierRatio) { this.goodMatches = goodMatches; this.inliers = inliers; this.inlierRatio = inlierRatio; } }
    private static final class Position { static final Position UNKNOWN = new Position(Double.NaN, Double.NaN, Double.NaN); final double x, y, z;
        Position(double x, double y, double z) { this.x = x; this.y = y; this.z = z; } boolean isValid() { return Double.isFinite(x) && Double.isFinite(y); } boolean hasZ() { return Double.isFinite(z); } }

    public static final class LoadSummary {
        public final int pointCount, photoCount; public final List<LandmarkInfo> landmarks; public final List<String> warnings;
        public final boolean cacheHit; public final long loadElapsedMs, assetReadMs, bitmapDecodeMs, orbFeatureMs;
        LoadSummary(int points, int photos, List<LandmarkInfo> landmarks, List<String> warnings, boolean cacheHit,
                    long loadElapsedMs, long assetReadMs, long bitmapDecodeMs, long orbFeatureMs) {
            pointCount = points; photoCount = photos; this.landmarks = Collections.unmodifiableList(new ArrayList<>(landmarks)); this.warnings = Collections.unmodifiableList(new ArrayList<>(warnings));
            this.cacheHit = cacheHit; this.loadElapsedMs = loadElapsedMs; this.assetReadMs = assetReadMs;
            this.bitmapDecodeMs = bitmapDecodeMs; this.orbFeatureMs = orbFeatureMs;
        }
    }
    public static final class LandmarkInfo {
        public final String landmarkId, mapId, floor; private final Position position; public final int photoCount;
        LandmarkInfo(String landmarkId, String mapId, String floor, Position position, int photoCount) { this.landmarkId = landmarkId; this.mapId = mapId; this.floor = floor; this.position = position; this.photoCount = photoCount; }
        public boolean hasValidPosition() { return position.isValid(); } public boolean hasZ() { return position.hasZ(); }
        public double getX() { return position.x; } public double getY() { return position.y; } public double getZ() { return position.z; }
    }
    public static final class Candidate {
        static final Comparator<Candidate> ORDER = (left, right) -> {
            int byInliers = Integer.compare(right.inliers, left.inliers);
            if (byInliers != 0) return byInliers;
            int byRatio = Double.compare(right.inlierRatio, left.inlierRatio);
            return byRatio != 0 ? byRatio : Integer.compare(right.rawScore, left.rawScore);
        };
        public final String landmarkId, mapId, floor, referenceFile; public final int rawScore, inliers; public final double inlierRatio, referenceYawDeg; private final Position position;
        Candidate(String id, int rawScore, int inliers, double ratio, String mapId, String floor, Position position, String referenceFile, double referenceYawDeg) { this.landmarkId = id; this.rawScore = rawScore; this.inliers = inliers; this.inlierRatio = ratio; this.mapId = mapId; this.floor = floor; this.position = position; this.referenceFile = referenceFile; this.referenceYawDeg = referenceYawDeg; }
        public boolean hasValidPosition() { return position.isValid(); } public boolean hasZ() { return position.hasZ(); }
        public double getX() { return position.x; } public double getY() { return position.y; } public double getZ() { return position.z; }
        public boolean hasReferenceYaw() { return Double.isFinite(referenceYawDeg); }
    }
    public static final class MatchResult { public final Candidate first, second; public final boolean frameAccepted; public final String rejectionReason;
        public final long queryDecodeMs, queryOrbMs, comparisonMs, totalMs;
        MatchResult(Candidate first, Candidate second, boolean accepted, String reason, Timing timing, long totalMs) {
            this.first = first; this.second = second; this.frameAccepted = accepted; this.rejectionReason = reason;
            queryDecodeMs = timing.bitmapDecodeNanos / 1_000_000L; queryOrbMs = timing.orbFeatureNanos / 1_000_000L;
            comparisonMs = timing.comparisonNanos / 1_000_000L; this.totalMs = totalMs;
        }
        static MatchResult noEvidence(String reason, Timing timing, long totalMs) { return new MatchResult(null, null, false, reason, timing, totalMs); } }
}
