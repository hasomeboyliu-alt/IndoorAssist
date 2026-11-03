package com.example.indoorassist.vision;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** Small offline JSON/file repository. No landmark is uploaded or shared. */
public final class LandmarkRepository {
    private static final String INDEX = "objects.json";
    private static final String LOG = "recognition_log.json";
    private final File root;

    public LandmarkRepository(File root) { this.root = root; }

    public synchronized List<LandmarkObject> loadObjects() throws Exception {
        File index = new File(root, INDEX);
        List<LandmarkObject> result = new ArrayList<>();
        if (!index.exists()) return result;
        JSONArray objects = new JSONObject(read(index)).optJSONArray("objects");
        if (objects != null) for (int i = 0; i < objects.length(); i++)
            result.add(LandmarkObject.fromJson(objects.getJSONObject(i)));
        return result;
    }

    public synchronized void saveObject(LandmarkObject object) throws Exception {
        List<LandmarkObject> objects = loadObjects();
        boolean replaced = false;
        for (int i = 0; i < objects.size(); i++) if (objects.get(i).getObjectId().equals(object.getObjectId())) {
            objects.set(i, object); replaced = true; break;
        }
        if (!replaced) objects.add(object);
        writeObjects(objects);
    }

    public synchronized void saveTeachingSample(LandmarkObject object, LandmarkImageSample sample,
            byte[] jpeg, byte[] descriptor) throws Exception {
        File folder = objectDirectory(object.getObjectId());
        File image = new File(folder, sample.getImagePath());
        File feature = new File(folder, sample.getDescriptorPath());
        ensureParent(image);
        writeBytes(image, jpeg);
        if (descriptor != null && descriptor.length > 0) {
            ensureParent(feature);
            writeBytes(feature, descriptor);
        }
        object.addSample(sample);
        saveObject(object);
    }

    public synchronized byte[] readDescriptor(LandmarkObject object, LandmarkImageSample sample)
            throws IOException {
        if (!sample.isValidForRecognition() || sample.getDescriptorPath().isEmpty()) {
            throw new IOException("Sample is not eligible for recognition");
        }
        return readBytes(new File(objectDirectory(object.getObjectId()), sample.getDescriptorPath()));
    }

    public synchronized void appendDebugLog(JSONObject entry) throws Exception {
        appendToLog("capture_debug_log.json", entry);
    }

    public synchronized boolean deleteObject(String objectId) throws Exception {
        List<LandmarkObject> objects = loadObjects();
        LandmarkObject target = null;
        for (LandmarkObject object : objects) if (object.getObjectId().equals(objectId)) { target = object; break; }
        if (target == null) return false;
        objects.remove(target);
        writeObjects(objects);
        deleteRecursively(objectDirectory(objectId));
        return true;
    }

    public synchronized void appendRecognitionLog(JSONObject entry) throws Exception {
        appendToLog(LOG, entry);
    }

    private void appendToLog(String filename, JSONObject entry) throws Exception {
        File file = new File(root, filename);
        JSONArray entries = file.exists() ? new JSONObject(read(file)).optJSONArray("entries") : null;
        if (entries == null) entries = new JSONArray();
        entries.put(entry);
        writeText(file, new JSONObject().put("format_version", 1).put("entries", entries).toString(2));
    }

    /** Most-recent-first log for the local library UI; no entries ever leave the device. */
    public synchronized List<JSONObject> loadRecognitionLogs(int limit) throws Exception {
        List<JSONObject> result = new ArrayList<>();
        File file = new File(root, LOG);
        if (!file.exists() || limit <= 0) return result;
        JSONArray entries = new JSONObject(read(file)).optJSONArray("entries");
        if (entries == null) return result;
        for (int index = entries.length() - 1; index >= 0 && result.size() < limit; index--) {
            result.add(entries.getJSONObject(index));
        }
        return result;
    }

    private void writeObjects(List<LandmarkObject> objects) throws Exception {
        JSONArray array = new JSONArray();
        for (LandmarkObject object : objects) array.put(object.toJson());
        writeText(new File(root, INDEX), new JSONObject().put("format_version", 1)
                .put("objects", array).toString(2));
    }

    private File objectDirectory(String objectId) { return new File(new File(root, "objects"), objectId); }

    private void ensureParent(File file) throws IOException {
        File parent = file.getParentFile();
        if (!parent.exists() && !parent.mkdirs()) throw new IOException("Cannot create " + parent);
    }

    private void writeText(File file, String text) throws IOException { writeBytes(file, text.getBytes(StandardCharsets.UTF_8)); }
    private void writeBytes(File file, byte[] bytes) throws IOException {
        ensureParent(file);
        try (FileOutputStream output = new FileOutputStream(file)) { output.write(bytes); }
    }
    private String read(File file) throws IOException { return new String(readBytes(file), StandardCharsets.UTF_8); }
    private byte[] readBytes(File file) throws IOException {
        try (FileInputStream input = new FileInputStream(file); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192]; int count;
            while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
            return output.toByteArray();
        }
    }
    private void deleteRecursively(File file) throws IOException {
        if (!file.exists()) return;
        if (file.isDirectory()) { File[] children = file.listFiles(); if (children != null)
            for (File child : children) deleteRecursively(child); }
        if (!file.delete()) throw new IOException("Cannot delete " + file);
    }
}
