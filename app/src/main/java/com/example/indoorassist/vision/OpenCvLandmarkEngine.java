package com.example.indoorassist.vision;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;

import org.opencv.android.OpenCVLoader;
import org.opencv.android.Utils;
import org.opencv.calib3d.Calib3d;
import org.opencv.core.Core;
import org.opencv.core.CvType;
import org.opencv.imgproc.CLAHE;
import org.opencv.core.DMatch;
import org.opencv.core.KeyPoint;
import org.opencv.core.Mat;
import org.opencv.core.MatOfDMatch;
import org.opencv.core.MatOfKeyPoint;
import org.opencv.core.MatOfPoint2f;
import org.opencv.core.Point;
import org.opencv.core.Size;
import org.opencv.features2d.BFMatcher;
import org.opencv.features2d.DescriptorMatcher;
import org.opencv.features2d.ORB;
import org.opencv.imgproc.Imgproc;

import java.util.ArrayList;
import java.util.List;

/** Offline ORB evidence engine. It provides candidate evidence, never location or navigation instructions. */
public final class OpenCvLandmarkEngine {
    private static final int ORB_FEATURE_COUNT = 1500;
    private boolean contrastEnhancementEnabled = true;

    public boolean initialize() { return OpenCVLoader.initLocal(); }
    public void setContrastEnhancementEnabled(boolean enabled) { contrastEnhancementEnabled = enabled; }

    public OrbFeatureSet extract(byte[] jpegBytes) {
        Bitmap bitmap = BitmapFactory.decodeByteArray(jpegBytes, 0, jpegBytes.length);
        if (bitmap == null) throw new IllegalArgumentException("Unable to decode teaching image.");
        Mat rgba = new Mat(); Mat gray = new Mat(); Mat enhanced = new Mat(); Mat mask = new Mat(); MatOfKeyPoint keyPoints = new MatOfKeyPoint(); Mat descriptors = new Mat(); CLAHE clahe = null;
        try {
            Utils.bitmapToMat(bitmap, rgba);
            Imgproc.cvtColor(rgba, gray, Imgproc.COLOR_RGBA2GRAY);
            Mat featureInput = gray;
            if (contrastEnhancementEnabled) {
                clahe = Imgproc.createCLAHE(2.0, new Size(8, 8));
                clahe.apply(gray, enhanced);
                featureInput = enhanced;
            }
            ORB.create(ORB_FEATURE_COUNT).detectAndCompute(featureInput, mask, keyPoints, descriptors);
            KeyPoint[] keyPointArray = keyPoints.toArray();
            byte[] descriptorBytes = new byte[(int) (descriptors.total() * descriptors.channels())];
            if (descriptorBytes.length > 0) descriptors.get(0, 0, descriptorBytes);
            float[] points = new float[keyPointArray.length * 2];
            for (int i = 0; i < keyPointArray.length; i++) { points[i * 2] = (float) keyPointArray[i].pt.x; points[i * 2 + 1] = (float) keyPointArray[i].pt.y; }
            return new OrbFeatureSet(descriptors.rows(), descriptors.cols(), descriptorBytes, points);
        } finally { if (clahe != null) clahe.clear(); rgba.release(); gray.release(); enhanced.release(); mask.release(); keyPoints.release(); descriptors.release(); bitmap.recycle(); }
    }

    public RecognitionResult compare(OrbFeatureSet query, OrbFeatureSet reference, LandmarkObject object) {
        RecognitionSettings settings = object.getRecognitionSettings();
        if (query.isEmpty() || reference.isEmpty()) return new RecognitionResult(object.getObjectId(), object.getObjectName(), 0, 0, false, false, "特徵不足");
        Mat queryMat = descriptorMat(query), referenceMat = descriptorMat(reference);
        MatOfPoint2f source = new MatOfPoint2f();
        MatOfPoint2f destination = new MatOfPoint2f();
        Mat mask = new Mat();
        Mat homography = new Mat();
        try {
            DescriptorMatcher matcher = BFMatcher.create(Core.NORM_HAMMING, false);
            List<MatOfDMatch> knn = new ArrayList<>(); matcher.knnMatch(queryMat, referenceMat, knn, 2);
            List<Point> queryPoints = new ArrayList<>(), referencePoints = new ArrayList<>();
            for (MatOfDMatch pair : knn) {
                DMatch[] matches = pair.toArray();
                if (matches.length >= 2 && matches[0].distance < settings.getLoweRatio() * matches[1].distance) {
                    queryPoints.add(pointAt(query, matches[0].queryIdx)); referencePoints.add(pointAt(reference, matches[0].trainIdx));
                }
                pair.release();
            }
            int good = queryPoints.size();
            if (good < settings.getMinGoodMatches()) return new RecognitionResult(object.getObjectId(), object.getObjectName(), good, 0, false, false, "匹配點不足，拒絕幾何驗證");
            source.fromList(queryPoints); destination.fromList(referencePoints);
            homography = Calib3d.findHomography(source, destination, Calib3d.RANSAC, settings.getRansacReprojectionPixels(), mask);
            int inliers = homography.empty() ? 0 : Core.countNonZero(mask);
            boolean geometric = !homography.empty() && inliers >= settings.getMinRansacInliers()
                    && ((double) inliers / good) >= settings.getMinInlierRatio();
            return new RecognitionResult(object.getObjectId(), object.getObjectName(), good, inliers, geometric, geometric,
                    geometric ? "通過 RANSAC 幾何驗證" : "RANSAC 幾何驗證不足");
        } finally { queryMat.release(); referenceMat.release(); source.release(); destination.release(); mask.release(); homography.release(); }
    }

    private Mat descriptorMat(OrbFeatureSet set) { Mat result = new Mat(set.getRows(), set.getColumns(), CvType.CV_8U); result.put(0, 0, set.getDescriptors()); return result; }
    private Point pointAt(OrbFeatureSet set, int index) { return new Point(set.getPoints()[index * 2], set.getPoints()[index * 2 + 1]); }
}
