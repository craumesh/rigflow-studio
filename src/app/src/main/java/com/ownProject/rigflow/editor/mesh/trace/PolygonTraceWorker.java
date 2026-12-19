package com.ownProject.rigflow.editor.mesh.trace;

import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.math.Interpolation;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.FloatArray;
import com.badlogic.gdx.utils.ShortArray;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.geometry.PolygonGeometry;
import com.ownProject.rigflow.editor.geometry.PolygonSimplifier;
import com.ownProject.rigflow.editor.geometry.PolygonTriangulator;

public final class PolygonTraceWorker implements Runnable {
    volatile long cancelDeadline;
    private final int alphaThreshold;
    private final float padding;
    private final float complexity;
    private final float concavity;
    private final float refinement;
    private final float tolerance;
    private final int maxVertices;
    private final boolean shouldRefine;
    private final boolean shouldClip;
    private final boolean shouldCleanUp;
    final PolygonTraceListener listener;
    private PolygonTracer tracer;

    PolygonTraceWorker(PolygonTracer tracer, int alphaThreshold, float padding, float complexity, float concavity, float refinement, boolean shouldRefine, boolean shouldClip, boolean shouldCleanUp, PolygonTraceListener listener) {
        this.tracer = tracer;
        this.alphaThreshold = alphaThreshold;
        this.padding = padding;
        this.complexity = complexity;
        this.concavity = concavity;
        this.refinement = refinement;
        this.shouldRefine = shouldRefine;
        this.shouldClip = shouldClip;
        this.shouldCleanUp = shouldCleanUp;
        this.listener = listener;
        this.tolerance = refinement < 0.33 ? EditorGlobals.round(Interpolation.linear.apply(8.0f, 3.0f, refinement / 0.33f)) : 3.0f;
        this.maxVertices = refinement > 0.8 ? (int)(EditorGlobals.round(Interpolation.linear.apply(3500.0f, 6000.0f, (refinement - 0.8f) / 0.2f) / 500.0f) * 500.0f) : (refinement < 0.2 ? (int)(EditorGlobals.round(Interpolation.linear.apply(1500.0f, 3500.0f, refinement / 0.2f) / 500.0f) * 500.0f) : 3500);
    }

    public boolean isCancelled() {
        return this.cancelDeadline != 0L;
    }

    public void checkCancelled() {
        long deadline = this.cancelDeadline;
        if (deadline != 0L && System.currentTimeMillis() > deadline) {
            throw new TraceTimeoutException();
        }
    }

