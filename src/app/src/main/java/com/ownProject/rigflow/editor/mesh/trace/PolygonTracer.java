package com.ownProject.rigflow.editor.mesh.trace;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.FloatArray;
import com.badlogic.gdx.utils.IntArray;
import com.badlogic.gdx.utils.IntMap;
import com.badlogic.gdx.utils.ShortArray;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.geometry.GridPoint;
import com.ownProject.rigflow.editor.geometry.PolygonClipper;
import com.ownProject.rigflow.editor.geometry.PolygonGeometry;
import com.ownProject.rigflow.editor.geometry.PolygonLoop;
import com.ownProject.rigflow.editor.geometry.PolygonSimplifier;
import com.ownProject.rigflow.editor.geometry.PolygonTriangulator;
import com.ownProject.rigflow.editor.geometry.SegmentQuadTree;
import com.ownProject.rigflow.editor.images.ImageIoUtils;
import com.ownProject.rigflow.editor.lib.clipper.ClipperEndType;
import com.ownProject.rigflow.editor.lib.clipper.ClipperOffset;
import com.ownProject.rigflow.editor.lib.clipper.ClipperOffsetJoinType;
import com.ownProject.rigflow.editor.lib.clipper.ClipperPath;
import com.ownProject.rigflow.editor.lib.clipper.ClipperPaths;
import com.ownProject.rigflow.editor.lib.poly2tri.ConstrainedTriangulator;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.TreeSet;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ThreadPoolExecutor;

public class PolygonTracer {
    public final ThreadPoolExecutor threadPoolExecutor = EditorGlobals.createThreadPool(1, 300, "PolygonTracer", true, true);
    private PolygonTraceWorker currentWorker;
    Pixmap pixmap;
    public int width;
    public int height;
    private FloatArray boundsPolygon = new FloatArray(8);
    boolean isBoundsFallback;
    private int traceMillis;
    int tracedAlphaThreshold;
    int tracedMaxVertices;
    float tracedTolerance;
    float tracedPadding;
    FloatArray tracedPolygon;
    SegmentQuadTree segmentQuadTree;
    private final ConstrainedTriangulator constrainedTriangulator = new ConstrainedTriangulator();
    final ShortArray nearbyTriangles = new ShortArray();
    private final IntArray edgeIndices = new IntArray(64);

    public PolygonTracer(Pixmap image) {
        this.reset();
        this.setPixmap(image);
    }

    public PolygonTracer(FileHandle imageFile) {
        this.reset();
        CountDownLatch latch = new CountDownLatch(1);
        this.threadPoolExecutor.execute(new Runnable() {
            @Override
            public void run() {
                latch.countDown();
                try {
                    setPixmap(ImageIoUtils.readPixmap(imageFile.read()));
                }
                catch (Throwable e) {
                    String message = e.getMessage();
                    if (message != null && message.contains("File not found")) {
                        EditorGlobals.logError("Image file not found: " + imageFile.path());
                    } else {
                        EditorGlobals.logError("Unable to read image file: " + imageFile.path(), e);
                    }
                    onImageLoadFailed();
                }
            }
        });
        try {
            latch.await();
        }
        catch (InterruptedException ignored) {
            // interrupted while waiting for the image: carry on with whatever was loaded
        }
    }

    protected void onImageLoadFailed() {
    }

    final void setPixmap(Pixmap image) {
        this.pixmap = image;
        this.width = image.getWidth();
        this.height = image.getHeight();
        this.boundsPolygon.size = 0;
        this.boundsPolygon.add(0.0f, 0.0f, this.width, 0.0f);
        this.boundsPolygon.add(this.width, this.height, 0.0f, this.height);
    }

