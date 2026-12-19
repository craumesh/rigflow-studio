package com.ownProject.rigflow.editor.lib.poly2tri;

import java.util.ArrayList;
import java.util.List;

public abstract class DelaunayTriangulatorBase {
    private TriangulationDebugContext debugContext;
    private boolean debugEnabled = false;
    protected ArrayList<DelaunayTriangle> triangles = new ArrayList<>();
    protected ArrayList<DelaunayPoint> points = new ArrayList<>(200);
    private TriangulationMode triangulationMode;
    protected Triangulatable triangulationUnit;
    private boolean terminated = false;
    private boolean waitUntilNotified;
    private int stepTime = -1;
    public int stepCount = 0;

    public abstract TriangulationAlgorithm getAlgorithm();

    public void prepareTriangulation(Triangulatable triangulatable) {
        this.triangulationUnit = triangulatable;
        this.triangulationMode = triangulatable.getTriangulationMode();
        triangulatable.prepareTriangulation(this);
    }

    public abstract TriangulationConstraint newConstraint(DelaunayPoint pointA, DelaunayPoint pointB);

    public final void addToList(DelaunayTriangle triangle) {
        this.triangles.add(triangle);
    }

    public final List<DelaunayPoint> getPoints() {
        return this.points;
    }

    public final synchronized void update() {
        if (this.debugEnabled) {
            try {
                synchronized (this) {
                    ++this.stepCount;
                    if (this.stepTime > 0) {
                        this.wait(this.stepTime);
                        if (this.waitUntilNotified) {
                            this.wait();
                        }
                    } else {
                        this.wait();
                    }
                    this.waitUntilNotified = false;
                }
            }
            catch (InterruptedException e) {
                this.update();
            }
        }
        if (this.terminated) {
            throw new RuntimeException("Triangulation process terminated before completion");
        }
    }

    public void clear() {
        this.points.clear();
        this.terminated = false;
        if (this.debugContext != null) {
            this.debugContext.clear();
        }
        this.stepCount = 0;
    }

    public final TriangulationMode getTriangulationMode() {
        return this.triangulationMode;
    }

    public final boolean isDebugEnabled() {
        return this.debugEnabled;
    }

    public final TriangulationDebugContext getDebugContext() {
        return this.debugContext;
    }

    public final void addPoints(List<DelaunayPoint> newPoints) {
        this.points.addAll(newPoints);
    }
}

