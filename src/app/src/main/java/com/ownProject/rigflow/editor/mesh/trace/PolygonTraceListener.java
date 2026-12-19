package com.ownProject.rigflow.editor.mesh.trace;
import com.badlogic.gdx.utils.FloatArray;

public class PolygonTraceListener {
    public void onInitialPolygon(PolygonTraceWorker worker, FloatArray polygon) {
    }

    public void onProgress(PolygonTraceWorker worker, FloatArray polygon, float score, int iteration) {
    }

    public void onComplete(PolygonTraceWorker worker, FloatArray polygon, float score) {
    }

    public void onError(PolygonTraceWorker worker, Throwable throwable) {
    }
}

