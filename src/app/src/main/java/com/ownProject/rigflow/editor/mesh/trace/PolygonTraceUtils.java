package com.ownProject.rigflow.editor.mesh.trace;

import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.utils.FloatArray;
import com.ownProject.rigflow.editor.geometry.KdFloatTree;
import com.ownProject.rigflow.editor.geometry.KdFloatTreeResult;
import com.ownProject.rigflow.editor.geometry.PolygonLoop;
import java.util.ArrayList;
import java.util.List;

public final class PolygonTraceUtils {
    public static FloatArray mergePolygonLoops(List<PolygonLoop> list, PolygonTraceWorker worker) {
        while (list.size() != 0) {
            if (list.size() == 1) {
                return list.get(0).vertices;
            }
            int bestFirst;
            for (bestFirst = 0; bestFirst < list.size(); ++bestFirst) {
                list.get(bestFirst).buildKdTree();
            }
            bestFirst = 0;
            int bestSecond = 0;
            int[] bestIndices = new int[2];
            int[] closestIndices = new int[2];
            float bestDistance = Float.MAX_VALUE;
            FloatArray points;
            int pointIndex;
            for (int j = 0; j < list.size(); ++j) {
                if (worker != null) {
                    worker.checkCancelled();
                }
                PolygonLoop firstLoop = list.get(j);
                FloatArray firstPoints = firstLoop.vertices;
                KdFloatTree firstTree = firstLoop.kdTree;
                for (int k = j + 1; k < list.size(); ++k) {
                    PolygonLoop candidateLoop = list.get(k);
                    points = candidateLoop.vertices;
                    KdFloatTree otherTree = candidateLoop.kdTree;
                    float distance = 0.0f;
                    if (points.size < firstPoints.size) {
                        distance = PolygonTraceUtils.findClosestPoints(points, firstTree, closestIndices);
                        pointIndex = closestIndices[0];
                        closestIndices[0] = closestIndices[1];
                        closestIndices[1] = pointIndex;
                    } else {
                        distance = PolygonTraceUtils.findClosestPoints(firstPoints, otherTree, closestIndices);
                    }
                    if (!(distance < bestDistance)) continue;
                    bestFirst = j;
                    bestSecond = k;
                    bestDistance = distance;
                    bestIndices[0] = closestIndices[0];
                    bestIndices[1] = closestIndices[1];
                }
            }
            PolygonLoop bestLoop = list.get(bestFirst);
            FloatArray vertices = bestLoop.vertices;
            float[] items = vertices.items;
            PolygonLoop polygonLoop = list.get(bestSecond);
            FloatArray secondPoints = polygonLoop.vertices;
            float[] floatArray = secondPoints.items;
            points = new FloatArray(vertices.size + secondPoints.size + 2 + 2);
            int pointCount = vertices.size;
            int offset;
            for (offset = 0; offset < pointCount; offset += 2) {
                pointIndex = (bestIndices[0] + offset + pointCount) % pointCount;
                points.add(items[pointIndex], items[pointIndex + 1]);
            }
            points.add(items[bestIndices[0]], items[bestIndices[0] + 1]);
            pointCount = secondPoints.size;
            for (offset = 0; offset < pointCount; offset += 2) {
                pointIndex = (bestIndices[1] + offset + pointCount) % pointCount;
                points.add(floatArray[pointIndex], floatArray[pointIndex + 1]);
            }
            points.add(floatArray[bestIndices[1]], floatArray[bestIndices[1] + 1]);
            FloatArray merged = points;
            int startIndex = merged.size;
            float[] mergedItems = merged.items;
            int lowestIndex = -1;
            float lowestX = Float.MAX_VALUE;
            float lowestY = Float.MAX_VALUE;
            for (int j = 0; j < startIndex; j += 2) {
                float pointX = mergedItems[j];
                float pointY = mergedItems[j + 1];
                if (pointY < lowestY) {
                    lowestIndex = j;
                    lowestX = pointX;
                    lowestY = pointY;
                    continue;
                }
                if (pointY != lowestY || !(pointX < lowestX)) continue;
                lowestIndex = j;
                lowestX = pointX;
            }
            startIndex = lowestIndex;
            if (startIndex != 0) {
                int mergedSize = merged.size;
                if (startIndex < 0 || (startIndex & 1) == 1 || startIndex >= mergedSize) {
                    throw new IllegalArgumentException();
                }
                FloatArray copy = new FloatArray(merged);
                System.arraycopy(copy.items, startIndex, merged.items, 0, mergedSize - startIndex);
                System.arraycopy(copy.items, 0, merged.items, mergedSize - startIndex, startIndex);
            }
            ArrayList<PolygonLoop> arrayList = new ArrayList<>(list);
            arrayList.remove(Math.max(bestFirst, bestSecond));
            arrayList.remove(Math.min(bestFirst, bestSecond));
            PolygonLoop mergedLoop = new PolygonLoop();
            mergedLoop.vertices = points;
            mergedLoop.buildKdTree();
            arrayList.add(mergedLoop);
            list = arrayList;
        }
        return new FloatArray();
    }

    private static float findClosestPoints(FloatArray points, KdFloatTree otherTree, int[] closestIndices) {
        float bestDistance = Float.MAX_VALUE;
        float[] coords = points.items;
        KdFloatTreeResult nearest = new KdFloatTreeResult();
        int size = points.size;
        for (int j = 0; j < size; j += 2) {
            float px = coords[j];
            float py = coords[j + 1];
            otherTree.findNearest(px, py, nearest);
            if (!(nearest.distanceSquared < bestDistance)) continue;
            bestDistance = nearest.distanceSquared;
            closestIndices[0] = j;
            closestIndices[1] = (int)nearest.value;
        }
        return bestDistance;
    }

    static boolean isBoundaryEdge(Pixmap pixmap, int alphaThreshold, int x1, int y1, int x2, int y2) {
        if (Math.abs(x1 - x2) == 1 && y1 == y2) {
            boolean isOpaqueA = PolygonTraceUtils.isOpaque(pixmap, alphaThreshold, Math.min(x1, x2), y1);
            boolean isOpaqueB = PolygonTraceUtils.isOpaque(pixmap, alphaThreshold, Math.min(x1, x2), y1 - 1);
            return isOpaqueA != isOpaqueB;
        }
        if (Math.abs(y1 - y2) == 1 && x1 == x2) {
            boolean isOpaqueC = PolygonTraceUtils.isOpaque(pixmap, alphaThreshold, x1, Math.min(y1, y2));
            boolean isOpaqueD = PolygonTraceUtils.isOpaque(pixmap, alphaThreshold, x1 - 1, Math.min(y1, y2));
            return isOpaqueC != isOpaqueD;
        }
        throw new IllegalArgumentException();
    }

    public static boolean isOpaque(Pixmap pixmap, int alphaThreshold, int x, int y) {
        if (x < 0 || y < 0 || x >= pixmap.getWidth() || y >= pixmap.getHeight()) {
            return false;
        }
        int offset = x + pixmap.getWidth() * y << 2;
        return (pixmap.getPixels().get(offset + 3) & 0xFF) > alphaThreshold;
    }
}

