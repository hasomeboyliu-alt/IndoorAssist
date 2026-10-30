package com.example.indoorassist.vision;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** Offline repository. Paths in metadata are relative to the session folder. */
public class VisualMapRepository {
    private static final String METADATA_FILE = "metadata.json";
    private final File rootDirectory;

    public VisualMapRepository(File rootDirectory) {
        this.rootDirectory = rootDirectory;
    }

    public String createSessionId() {
        return "nb2f-" + UUID.randomUUID();
    }

    public synchronized List<VisualMapSample> loadSamples(String sessionId) throws IOException, JSONException {
        File metadata = new File(sessionDirectory(sessionId), METADATA_FILE);
        if (!metadata.exists()) {
            return new ArrayList<>();
        }
        JSONObject root = new JSONObject(readText(metadata));
        JSONArray array = root.getJSONArray("samples");
        List<VisualMapSample> samples = new ArrayList<>();
        for (int index = 0; index < array.length(); index++) {
            samples.add(VisualMapSample.fromJson(array.getJSONObject(index)));
        }
        return samples;
    }

    public synchronized void saveSample(VisualMapSample sample, byte[] jpegBytes) throws IOException, JSONException {
        if (!sample.isStructurallyValid() || jpegBytes == null || jpegBytes.length == 0) {
            throw new IOException("Sample is incomplete.");
        }
        File directory = sessionDirectory(sample.getSessionId());
        File imageFile = new File(directory, sample.getImagePath());
        File parent = imageFile.getParentFile();
        if (!parent.exists() && !parent.mkdirs()) {
            throw new IOException("Unable to create image directory.");
        }
        try (FileOutputStream outputStream = new FileOutputStream(imageFile)) {
            outputStream.write(jpegBytes);
        }
        List<VisualMapSample> samples = loadSamples(sample.getSessionId());
        samples.add(sample);
        writeMetadata(sample.getSessionId(), samples);
    }

    public synchronized boolean deleteSample(String sessionId, String sampleId) throws IOException, JSONException {
        List<VisualMapSample> samples = loadSamples(sessionId);
        VisualMapSample target = null;
        for (VisualMapSample sample : samples) {
            if (sample.getSampleId().equals(sampleId)) {
                target = sample;
                break;
            }
        }
        if (target == null) {
            return false;
        }
        samples.remove(target);
        File image = new File(sessionDirectory(sessionId), target.getImagePath());
        if (image.exists() && !image.delete()) {
            throw new IOException("Unable to delete image.");
        }
        writeMetadata(sessionId, samples);
        return true;
    }

    public boolean isLikelyDuplicate(VisualMapSample candidate, List<VisualMapSample> samples) {
        for (VisualMapSample existing : samples) {
            if (!candidate.getReferencePointId().equals(existing.getReferencePointId())) {
                continue;
            }
            double distance = Math.sqrt(Math.pow(candidate.getArX() - existing.getArX(), 2)
                    + Math.pow(candidate.getArY() - existing.getArY(), 2)
                    + Math.pow(candidate.getArZ() - existing.getArZ(), 2));
            if (distance < 0.15 && headingDifference(candidate.getArHeading(), existing.getArHeading()) < 15f) {
                return true;
            }
        }
        return false;
    }

    public synchronized File exportSession(String sessionId) throws IOException {
        File directory = sessionDirectory(sessionId);
        File exportDirectory = new File(rootDirectory, "exports");
        if (!exportDirectory.exists() && !exportDirectory.mkdirs()) {
            throw new IOException("Unable to create export directory.");
        }
        File zipFile = new File(exportDirectory, sessionId + ".zip");
        try (ZipOutputStream output = new ZipOutputStream(new BufferedOutputStream(new FileOutputStream(zipFile)))) {
            addToZip(directory, directory, output);
        }
        return zipFile;
    }

    private File sessionDirectory(String sessionId) {
        return new File(new File(rootDirectory, "sessions"), sessionId);
    }

    private void writeMetadata(String sessionId, List<VisualMapSample> samples) throws IOException, JSONException {
        File directory = sessionDirectory(sessionId);
        if (!directory.exists() && !directory.mkdirs()) {
            throw new IOException("Unable to create session directory.");
        }
        JSONArray array = new JSONArray();
        for (VisualMapSample sample : samples) {
            array.put(sample.toJson());
        }
        JSONObject root = new JSONObject().put("format_version", 1).put("session_id", sessionId)
                .put("samples", array);
        File temp = new File(directory, METADATA_FILE + ".tmp");
        try (FileOutputStream outputStream = new FileOutputStream(temp)) {
            outputStream.write(root.toString(2).getBytes(StandardCharsets.UTF_8));
        }
        File metadata = new File(directory, METADATA_FILE);
        if (metadata.exists() && !metadata.delete()) {
            throw new IOException("Unable to replace metadata.");
        }
        if (!temp.renameTo(metadata)) {
            throw new IOException("Unable to finalize metadata.");
        }
    }

    private void addToZip(File root, File file, ZipOutputStream output) throws IOException {
        if (file.isDirectory()) {
            File[] children = file.listFiles();
            if (children != null) {
                for (File child : children) {
                    addToZip(root, child, output);
                }
            }
            return;
        }
        String rootPath = root.getAbsolutePath();
        String filePath = file.getAbsolutePath();
        String path = filePath.startsWith(rootPath + File.separator)
                ? filePath.substring(rootPath.length() + 1) : file.getName();
        output.putNextEntry(new ZipEntry(path));
        try (BufferedInputStream input = new BufferedInputStream(new FileInputStream(file))) {
            byte[] buffer = new byte[8192];
            int count;
            while ((count = input.read(buffer)) != -1) {
                output.write(buffer, 0, count);
            }
        }
        output.closeEntry();
    }

    private String readText(File file) throws IOException {
        try (BufferedInputStream input = new BufferedInputStream(new FileInputStream(file))) {
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int count;
            while ((count = input.read(buffer)) != -1) {
                output.write(buffer, 0, count);
            }
            return new String(output.toByteArray(), StandardCharsets.UTF_8);
        }
    }

    private float headingDifference(float first, float second) {
        float difference = Math.abs(first - second) % 360f;
        return difference > 180f ? 360f - difference : difference;
    }
}
