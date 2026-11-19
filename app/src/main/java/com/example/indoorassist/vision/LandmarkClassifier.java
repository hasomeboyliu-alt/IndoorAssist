package com.example.indoorassist.vision;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.Log;

import org.tensorflow.lite.Interpreter;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** Local-only TFLite classification model used from the advanced landmark screen. */
public final class LandmarkClassifier implements AutoCloseable {
    private static final String TAG = "LandmarkCls";
    public static final String MODEL_ASSET = "landmark_cls.tflite";
    public static final String LABELS_ASSET = "landmark_labels.txt";
    private Interpreter interpreter;
    private List<String> labels = Collections.emptyList();
    private boolean nchw;
    private int[] inputShape = new int[0];
    private int[] outputShape = new int[0];
    private String inputDataType = "";
    private String outputDataType = "";

    public void load(Context context) throws Exception {
        ByteBuffer model = readAsset(context, MODEL_ASSET);
        interpreter = new Interpreter(model, new Interpreter.Options().setNumThreads(2));
        int[] shape = interpreter.getInputTensor(0).shape();
        inputShape = shape.clone();
        outputShape = interpreter.getOutputTensor(0).shape().clone();
        inputDataType = interpreter.getInputTensor(0).dataType().name();
        outputDataType = interpreter.getOutputTensor(0).dataType().name();
        if (!"FLOAT32".equals(inputDataType) || !"FLOAT32".equals(outputDataType)) {
            throw new IllegalArgumentException("分類模型必須使用 float32 tensor：input="
                    + inputDataType + " output=" + outputDataType);
        }
        if (shape.length != 4 || shape[0] != 1 || shape[2] != 224 || shape[3] != 3) {
            if (!(shape.length == 4 && shape[0] == 1 && shape[1] == 3 && shape[2] == 224 && shape[3] == 224)) {
                throw new IllegalArgumentException("不支援的模型輸入 shape：" + java.util.Arrays.toString(shape));
            }
            nchw = true;
        }
        labels = readLines(context, LABELS_ASSET);
        int classes = outputShape.length > 1 ? outputShape[1] : -1;
        validateOutputClassCount(classes, labels.size());
        Log.d(TAG, "model_structure input=" + java.util.Arrays.toString(inputShape)
                + " input_dtype=" + inputDataType + " output=" + java.util.Arrays.toString(outputShape)
                + " output_dtype=" + outputDataType + " labels=" + labels.size());
    }

    /** Kept Android-free so the model/labels contract is checked by JVM tests. */
    static void validateOutputClassCount(int outputClasses, int labelCount) {
        if (outputClasses != labelCount) throw new IllegalArgumentException(
                "模型輸出類別數與 labels.txt 不一致：" + outputClasses + " / " + labelCount);
    }

    public Result classifyJpeg(byte[] jpeg) throws Exception {
        Bitmap bitmap = BitmapFactory.decodeByteArray(jpeg, 0, jpeg.length);
        if (bitmap == null) throw new IllegalArgumentException("相機影像無法解碼");
        return classify(bitmap);
    }

    public Result classify(Bitmap bitmap) {
        if (interpreter == null) throw new IllegalStateException("分類模型尚未載入");
        int[] pixels = new int[bitmap.getWidth() * bitmap.getHeight()];
        bitmap.getPixels(pixels, 0, bitmap.getWidth(), 0, 0, bitmap.getWidth(), bitmap.getHeight());
        ByteBuffer input = LandmarkClassifierPreprocessor.toFloatBuffer(
                LandmarkClassifierPreprocessor.prepare(pixels, bitmap.getWidth(), bitmap.getHeight(), nchw));
        float[][] output = new float[1][labels.size()];
        long started = android.os.SystemClock.elapsedRealtime();
        interpreter.run(input, output);
        long elapsed = android.os.SystemClock.elapsedRealtime() - started;
        List<Candidate> ordered = new ArrayList<>();
        for (int i = 0; i < labels.size(); i++) ordered.add(new Candidate(labels.get(i), output[0][i]));
        ordered.sort(Comparator.comparingDouble((Candidate item) -> item.probability).reversed());
        float margin = ordered.size() < 2 ? ordered.get(0).probability : ordered.get(0).probability - ordered.get(1).probability;
        return new Result(ordered, margin, elapsed, nchw);
    }

    public List<String> labels() { return labels; }
    public boolean isNchw() { return nchw; }
    public String modelInfo() {
        return "input=" + java.util.Arrays.toString(inputShape) + " input_dtype=" + inputDataType
                + " output=" + java.util.Arrays.toString(outputShape) + " output_dtype=" + outputDataType
                + " labels=" + labels.size();
    }
    @Override public void close() { if (interpreter != null) { interpreter.close(); interpreter = null; } }

    private static ByteBuffer readAsset(Context context, String path) throws Exception {
        try (InputStream input = context.getAssets().open(path); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            byte[] bytes = new byte[8192]; int count;
            while ((count = input.read(bytes)) != -1) output.write(bytes, 0, count);
            ByteBuffer direct = ByteBuffer.allocateDirect(output.size()).order(ByteOrder.nativeOrder());
            direct.put(output.toByteArray()); direct.rewind(); return direct;
        }
    }
    private static List<String> readLines(Context context, String path) throws Exception {
        List<String> result = new ArrayList<>();
        try (java.io.BufferedReader reader = new java.io.BufferedReader(new java.io.InputStreamReader(context.getAssets().open(path), java.nio.charset.StandardCharsets.UTF_8))) {
            String line; while ((line = reader.readLine()) != null) { if (!line.trim().isEmpty()) result.add(line.trim()); }
        }
        return Collections.unmodifiableList(result);
    }

    public static final class Candidate { public final String label; public final float probability; Candidate(String label, float probability) { this.label = label; this.probability = probability; } }
    public static final class Result {
        public final List<Candidate> top; public final float margin; public final long inferenceMs; public final boolean nchw;
        Result(List<Candidate> candidates, float margin, long inferenceMs, boolean nchw) { this.top = Collections.unmodifiableList(candidates); this.margin = margin; this.inferenceMs = inferenceMs; this.nchw = nchw; }
        public Candidate first() { return top.isEmpty() ? null : top.get(0); }
        public Candidate second() { return top.size() < 2 ? null : top.get(1); }
    }
}