    @Override
    public void run() {
        Pixmap image = this.tracer.pixmap;
        if (image == null) {
            return;
        }
        if (this.isCancelled()) {
            return;
        }
        try {
            if (this.tracer.tracedAlphaThreshold != this.alphaThreshold || this.tracer.tracedPadding != this.padding || this.tracer.tracedTolerance != this.tolerance || this.tracer.tracedMaxVertices != this.maxVertices) {
                this.tracer.tracePolygon(this, image, this.alphaThreshold, this.padding, this.tolerance, this.maxVertices);
                this.checkCancelled();
            }
            float complexityCurve = Interpolation.pow2In.apply(this.complexity);
            int tracedVertices = this.tracer.tracedPolygon.size / 2;
            int vertexCap = tracedVertices / 2;
            if (vertexCap < 100) {
                vertexCap = Math.min(tracedVertices, 100);
            }
            if (vertexCap > 600) {
                vertexCap = 600;
            }
            int targetVertices = (int)Interpolation.linear.apply(3.0f, vertexCap, complexityCurve);
            if (targetVertices > this.tracer.tracedPolygon.size / 2) {
                targetVertices = Math.max(3, (int)((float)targetVertices * 0.7f));
            }
            int vertexLimit = targetVertices;
            float concavityAmount = this.concavity;
            PolygonTracer activeTracer = this.tracer;
            float currentArea;
            FloatArray result;
            if (activeTracer.isBoundsFallback) {
                result = activeTracer.tracedPolygon;
            } else if (activeTracer.tracedPolygon.size / 2 <= vertexLimit) {
                result = activeTracer.tracedPolygon;
            } else {
                System.currentTimeMillis();
                FloatArray simplified = PolygonSimplifier.simplifyToCount(activeTracer.tracedPolygon, vertexLimit, activeTracer.segmentQuadTree, true);
                float maxOffset = Math.min(50, Math.max(activeTracer.width, activeTracer.height) / 2);
                float offset = Interpolation.linear.apply(maxOffset, 0.5f, concavityAmount);
                float offsetScale = Interpolation.pow2Out.apply(1.0f, 0.25f, Math.min(1.0f, (float)vertexLimit / 250.0f));
                offset = Math.max(0.5f, offset * offsetScale);
                FloatArray grown = simplified;
                activeTracer.offsetPolygon(grown, grown, offset);
                FloatArray best = simplified = PolygonSimplifier.simplifyToCount(simplified, vertexLimit, activeTracer.segmentQuadTree, false);
                FloatArray shrunk = new FloatArray(simplified.size);
                while (activeTracer.offsetPolygon(simplified, shrunk, offset -= 1.0f) && !PolygonGeometry.intersectsAnySegment(shrunk, activeTracer.segmentQuadTree) && !PolygonGeometry.containsAnyPoint(activeTracer.tracedPolygon, shrunk, false)) {
                    if (best == simplified) {
                        best = new FloatArray(shrunk);
                        continue;
                    }
                    best.size = 0;
                    best.addAll(shrunk);
                }
                PolygonTriangulator.ensureCCW(best.items, 0, best.size);
                activeTracer.cleanUpPolygon(simplified, true);
                result = best;
            }
            FloatArray polygon = result;
            this.listener.onInitialPolygon(this, polygon);
            if (polygon != this.tracer.tracedPolygon) {
                int refineMillis = this.shouldRefine ? (int)Interpolation.pow2In.apply(300.0f, 10000.0f, this.refinement) : 0;
                if (refineMillis > 0 && !this.isCancelled()) {
                    boolean cleanUpWhileRefining = this.shouldCleanUp;
                    int passCount = refineMillis;
                    PolygonTraceWorker worker = this;
                    PolygonTracer refineTracer = this.tracer;
                    if (!refineTracer.isBoundsFallback) {
                        int cleanUpInterval = Math.max(400, passCount / 4);
                        long refineStart = System.currentTimeMillis();
                        long endTime = refineStart + (long)passCount;
                        long nextCleanUpTime = refineStart + (long)cleanUpInterval;
                        long nextUpdateTime = refineStart + 32L;
                        long minEndTime = refineStart + (int)(cleanUpInterval * 1.5f);
                        passCount = 0;
                        int cleanUpCount = 0;
                        float jitter = 0.1f;
                        PolygonTriangulator.ensureCCW(polygon.items, 0, polygon.size);
                        ShortArray triangles = refineTracer.triangulate(polygon);
                        float totalArea = PolygonGeometry.computeTriangulatedArea(polygon, triangles);
                        if (worker != null) {
                            worker.listener.onProgress(worker, polygon, totalArea, 0);
                        }
                        int stalePasses = 0;
                        while (true) {
                            ++stalePasses;
                            int refinedSize = polygon.size;
                            boolean moveSinglePoint = passCount <= 3;
                            for (int j = 0; j < refinedSize; j += 2) {
                                float nextX;
                                float curY;
                                float curX;
                                int nextIndex;
                                int curIndex;
                                PolygonTracer jitterTracer;
                                FloatArray points;
                                float jitterScale;
                                float newArea;
                                float maxJitter;
                                float oldArea;
                                float ax;
                                int triB;
                                int triA;
                                int triangleIndexCount;
                                float areaSum;
                                float nextY;
                                if (moveSinglePoint) {
                                    ShortArray nearTriangles = triangles;
                                    jitterScale = jitter;
                                    int pointIndex = j;
                                    currentArea = totalArea;
                                    points = polygon;
                                    jitterTracer = refineTracer;
                                    int size = points.size;
                                    int prevIndex = (pointIndex + size - 2) % size;
                                    curIndex = pointIndex;
                                    nextIndex = (pointIndex + 2) % size;
                                    float[] coords = points.items;
                                    float prevX = points.items[prevIndex];
                                    float prevY = coords[prevIndex + 1];
                                    curX = coords[curIndex];
                                    curY = coords[curIndex + 1];
                                    nextX = coords[nextIndex];
                                    nextY = coords[nextIndex + 1];
                                    jitterTracer.nearbyTriangles.size = 0;
                                    ShortArray sourceTriangles = nearTriangles;
                                    nearTriangles = jitterTracer.nearbyTriangles;
                                    int vertex = curIndex >> 1;
                                    FloatArray areaPoints = points;
                                    areaSum = 0.0f;
                                    float[] areaCoords = areaPoints.items;
                                    short[] triangleIndices = sourceTriangles.items;
                                    triangleIndexCount = sourceTriangles.size;
                                    for (int k = 0; k < triangleIndexCount; k += 3) {
                                        triA = triangleIndices[k];
                                        triB = triangleIndices[k + 1];
                                        short triC = triangleIndices[k + 2];
                                        if (triA != vertex && triB != vertex && triC != vertex) continue;
                                        nearTriangles.add(triA);
                                        nearTriangles.add(triB);
                                        nearTriangles.add((int)triC);
                                        ax = areaCoords[triA << 1];
                                        float ay = areaCoords[(triA << 1) + 1];
                                        float bx = areaCoords[triB << 1];
                                        float by = areaCoords[(triB << 1) + 1];
                                        float cx = areaCoords[triC << 1];
                                        float cy = areaCoords[(triC << 1) + 1];
                                        areaSum += PolygonTriangulator.triangleArea(ax, ay, bx, by, cx, cy);
                                    }
                                    oldArea = areaSum;
                                    maxJitter = jitterScale * (float)Math.sqrt(Math.max(Vector2.len2(prevX - curX, prevY - curY), Vector2.len2(curX - nextX, curY - nextY)));
                                    coords[curIndex] = curX + MathUtils.random(-maxJitter, maxJitter);
                                    coords[curIndex + 1] = curY + MathUtils.random(-maxJitter, maxJitter);
                                    newArea = PolygonGeometry.computeTriangulatedArea(points, jitterTracer.nearbyTriangles);
                                    float resultArea;
                                    if (newArea < oldArea && !PolygonGeometry.intersectsAnySegment(points, jitterTracer.segmentQuadTree) && PolygonGeometry.containsAnyPoint(points, jitterTracer.tracedPolygon, false) && !PolygonGeometry.isSelfIntersecting(points)) {
                                        resultArea = currentArea - oldArea + newArea;
                                    } else {
                                        coords[curIndex] = curX;
                                        coords[curIndex + 1] = curY;
                                        resultArea = currentArea;
                                    }
                                    curX = resultArea;
                                } else {
                                    ShortArray triangleList = triangles;
                                    jitterScale = jitter;
                                    int centerIndex = j;
                                    currentArea = totalArea;
                                    points = polygon;
                                    jitterTracer = refineTracer;
                                    int pointsSize = points.size;
                                    int prevPrevIndex = (centerIndex + pointsSize - 4) % pointsSize;
                                    curIndex = (centerIndex + pointsSize - 2) % pointsSize;
                                    nextIndex = centerIndex;
                                    int followingIndex = (centerIndex + 2) % pointsSize;
                                    centerIndex = (centerIndex + 4) % pointsSize;
                                    float[] pointCoords = points.items;
                                    curX = points.items[prevPrevIndex];
                                    curY = pointCoords[prevPrevIndex + 1];
                                    nextX = pointCoords[curIndex];
                                    nextY = pointCoords[curIndex + 1];
                                    oldArea = pointCoords[nextIndex];
                                    maxJitter = pointCoords[nextIndex + 1];
                                    newArea = pointCoords[followingIndex];
                                    float followingY = pointCoords[followingIndex + 1];
                                    float farX = pointCoords[centerIndex];
                                    float farY = pointCoords[centerIndex + 1];
                                    jitterTracer.nearbyTriangles.size = 0;
                                    ShortArray nearbyTriangles = jitterTracer.nearbyTriangles;
                                    triB = followingIndex >> 1;
                                    triA = nextIndex >> 1;
                                    triangleIndexCount = curIndex >> 1;
                                    FloatArray floatArray = points;
                                    ax = 0.0f;
                                    float[] vertexCoords = floatArray.items;
                                    short[] triangleIndexArray = triangleList.items;
                                    int indexCount = triangleList.size;
                                    for (int k = 0; k < indexCount; k += 3) {
                                        short ia = triangleIndexArray[k];
                                        short ib = triangleIndexArray[k + 1];
                                        short ic = triangleIndexArray[k + 2];
                                        if (ia != triangleIndexCount && ib != triangleIndexCount && ic != triangleIndexCount && ia != triA && ib != triA && ic != triA && ia != triB && ib != triB && ic != triB) continue;
                                        nearbyTriangles.add((int)ia);
                                        nearbyTriangles.add((int)ib);
                                        nearbyTriangles.add((int)ic);
                                        float x1 = vertexCoords[ia << 1];
                                        float y1 = vertexCoords[(ia << 1) + 1];
                                        float x2 = vertexCoords[ib << 1];
                                        float y2 = vertexCoords[(ib << 1) + 1];
                                        float x3 = vertexCoords[ic << 1];
                                        float y3 = vertexCoords[(ic << 1) + 1];
                                        ax += PolygonTriangulator.triangleArea(x1, y1, x2, y2, x3, y3);
                                    }
                                    float previousArea = ax;
                                    areaSum = jitterScale * (float)Math.sqrt(Math.max(Vector2.len2(curX - nextX, curY - nextY), Vector2.len2(nextX - oldArea, nextY - maxJitter)));
                                    pointCoords[curIndex] = nextX + MathUtils.random(-areaSum, areaSum);
                                    pointCoords[curIndex + 1] = nextY + MathUtils.random(-areaSum, areaSum);
                                    areaSum = jitterScale * (float)Math.sqrt(Math.max(Vector2.len2(nextX - oldArea, nextY - maxJitter), Vector2.len2(oldArea - newArea, maxJitter - followingY)));
                                    pointCoords[nextIndex] = oldArea + MathUtils.random(-areaSum, areaSum);
                                    pointCoords[nextIndex + 1] = maxJitter + MathUtils.random(-areaSum, areaSum);
                                    areaSum = jitterScale * (float)Math.sqrt(Math.max(Vector2.len2(oldArea - newArea, maxJitter - followingY), Vector2.len2(newArea - farX, followingY - farY)));
                                    pointCoords[followingIndex] = newArea + MathUtils.random(-areaSum, areaSum);
                                    pointCoords[followingIndex + 1] = followingY + MathUtils.random(-areaSum, areaSum);
                                    float updatedArea = PolygonGeometry.computeTriangulatedArea(points, jitterTracer.nearbyTriangles);
                                    if (!(updatedArea < previousArea && !PolygonGeometry.intersectsAnySegment(points, jitterTracer.segmentQuadTree) && PolygonGeometry.containsAnyPoint(points, jitterTracer.tracedPolygon, false) && !PolygonGeometry.isSelfIntersecting(points))) {
                                        pointCoords[curIndex] = nextX;
                                        pointCoords[curIndex + 1] = nextY;
                                        pointCoords[nextIndex] = oldArea;
                                        pointCoords[nextIndex + 1] = maxJitter;
                                        pointCoords[followingIndex] = newArea;
                                        pointCoords[followingIndex + 1] = followingY;
                                        curX = currentArea;
                                    }
                                }
                                if (curX == totalArea) continue;
                                totalArea = curX;
                                stalePasses = 0;
                            }
                            ++passCount;
                            long now = System.currentTimeMillis();
                            if (now > nextCleanUpTime && cleanUpWhileRefining) {
                                nextCleanUpTime = now + (long)cleanUpInterval;
                                stalePasses = 0;
                                refinedSize = polygon.size;
                                refineTracer.cleanUpPolygon(polygon, cleanUpCount == 0 || endTime - now > (long)(cleanUpInterval + 100));
                                if (refinedSize != polygon.size) {
                                    triangles = refineTracer.triangulate(polygon);
                                }
                                ++cleanUpCount;
                            } else if (now > nextUpdateTime) {
                                nextUpdateTime = now + 32L;
                                if (worker != null) {
                                    if (worker.isCancelled()) break;
                                    worker.listener.onProgress(worker, polygon, totalArea, passCount);
                                }
                            }
                            if (stalePasses > 25000 && now > minEndTime || now > endTime) break;
                            if (stalePasses == 10000) {
                                jitter = 0.2f;
                                continue;
                            }
                            jitter = Math.max(jitter - 2.0E-4f, 0.025f);
                        }
                    }
                }
                if (this.shouldClip) {
                    this.tracer.clipToBounds(polygon);
                }
                if (this.shouldCleanUp) {
                    this.tracer.cleanUpPolygon(polygon, false);
                }
            }
            ShortArray finalTriangles = this.tracer.triangulate(polygon);
            float finalArea = PolygonGeometry.computeTriangulatedArea(polygon, finalTriangles);
            this.listener.onComplete(this, polygon, finalArea);
        }
        catch (TraceTimeoutException ignored) {
            // the trace was cancelled: there is nothing to report
        }
        catch (Throwable e) {
            this.listener.onError(this, e);
        }
        finally {
        }
    }

    static final class TraceTimeoutException extends RuntimeException {
    }
}
