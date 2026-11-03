package com.example.indoorassist.vision;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;

/** Persistable ORB descriptor bytes and their image keypoint coordinates. */
public final class OrbFeatureSet {
    private static final int MAGIC = 0x4f524231; // ORB1
    private final int rows, columns;
    private final byte[] descriptors;
    private final float[] points;

    public OrbFeatureSet(int rows, int columns, byte[] descriptors, float[] points) {
        this.rows = rows; this.columns = columns; this.descriptors = descriptors; this.points = points;
    }
    public int getRows() { return rows; }
    public int getColumns() { return columns; }
    public byte[] getDescriptors() { return descriptors; }
    public float[] getPoints() { return points; }
    public boolean isEmpty() { return rows == 0 || columns == 0 || points.length < 8; }

    public byte[] toBytes() throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (DataOutputStream out = new DataOutputStream(bytes)) {
            out.writeInt(MAGIC); out.writeInt(rows); out.writeInt(columns); out.writeInt(points.length / 2);
            for (float value : points) out.writeFloat(value);
            out.writeInt(descriptors.length); out.write(descriptors);
        }
        return bytes.toByteArray();
    }
    public static OrbFeatureSet fromBytes(byte[] bytes) throws IOException {
        try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(bytes))) {
            if (in.readInt() != MAGIC) throw new IOException("Invalid ORB descriptor file");
            int rows=in.readInt(), columns=in.readInt(), count=in.readInt();
            if (rows < 0 || columns < 0 || count < 0 || rows != count) throw new IOException("Invalid ORB dimensions");
            float[] points = new float[count * 2]; for (int i=0;i<points.length;i++) points[i]=in.readFloat();
            int length=in.readInt(); if (length != rows * columns) throw new IOException("Invalid ORB bytes");
            byte[] descriptors=new byte[length]; in.readFully(descriptors);
            return new OrbFeatureSet(rows, columns, descriptors, points);
        }
    }
}