    public final void tracePolygon(PolygonTraceWorker worker, Pixmap image, int alphaThreshold, float padding, float tolerance, int maxVertices) {
        this.tracedAlphaThreshold = -1;
        this.tracedTolerance = -1.0f;
        this.tracedMaxVertices = -1;
        this.tracedPadding = -1.0f;
        this.segmentQuadTree = null;
        this.traceMillis = 0;
        this.isBoundsFallback = false;
        long startTime = System.currentTimeMillis();
        int threshold = alphaThreshold;
        int imageWidth = image.getWidth();
        int imageHeight = image.getHeight();
        ArrayList<GridPoint> edgePoints = new ArrayList<GridPoint>();
        int[][] pointIndices = new int[imageWidth + 1][imageHeight + 1];
        for (int[] columnIndices : pointIndices) {
            Arrays.fill(columnIndices, -1);
        }
        for (int gridY = 0; gridY < imageHeight + 1; ++gridY) {
            for (int gridX = 0; gridX < imageWidth + 1; ++gridX) {
                int cellY = gridY;
                int cellX = gridX;
                int minAlpha = threshold;
                boolean isOpaqueHere = PolygonTraceUtils.isOpaque(image, minAlpha, cellX, cellY);
                boolean isOpaqueAbove = PolygonTraceUtils.isOpaque(image, minAlpha, cellX, cellY - 1);
                boolean isOpaqueAboveLeft = PolygonTraceUtils.isOpaque(image, minAlpha, cellX - 1, cellY - 1);
                boolean isOpaqueLeft = PolygonTraceUtils.isOpaque(image, minAlpha, cellX - 1, cellY);
                if (!isOpaqueHere && !isOpaqueAbove && !isOpaqueAboveLeft && !isOpaqueLeft || isOpaqueHere && isOpaqueAbove && isOpaqueAboveLeft && isOpaqueLeft) continue;
                pointIndices[gridX][gridY] = edgePoints.size();
                edgePoints.add(new GridPoint(gridX, gridY));
            }
        }
        TreeSet<GridPoint> remainingPoints = new TreeSet<GridPoint>();
        remainingPoints.addAll(edgePoints);
        ArrayList<PolygonLoop> loops = new ArrayList<PolygonLoop>();
        while (!remainingPoints.isEmpty()) {
            GridPoint startPoint = remainingPoints.pollFirst();
            int pointIndex = pointIndices[(int)startPoint.x][(int)startPoint.y];
            int startIndex = pointIndex;
            int direction = TraceDirection.DOWN;
            IntMap<TreeSet> rowCrossings = new IntMap<>();
            FloatArray loopPoints = new FloatArray();
            PolygonLoop loop = new PolygonLoop();
            loop.vertices = loopPoints;
            loops.add(loop);
            int[] directions = TraceDirection.values();
            int minY = Integer.MAX_VALUE;
            int maxY = Integer.MIN_VALUE;
            do {
                GridPoint point = edgePoints.get(pointIndex);
                float px = point.x;
                float py = point.y;
                int column = (int)px;
                int row = (int)py;
                minY = Math.min(minY, row);
                maxY = Math.max(maxY, row);
                remainingPoints.remove(point);
                if (loopPoints.size > 2 && py == loopPoints.get(loopPoints.size - 1) && py == loopPoints.get(loopPoints.size - 3)) {
                    loopPoints.set(loopPoints.size - 2, px);
                } else {
                    loopPoints.add(px, py);
                }
                for (int step = directions.length; step < directions.length << 1; ++step) {
                    int nextDirection = directions[(step + (direction - 1) - 1) % directions.length];
                    pointIndex = -1;
                    GridPoint crossing = null;
                    switch (nextDirection) {
                        case TraceDirection.LEFT:
                            if (px > 0.0f && PolygonTraceUtils.isBoundaryEdge(image, threshold, column, row, column - 1, row)) {
                                pointIndex = pointIndices[column - 1][row];
                            }
                            break;
                        case TraceDirection.DOWN:
                            if (py > 0.0f && PolygonTraceUtils.isBoundaryEdge(image, threshold, column, row, column, row - 1)) {
                                pointIndex = pointIndices[column][row - 1];
                                crossing = new GridPoint(px, py - 1.0f);
                            }
                            break;
                        case TraceDirection.RIGHT:
                            if (px < imageWidth && PolygonTraceUtils.isBoundaryEdge(image, threshold, column, row, column + 1, row)) {
                                pointIndex = pointIndices[column + 1][row];
                            }
                            break;
                        case TraceDirection.UP:
                            if (py < imageHeight && PolygonTraceUtils.isBoundaryEdge(image, threshold, column, row, column, row + 1)) {
                                pointIndex = pointIndices[column][row + 1];
                                crossing = new GridPoint(px, py);
                            }
                            break;
                    }
                    if (pointIndex != -1) {
                        direction = nextDirection;
                        if (crossing == null) break;
                        TreeSet<GridPoint> rowSet = (TreeSet<GridPoint>)rowCrossings.get((int)crossing.y);
                        if (rowSet == null) {
                            rowSet = new TreeSet<GridPoint>();
                            rowCrossings.put((int)crossing.y, rowSet);
                        }
                        rowSet.add(crossing);
                        break;
                    }
                }
                if (pointIndex == -1) {
                    throw new IllegalStateException();
                }
            } while (pointIndex != startIndex);
            for (int row = minY; row < maxY; ++row) {
                TreeSet<GridPoint> crossings = rowCrossings.get(row);
                if (crossings.size() % 2 != 0) {
                    throw new Error();
                }
                ArrayList<GridPoint> sortedCrossings = new ArrayList<>(crossings);
                for (int pairIndex = 0; pairIndex < sortedCrossings.size(); pairIndex += 2) {
                    GridPoint leftCrossing = sortedCrossings.get(pairIndex);
                    GridPoint rightCrossing = sortedCrossings.get(pairIndex + 1);
                    while (leftCrossing.x <= rightCrossing.x) {
                        remainingPoints.remove(leftCrossing);
                        leftCrossing.x += 1.0f;
                    }
                }
            }
        }
        int index = 0;
        int loopCount = loops.size();
        while (index < loopCount) {
            PolygonLoop currentLoop = loops.get(index);
            FloatArray loopCoords = currentLoop.vertices;
            float[] coords = loopCoords.items;
            FloatArray filtered = new FloatArray(loopCoords.size);
            filtered.add(coords[0], coords[1]);
            float prev = coords[0];
            int loopSize = loopCoords.size;
            for (int coordIndex = 2; coordIndex < loopSize; coordIndex += 2) {
                float current = coords[coordIndex];
                float next = coords[(coordIndex + 2) % loopSize];
                if (prev == current && current == next) continue;
                prev = coords[coordIndex + 1];
                filtered.add(current, prev);
                prev = current;
            }
            if (!filtered.isEmpty()) {
                currentLoop.vertices = filtered;
            } else {
                loops.remove(index);
                --loopCount;
            }
            ++index;
        }
        List<PolygonLoop> loopList = loops;
        if (worker != null) {
            worker.checkCancelled();
        }
        for (threshold = 0; threshold < loopList.size(); ++threshold) {
            PolygonLoop simplifiedLoop = loopList.get(threshold);
            simplifiedLoop.vertices = PolygonSimplifier.simplify(simplifiedLoop.vertices, tolerance);
        }
        System.currentTimeMillis();
        FloatArray polygon = PolygonTraceUtils.mergePolygonLoops(loopList, worker);
        if (polygon.size < 6) {
            polygon.size = 0;
            polygon.addAll(this.boundsPolygon);
            this.isBoundsFallback = true;
        }
        System.currentTimeMillis();
        float currentTolerance = tolerance;
        for (int attempt = 0; attempt < 11; ++attempt) {
            polygon = PolygonSimplifier.simplify(polygon, currentTolerance);
            if (polygon.size >> 1 <= maxVertices) break;
            currentTolerance += (float)(2 + (attempt << 1));
        }
        this.offsetPolygon(polygon, polygon, 0.01f);
        this.offsetPolygon(polygon, polygon, padding);
        this.clipToBounds(polygon);
        polygon.shrink();
        this.tracedPolygon = polygon;
        System.currentTimeMillis();
        this.segmentQuadTree = new SegmentQuadTree(-10.0f, -10.0f, this.width + 20, this.height + 20);
        float[] polygonCoords = polygon.items;
        int lastIndex = polygon.size - 2;
        float prevX = polygonCoords[lastIndex];
        float prevY = polygonCoords[lastIndex + 1];
        for (int segmentIndex = 0; segmentIndex <= lastIndex; segmentIndex += 2) {
            float curX = polygonCoords[segmentIndex];
            float curY = polygonCoords[segmentIndex + 1];
            float startY = prevY;
            prevY = prevX;
            SegmentQuadTree quadTree = this.segmentQuadTree;
            if (SegmentQuadTree.isInsideRect(prevY, startY, curX, curY, quadTree.boundsX, quadTree.boundsY, quadTree.boundsWidth, quadTree.boundsHeight)) {
                quadTree.addSegment(prevY, startY, curX, curY);
            }
            prevX = curX;
            prevY = curY;
        }
        this.tracedAlphaThreshold = alphaThreshold;
        this.tracedTolerance = tolerance;
        this.tracedPadding = padding;
        this.tracedMaxVertices = maxVertices;
        this.traceMillis = (int)(System.currentTimeMillis() - startTime);
    }

