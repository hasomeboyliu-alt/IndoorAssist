package com.example.indoorassist.ar;

import android.opengl.GLES11Ext;
import android.opengl.GLES20;
import android.opengl.GLSurfaceView;
import android.view.Surface;

import com.google.ar.core.Coordinates2d;
import com.google.ar.core.Frame;
import com.google.ar.core.Session;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;

import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

public class ARCameraPreviewRenderer implements GLSurfaceView.Renderer {
    public interface FrameCallback {
        void onFrame(Frame frame);

        void onRendererError(Exception exception);
    }

    private static final String VERTEX_SHADER =
            "attribute vec4 a_Position;\n" +
            "attribute vec2 a_TexCoord;\n" +
            "varying vec2 v_TexCoord;\n" +
            "void main() {\n" +
            "  gl_Position = a_Position;\n" +
            "  v_TexCoord = a_TexCoord;\n" +
            "}\n";

    private static final String FRAGMENT_SHADER =
            "#extension GL_OES_EGL_image_external : require\n" +
            "precision mediump float;\n" +
            "uniform samplerExternalOES u_Texture;\n" +
            "varying vec2 v_TexCoord;\n" +
            "void main() {\n" +
            "  gl_FragColor = texture2D(u_Texture, v_TexCoord);\n" +
            "}\n";

    private static final float[] QUAD_COORDS = {
            -1.0f, -1.0f,
            1.0f, -1.0f,
            -1.0f, 1.0f,
            1.0f, 1.0f
    };

    private static final float[] DEFAULT_TEXTURE_COORDS = {
            0.0f, 1.0f,
            1.0f, 1.0f,
            0.0f, 0.0f,
            1.0f, 0.0f
    };

    private final FrameCallback frameCallback;
    private final FloatBuffer quadBuffer;
    private final FloatBuffer textureBuffer;

    private Session session;
    private int textureId = -1;
    private int program;
    private int positionAttribute;
    private int textureCoordinateAttribute;
    private int textureUniform;
    private int viewportWidth;
    private int viewportHeight;
    private volatile int displayRotation = Surface.ROTATION_0;
    private volatile int displayWidth;
    private volatile int displayHeight;
    private int appliedDisplayRotation = -1;
    private int appliedDisplayWidth = -1;
    private int appliedDisplayHeight = -1;
    private boolean textureCoordinatesDirty = true;

    public ARCameraPreviewRenderer(FrameCallback frameCallback) {
        this.frameCallback = frameCallback;
        quadBuffer = createFloatBuffer(QUAD_COORDS);
        textureBuffer = createFloatBuffer(DEFAULT_TEXTURE_COORDS);
    }

    public void setSession(Session session) {
        this.session = session;
        appliedDisplayRotation = -1;
        appliedDisplayWidth = -1;
        appliedDisplayHeight = -1;
        textureCoordinatesDirty = true;
        if (session != null && textureId != -1) {
            session.setCameraTextureName(textureId);
        }
    }

    /**
     * Supplies the current Android display rotation and this GLSurfaceView's measured size.
     * The values are applied on the GL thread immediately before {@link Session#update()}.
     */
    public void setDisplayGeometry(int rotation, int width, int height) {
        if (width <= 0 || height <= 0) {
            return;
        }
        displayRotation = rotation;
        displayWidth = width;
        displayHeight = height;
    }

    @Override
    public void onSurfaceCreated(GL10 gl, EGLConfig config) {
        GLES20.glClearColor(0f, 0f, 0f, 1f);
        textureId = createExternalTexture();
        program = createProgram(VERTEX_SHADER, FRAGMENT_SHADER);
        positionAttribute = GLES20.glGetAttribLocation(program, "a_Position");
        textureCoordinateAttribute = GLES20.glGetAttribLocation(program, "a_TexCoord");
        textureUniform = GLES20.glGetUniformLocation(program, "u_Texture");
        textureCoordinatesDirty = true;
        if (session != null) {
            session.setCameraTextureName(textureId);
        }
    }

    @Override
    public void onSurfaceChanged(GL10 gl, int width, int height) {
        viewportWidth = width;
        viewportHeight = height;
        GLES20.glViewport(0, 0, width, height);
        textureCoordinatesDirty = true;
    }

    @Override
    public void onDrawFrame(GL10 gl) {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT | GLES20.GL_DEPTH_BUFFER_BIT);
        if (session == null || textureId == -1) {
            return;
        }

