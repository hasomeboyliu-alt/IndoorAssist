package com.example.indoorassist.map;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;

import java.io.IOException;
import java.io.InputStream;
import java.util.Collections;
import java.util.List;

/** Displays the supplied NB 2F PNG with navigation overlays in the same coordinate system. */
public class Nb2fMapView extends View {
    private static final MapImageCoordinateMapper IMAGE_MAPPER =
            new MapImageCoordinateMapper(-2.0, -5.5, 97.0, 22.0);
    private static final float MIN_ZOOM = 1.0f;
    private static final float MAX_ZOOM = 5.0f;

    private final Paint imagePaint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Paint routeOutlinePaint = createPaint(Color.rgb(35, 54, 63), Paint.Style.STROKE);
    private final Paint routePaint = createPaint(Color.rgb(242, 183, 32), Paint.Style.STROKE);
    private final Paint nodePaint = createPaint(Color.rgb(30, 92, 140), Paint.Style.FILL);
    private final Paint startPaint = createPaint(Color.rgb(23, 130, 83), Paint.Style.FILL);
    private final Paint destinationPaint = createPaint(Color.rgb(210, 45, 45), Paint.Style.FILL);
    private final Paint labelPaint = createPaint(Color.rgb(22, 37, 48), Paint.Style.FILL);
    private final ScaleGestureDetector scaleDetector;
    private final GestureDetector gestureDetector;

    private Bitmap floorPlan;
    private MapData mapData;
    private List<MapNode> routeNodes = Collections.emptyList();
    private String startNodeId;
    private String destinationNodeId;
    private float zoom = MIN_ZOOM;
    private float panX;
    private float panY;
    private float baseScale = 1f;
    private float baseX;
    private float baseY;

    public Nb2fMapView(Context context) {
        this(context, null);
    }

    public Nb2fMapView(Context context, AttributeSet attrs) {
        super(context, attrs);
        routePaint.setStrokeCap(Paint.Cap.ROUND);
        routePaint.setStrokeJoin(Paint.Join.ROUND);
        routeOutlinePaint.setStrokeCap(Paint.Cap.ROUND);
        routeOutlinePaint.setStrokeJoin(Paint.Join.ROUND);
        labelPaint.setTextSize(13f);
        scaleDetector = new ScaleGestureDetector(context, new ScaleListener());
        gestureDetector = new GestureDetector(context, new GestureListener());
        setContentDescription("NB 二樓可縮放地圖；可使用雙指縮放與單指拖曳。");
        setFocusable(true);
    }

    public void loadFloorPlan() throws IOException {
        try (InputStream inputStream = getContext().getAssets().open("maps/nb2f/map.png")) {
            floorPlan = BitmapFactory.decodeStream(inputStream);
        }
        if (floorPlan == null) {
            throw new IOException("Unable to decode NB 2F floor-plan image.");
        }
        invalidate();
    }

    public void setMapData(MapData mapData) {
        this.mapData = mapData;
        invalidate();
    }

    public void setRoute(Route route, String startNodeId, String destinationNodeId) {
        routeNodes = route == null ? Collections.emptyList() : route.getNodes();
        this.startNodeId = startNodeId;
        this.destinationNodeId = destinationNodeId;
        invalidate();
    }

    public void resetViewport() {
        zoom = MIN_ZOOM;
        panX = 0f;
        panY = 0f;
        invalidate();
    }