    final boolean offsetPolygon(FloatArray source, FloatArray result, float distance) {
        ClipperPath path = PolygonClipper.toClipperPath(source, 1000000.0);
        ClipperOffset clipperOffset = new ClipperOffset();
        clipperOffset.addPath(path, ClipperOffsetJoinType.SQUARE, ClipperEndType.CLOSED_POLYGON);
        ClipperPaths solution = new ClipperPaths();
        if (!clipperOffset.execute(solution, distance * 1000000.0)) {
            return false;
        }
        if (solution.isEmpty()) {
            return false;
        }
        ClipperPath clipperPath = PolygonClipper.findLargestPath(solution);
        result.size = 0;
        PolygonClipper.toFloatArray(clipperPath, 1000000.0, result);
        return true;
    }

    public final void clipToBounds(FloatArray polygon) {
        FloatArray output = new FloatArray();
        FloatArray clipPolygon = this.boundsPolygon;
        FloatArray input = polygon;
        FloatArray original = input;
        PolygonTriangulator.ensureCCW(input.items, 0, input.size);
        output.size = 0;
        output.addAll(input);
        int clipSize = clipPolygon.size;
        for (int edgeIndex = 0; edgeIndex < clipSize; edgeIndex += 2) {
            FloatArray swap = output;
            output = input;
            input = swap;
            output.size = 0;
            int inputSize = input.size;
            int prevEdgeIndex = (edgeIndex + clipSize - 2) % clipSize;
            float edgeX1 = clipPolygon.get(prevEdgeIndex);
            float edgeY1 = clipPolygon.get(prevEdgeIndex + 1);
            float edgeX2 = clipPolygon.get(edgeIndex);
            float edgeY2 = clipPolygon.get(edgeIndex + 1);
            for (int j = 0; j < inputSize; j += 2) {
                int prevIndex = (j + inputSize - 2) % inputSize;
                float prevX = input.get(prevIndex);
                float prevY = input.get(prevIndex + 1);
                float curX = input.get(j);
                float curY = input.get(j + 1);
                if (PolygonGeometry.isCounterClockwise(edgeX1, edgeY1, edgeX2, edgeY2, curX, curY)) {
                    if (!PolygonGeometry.isCounterClockwise(edgeX1, edgeY1, edgeX2, edgeY2, prevX, prevY)) {
                        PolygonGeometry.addLineIntersection(edgeX1, edgeY1, edgeX2, edgeY2, prevX, prevY, curX, curY, output);
                    }
                    output.add(curX, curY);
                    continue;
                }
                if (!PolygonGeometry.isCounterClockwise(edgeX1, edgeY1, edgeX2, edgeY2, prevX, prevY)) continue;
                PolygonGeometry.addLineIntersection(edgeX1, edgeY1, edgeX2, edgeY2, prevX, prevY, curX, curY, output);
            }
        }
        if (output != original) {
            original.size = 0;
            original.addAll(output);
        }
        float epsilon = 0.001f;
        float[] coords = polygon.items;
        int coordCount = polygon.size;
        for (int j = 0; j < coordCount; j += 2) {
            float px = coords[j];
            if (MathUtils.isEqual(px, 0.0f, epsilon) && px != 0.0f) {
                polygon.set(j, 0.0f);
            } else if (MathUtils.isEqual(px, this.width, epsilon) && px != this.width) {
                polygon.set(j, this.width);
            }
            float py = coords[j + 1];
            if (MathUtils.isEqual(py, 0.0f, epsilon) && py != 0.0f) {
                polygon.set(j + 1, 0.0f);
                continue;
            }
            if (!MathUtils.isEqual(py, this.height, epsilon) || py == this.height) continue;
            polygon.set(j + 1, this.height);
        }
    }

