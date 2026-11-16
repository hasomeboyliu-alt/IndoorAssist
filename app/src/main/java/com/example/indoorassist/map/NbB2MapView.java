package com.example.indoorassist.map;

import android.annotation.SuppressLint;
import android.content.Context;
import android.util.AttributeSet;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;

/**
 * Displays the authoritative SVG directly. Empty SVG groups reserve map-coordinate-aligned
 * location, route, and annotation layers for later phases; this class draws none of them.
 */
public final class NbB2MapView extends FrameLayout {
    private static final String FLOOR_PLAN_URL = "file:///android_asset/maps/nb_b2/floorplan.svg";
    private final WebView webView;

    public NbB2MapView(Context context) {
        this(context, null);
    }

    public NbB2MapView(Context context, AttributeSet attrs) {
        super(context, attrs);
        webView = createWebView(context);
        addView(webView, new FrameLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        setContentDescription("NB B2 可縮放地圖；可使用雙指縮放與單指拖曳。");
        setFocusable(true);
    }

    @SuppressLint("SetJavaScriptEnabled")
    private WebView createWebView(Context context) {
        WebView view = new WebView(context);
        WebSettings settings = view.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setBuiltInZoomControls(false);
        settings.setDisplayZoomControls(false);
        settings.setLoadWithOverviewMode(true);
        settings.setUseWideViewPort(true);
        view.setBackgroundColor(android.graphics.Color.WHITE);
        view.setOverScrollMode(OVER_SCROLL_NEVER);
        view.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageFinished(WebView completedView, String url) {
                super.onPageFinished(completedView, url);
                installViewportController();
            }
        });
        return view;
    }

    public void loadFloorPlan() {
        webView.loadUrl(FLOOR_PLAN_URL);
    }

    public void resetViewport() {
        webView.evaluateJavascript(
                "window.nbB2MapController && window.nbB2MapController.reset();", null);
    }

    /** Explicit controls make zoom available even when a device gesture is intercepted. */
    public void zoomIn() {
        webView.evaluateJavascript(
                "window.nbB2MapController && window.nbB2MapController.zoom(0.7);", null);
    }

    public void zoomOut() {
        webView.evaluateJavascript(
                "window.nbB2MapController && window.nbB2MapController.zoom(1.4);", null);
    }

    private void installViewportController() {
        String script = "(function(){"
                + "const svg=document.documentElement;"
                + "if(!svg||svg.dataset.nbB2ControllerInstalled){return;}"
                + "svg.dataset.nbB2ControllerInstalled='true';"
                + "svg.setAttribute('width','100%');svg.setAttribute('height','100%');"
                + "svg.setAttribute('preserveAspectRatio','xMidYMid meet');"
                + "const initial={x:-2,y:-8,w:97,h:28.5};let box={...initial};"
                + "const ns='http://www.w3.org/2000/svg';"
                + "['locationLayer','routeLayer','annotationLayer'].forEach(function(id){"
                + "const group=document.createElementNS(ns,'g');group.setAttribute('id',id);"
                + "group.setAttribute('pointer-events','none');svg.appendChild(group);});"
                + "function apply(){svg.setAttribute('viewBox',box.x+' '+box.y+' '+box.w+' '+box.h);}"
                + "function point(event){return {x:event.clientX,y:event.clientY};}"
                + "const points=new Map();let lastDistance=0,lastBox=null;svg.style.touchAction='none';"
                + "svg.addEventListener('pointerdown',function(event){svg.setPointerCapture(event.pointerId);points.set(event.pointerId,point(event));"
                + "if(points.size===2){const values=Array.from(points.values());lastDistance=Math.hypot(values[0].x-values[1].x,values[0].y-values[1].y);lastBox={...box};}event.preventDefault();});"
                + "svg.addEventListener('pointermove',function(event){if(!points.has(event.pointerId)){return;}const previous=points.get(event.pointerId),next=point(event);points.set(event.pointerId,next);"
                + "if(points.size===1){box.x-=(next.x-previous.x)/svg.clientWidth*box.w;box.y-=(next.y-previous.y)/svg.clientHeight*box.h;apply();}"
                + "else if(points.size===2){const values=Array.from(points.values());const distance=Math.hypot(values[0].x-values[1].x,values[0].y-values[1].y);if(lastDistance>0){const factor=Math.max(1,Math.min(5,lastDistance/distance));box.w=lastBox.w*factor;box.h=lastBox.h*factor;apply();}}event.preventDefault();});"
                + "function end(event){points.delete(event.pointerId);if(points.size<2){lastDistance=0;lastBox=null;}}"
                + "svg.addEventListener('pointerup',end);svg.addEventListener('pointercancel',end);"
                + "function zoom(factor){const cx=box.x+box.w/2,cy=box.y+box.h/2;"
                + "const width=Math.max(initial.w/5,Math.min(initial.w*5,box.w*factor));"
                + "const height=Math.max(initial.h/5,Math.min(initial.h*5,box.h*factor));"
                + "box={x:cx-width/2,y:cy-height/2,w:width,h:height};apply();}"
                + "window.nbB2MapController={reset:function(){box={...initial};apply();},zoom:zoom};apply();"
                + "})();";
        webView.evaluateJavascript(script, null);
    }
}