    @Override
    protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
        super.onSizeChanged(width, height, oldWidth, oldHeight);
        updateBaseTransform(width, height);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        canvas.drawColor(Color.WHITE);
        if (floorPlan == null) {
            return;
        }
        updateBaseTransform(getWidth(), getHeight());
        float totalScale = baseScale * zoom;
        canvas.save();
        canvas.translate(baseX + panX, baseY + panY);
        canvas.scale(totalScale, totalScale);
        canvas.drawBitmap(floorPlan, 0f, 0f, imagePaint);
        drawRoute(canvas, totalScale);
        drawNodes(canvas, totalScale);
        canvas.restore();
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        boolean scaled = scaleDetector.onTouchEvent(event);
        boolean gestured = gestureDetector.onTouchEvent(event);
        return scaled || gestured || super.onTouchEvent(event);
    }

    private void drawRoute(Canvas canvas, float totalScale) {
        if (routeNodes.size() < 2) {
            return;
        }
        routeOutlinePaint.setStrokeWidth(10f / totalScale);
        routePaint.setStrokeWidth(6f / totalScale);
        for (int index = 0; index < routeNodes.size() - 1; index++) {
            MapNode from = routeNodes.get(index);
            MapNode to = routeNodes.get(index + 1);
            canvas.drawLine(toImageX(from), toImageY(from), toImageX(to), toImageY(to), routeOutlinePaint);
            canvas.drawLine(toImageX(from), toImageY(from), toImageX(to), toImageY(to), routePaint);
        }
    }

    private void drawNodes(Canvas canvas, float totalScale) {
        if (mapData == null) {
            return;
        }
        float radius = 7f / totalScale;
        labelPaint.setTextSize(13f / totalScale);
        for (MapNode node : mapData.getNodes()) {
            Paint paint = node.getId().equals(startNodeId) ? startPaint
                    : node.getId().equals(destinationNodeId) ? destinationPaint : nodePaint;
            float x = toImageX(node);
            float y = toImageY(node);
            canvas.drawCircle(x, y, radius, paint);
            if (zoom >= 1.5f || node.getId().equals(startNodeId) || node.getId().equals(destinationNodeId)) {
                canvas.drawText(node.getName(), x + radius * 1.4f, y - radius * 1.2f, labelPaint);
            }
        }
    }

    private float toImageX(MapNode node) {
        return (float) IMAGE_MAPPER.toImageX(node.getX(), floorPlan.getWidth());
    }

    private float toImageY(MapNode node) {
        return (float) IMAGE_MAPPER.toImageY(node.getY(), floorPlan.getHeight());
    }

    private void updateBaseTransform(int width, int height) {
        if (floorPlan == null || width == 0 || height == 0) {
            return;
        }
        baseScale = Math.min((float) width / floorPlan.getWidth(), (float) height / floorPlan.getHeight());
        baseX = (width - floorPlan.getWidth() * baseScale) / 2f;
        baseY = (height - floorPlan.getHeight() * baseScale) / 2f;
    }

    private Paint createPaint(int color, Paint.Style style) {
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(color);
        paint.setStyle(style);
        return paint;
    }

    private class ScaleListener extends ScaleGestureDetector.SimpleOnScaleGestureListener {
        @Override
        public boolean onScale(ScaleGestureDetector detector) {
            float previousScale = baseScale * zoom;
            float nextZoom = Math.max(MIN_ZOOM, Math.min(MAX_ZOOM, zoom * detector.getScaleFactor()));
            float nextScale = baseScale * nextZoom;
            float contentX = (detector.getFocusX() - baseX - panX) / previousScale;
            float contentY = (detector.getFocusY() - baseY - panY) / previousScale;
            panX = detector.getFocusX() - baseX - contentX * nextScale;
            panY = detector.getFocusY() - baseY - contentY * nextScale;
            zoom = nextZoom;
            invalidate();
            return true;
        }
    }

    private class GestureListener extends GestureDetector.SimpleOnGestureListener {
        @Override
        public boolean onDown(MotionEvent event) {
            return true;
        }

        @Override
        public boolean onScroll(MotionEvent down, MotionEvent current, float distanceX, float distanceY) {
            if (!scaleDetector.isInProgress()) {
                panX -= distanceX;
                panY -= distanceY;
                invalidate();
            }
            return true;
        }

        @Override
        public boolean onDoubleTap(MotionEvent event) {
            resetViewport();
            return true;
        }
    }
}