    public final void cleanUpPolygon(FloatArray polygon, boolean isAggressive) {
        if (polygon.size <= 6) {
            return;
        }
        if (!PolygonGeometry.containsAnyPoint(this.boundsPolygon, polygon, false)) {
            return;
        }
        int tracedSize = this.tracedPolygon.size;
        float[] coords = this.tracedPolygon.items;
        float y2;
        float x2;
        float y1;
        float x3;
        if (isAggressive) {
            FloatArray reduced = new FloatArray(polygon);
            coords = reduced.items;
            int size = reduced.size;
            y1 = coords[size - 4];
            x2 = coords[size - 3];
            y2 = coords[size - 2];
            float prevY = coords[size - 1];
            for (int j = 0; j < size; j += 2) {
                float curX = coords[j];
                float curY = coords[j + 1];
                if (PolygonGeometry.isCollinear(y1, x2, y2, prevY, curX, curY, 2.5f) || MathUtils.isEqual(y1, y2, 0.2f) && MathUtils.isEqual(y2, curX, 0.2f) && MathUtils.isEqual(y1, curX, 0.2f) || MathUtils.isEqual(x2, prevY, 0.2f) && MathUtils.isEqual(prevY, curY, 0.2f) && MathUtils.isEqual(x2, curY, 0.2f) || MathUtils.isEqual(y1, y2, 1.66f) && MathUtils.isEqual(x2, prevY, 1.66f)) {
                    int removeIndex = (j + size - 2) % size;
                    reduced.removeRange(removeIndex, removeIndex + 1);
                    if ((size -= 2) <= 6) break;
                    if (removeIndex < j) {
                        j -= 2;
                    }
                    y1 = coords[(j + size - 4) % size];
                    x2 = coords[(j + size - 3) % size];
                    y2 = coords[(j + size - 2) % size];
                    prevY = coords[(j + size - 1) % size];
                    j = Math.max(0, j - 2);
                    continue;
                }
                y1 = y2;
                x2 = prevY;
                y2 = curX;
                prevY = curY;
            }
            x3 = 0.0f;
            FloatArray offsetResult = new FloatArray(reduced);
            while (offsetResult.size > 6) {
                if (!(PolygonGeometry.intersectsAnySegment(offsetResult, this.segmentQuadTree) || PolygonGeometry.containsAnyPoint(this.tracedPolygon, offsetResult, false) || PolygonGeometry.isSelfIntersecting(offsetResult))) {
                    polygon.size = 0;
                    polygon.addAll(offsetResult);
                    PolygonTriangulator.ensureCCW(polygon.items, 0, polygon.size);
                    break;
                }
                x3 = x3 > 0.1f ? (x3 += 0.1f) : (x3 += 0.001f);
                if (!(x3 > 1.75f) && this.offsetPolygon(reduced, offsetResult, x3)) continue;
            }
        }
        float[] points = polygon.items;
        int pointsSize = polygon.size;
        float x1 = points[pointsSize - 4];
        y1 = points[pointsSize - 3];
        x2 = points[pointsSize - 2];
        y2 = points[pointsSize - 1];
        for (int j = 0; j < pointsSize; j += 2) {
            x3 = points[j];
            float y3 = points[j + 1];
            if (PolygonGeometry.isClockwise(x1, y1, x3, y3, x2, y2) && !this.segmentQuadTree.intersects(x1, y1, x3, y3) && !this.segmentQuadTree.containsSegment(x1, y1, x2, y2) && !this.segmentQuadTree.containsSegment(x2, y2, x3, y3)) {
                int removeAt = (j + pointsSize - 2) % pointsSize;
                polygon.removeRange(removeAt, removeAt + 1);
                if (!PolygonGeometry.isSelfIntersecting(polygon)) {
                    if ((pointsSize -= 2) <= 6) break;
                    if (removeAt < j) {
                        j -= 2;
                    }
                    x1 = points[(j + pointsSize - 4) % pointsSize];
                    y1 = points[(j + pointsSize - 3) % pointsSize];
                    x2 = points[(j + pointsSize - 2) % pointsSize];
                    y2 = points[(j + pointsSize - 1) % pointsSize];
                    j = Math.max(0, j - 2);
                    continue;
                }
                polygon.insert(removeAt, y2);
                polygon.insert(removeAt, x2);
            }
            x1 = x2;
            y1 = y2;
            x2 = x3;
            y2 = y3;
        }
    }