        try {
            updateDisplayGeometry();
            Frame frame = session.update();
            updateTextureCoordinates(frame);
            drawCameraBackground();
            frameCallback.onFrame(frame);
        } catch (Exception exception) {
            frameCallback.onRendererError(exception);
        }
    }

    private void updateDisplayGeometry() {
        int width = displayWidth > 0 ? displayWidth : viewportWidth;
        int height = displayHeight > 0 ? displayHeight : viewportHeight;
        if (width <= 0 || height <= 0) {
            return;
        }
        if (displayRotation != appliedDisplayRotation
                || width != appliedDisplayWidth || height != appliedDisplayHeight) {
            session.setDisplayGeometry(displayRotation, width, height);
            appliedDisplayRotation = displayRotation;
            appliedDisplayWidth = width;
            appliedDisplayHeight = height;
            textureCoordinatesDirty = true;
        }
    }

    private void updateTextureCoordinates(Frame frame) {
        if (!textureCoordinatesDirty && !frame.hasDisplayGeometryChanged()) {
            return;
        }
        float[] textureCoordinates = new float[QUAD_COORDS.length];
        frame.transformCoordinates2d(
                Coordinates2d.OPENGL_NORMALIZED_DEVICE_COORDINATES,
                QUAD_COORDS,
                Coordinates2d.TEXTURE_NORMALIZED,
                textureCoordinates
        );
        textureBuffer.position(0);
        textureBuffer.put(textureCoordinates);
        textureBuffer.position(0);
        textureCoordinatesDirty = false;
    }

    private void drawCameraBackground() {
        GLES20.glDisable(GLES20.GL_DEPTH_TEST);
        GLES20.glUseProgram(program);

        GLES20.glActiveTexture(GLES20.GL_TEXTURE0);
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, textureId);
        GLES20.glUniform1i(textureUniform, 0);

        quadBuffer.position(0);
        GLES20.glVertexAttribPointer(
                positionAttribute,
                2,
                GLES20.GL_FLOAT,
                false,
                0,
                quadBuffer
        );
        GLES20.glEnableVertexAttribArray(positionAttribute);

        textureBuffer.position(0);
        GLES20.glVertexAttribPointer(
                textureCoordinateAttribute,
                2,
                GLES20.GL_FLOAT,
                false,
                0,
                textureBuffer
        );
        GLES20.glEnableVertexAttribArray(textureCoordinateAttribute);

        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4);
        GLES20.glDisableVertexAttribArray(positionAttribute);
        GLES20.glDisableVertexAttribArray(textureCoordinateAttribute);
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, 0);
    }

    private int createExternalTexture() {
        int[] textures = new int[1];
        GLES20.glGenTextures(1, textures, 0);
        int id = textures[0];
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, id);
        GLES20.glTexParameteri(
                GLES11Ext.GL_TEXTURE_EXTERNAL_OES,
                GLES20.GL_TEXTURE_MIN_FILTER,
                GLES20.GL_LINEAR
        );
        GLES20.glTexParameteri(
                GLES11Ext.GL_TEXTURE_EXTERNAL_OES,
                GLES20.GL_TEXTURE_MAG_FILTER,
                GLES20.GL_LINEAR
        );
        GLES20.glTexParameteri(
                GLES11Ext.GL_TEXTURE_EXTERNAL_OES,
                GLES20.GL_TEXTURE_WRAP_S,
                GLES20.GL_CLAMP_TO_EDGE
        );
        GLES20.glTexParameteri(
                GLES11Ext.GL_TEXTURE_EXTERNAL_OES,
                GLES20.GL_TEXTURE_WRAP_T,
                GLES20.GL_CLAMP_TO_EDGE
        );
        return id;
    }

    private int createProgram(String vertexSource, String fragmentSource) {
        int vertexShader = loadShader(GLES20.GL_VERTEX_SHADER, vertexSource);
        int fragmentShader = loadShader(GLES20.GL_FRAGMENT_SHADER, fragmentSource);
        int shaderProgram = GLES20.glCreateProgram();
        GLES20.glAttachShader(shaderProgram, vertexShader);
        GLES20.glAttachShader(shaderProgram, fragmentShader);
        GLES20.glLinkProgram(shaderProgram);
        return shaderProgram;
    }

    private int loadShader(int shaderType, String source) {
        int shader = GLES20.glCreateShader(shaderType);
        GLES20.glShaderSource(shader, source);
        GLES20.glCompileShader(shader);
        return shader;
    }

    private FloatBuffer createFloatBuffer(float[] values) {
        ByteBuffer byteBuffer = ByteBuffer.allocateDirect(values.length * 4);
        byteBuffer.order(ByteOrder.nativeOrder());
        FloatBuffer floatBuffer = byteBuffer.asFloatBuffer();
        floatBuffer.put(values);
        floatBuffer.position(0);
        return floatBuffer;
    }
}