    final ShortArray triangulate(FloatArray polygon) {
        int size = polygon.size;
        int edgeCount = size + 2;
        IntArray edges = this.edgeIndices;
        if (edges.size > edgeCount) {
            edges.size = edgeCount;
        }
        if (this.edgeIndices.size < size + 2) {
            if (this.edgeIndices.size > 0) {
                this.edgeIndices.pop();
                this.edgeIndices.pop();
            }
            for (int j = this.edgeIndices.size + 2; j < size; j += 2) {
                this.edgeIndices.add(j - 2, j);
            }
            this.edgeIndices.add(0, size - 2);
        }
        try {
            return this.constrainedTriangulator.triangulate(polygon, size, size, this.edgeIndices, false, 0.0f, 0.0f);
        }
        catch (RuntimeException runtimeException) {
            FloatArray original = new FloatArray(polygon);
            for (float offset : new float[]{0.0f, -1.0E-5f, -1.0E-4f, -0.001f, -0.01f, -0.1f}) {
                this.offsetPolygon(original, polygon, offset);
                try {
                    return this.constrainedTriangulator.triangulate(polygon, size, size, this.edgeIndices, false, 0.0f, 0.0f);
                }
                catch (Throwable ignored) {
                    // this offset did not triangulate either: try the next one
                }
            }
            throw new RuntimeException("Triangulation failed.", runtimeException);
        }
    }

    private void reset() {
        this.tracedAlphaThreshold = -1;
        this.tracedTolerance = -1.0f;
        this.tracedMaxVertices = -1;
        this.traceMillis = 0;
        this.tracedPolygon = FloatArray.with(0.0f, 0.0f, 1.0f, 0.0f, 1.0f, 1.0f, 0.0f, 1.0f);
    }

    public final synchronized void startTrace(int alphaThreshold, float padding, float complexity, float concavity, float refinement, boolean shouldRefine, boolean shouldClip, boolean shouldCleanUp, PolygonTraceListener listener) {
        this.cancelCurrentWorker();
        this.currentWorker = new PolygonTraceWorker(this, alphaThreshold, padding, complexity, concavity, refinement, shouldRefine, shouldClip, shouldCleanUp, listener);
        this.threadPoolExecutor.execute(this.currentWorker);
    }

    private synchronized void cancelCurrentWorker() {
        if (this.currentWorker != null) {
            PolygonTraceWorker worker = this.currentWorker;
            if (worker.cancelDeadline == 0L) {
                worker.cancelDeadline = System.currentTimeMillis() + 500L;
            }
        }
    }

    public final void shutdown() {
        this.threadPoolExecutor.execute(new Runnable() {
            @Override
            public void run() {
                threadPoolExecutor.shutdown();
                Pixmap image = pixmap;
                if (image != null) {
                    image.dispose();
                }
                pixmap = null;
            }
        });
    }
}

