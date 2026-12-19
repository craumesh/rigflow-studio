package com.ownProject.rigflow.editor.geometry;

import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.FloatArray;
import com.ownProject.rigflow.editor.lib.clipper.ClipperJoinType;
import com.ownProject.rigflow.editor.lib.clipper.ClipperLongRect;
import com.ownProject.rigflow.editor.lib.clipper.ClipperPath;
import com.ownProject.rigflow.editor.lib.clipper.ClipperPaths;
import com.ownProject.rigflow.editor.lib.clipper.ClipperPolyFillType;
import com.ownProject.rigflow.editor.lib.clipper.ClipperPolyType;
import com.ownProject.rigflow.editor.lib.clipper.DefaultClipper;
import com.ownProject.rigflow.editor.lib.clipper.LongPoint;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;

public final class PolygonClipper {
    public static FloatArray union(FloatArray polygonA, FloatArray polygonB) {
        DefaultClipper clipper = new DefaultClipper();
        clipper.addPath(PolygonClipper.toClipperPath(polygonA, 100000.0), ClipperPolyType.SUBJECT, true);
        clipper.addPath(PolygonClipper.toClipperPath(polygonB, 100000.0), ClipperPolyType.CLIP, true);
        ClipperPaths result = new ClipperPaths();
        int fillType = ClipperPolyFillType.EVEN_ODD;
        if (!clipper.execute(ClipperJoinType.UNION, result, fillType, fillType)) {
            return null;
        }
        if (result.isEmpty()) {
            return null;
        }
        ClipperPath clipperPath = PolygonClipper.findLargestPath(result);
        return PolygonClipper.toFloatArray(clipperPath, 100000.0, new FloatArray(clipperPath.size() << 1));
    }

    public static ClipperPath toClipperPath(FloatArray vertices, double scale) {
        ClipperPath path = new ClipperPath(vertices.size / 2);
        float[] items = vertices.items;
        int count = vertices.size;
        for (int j = 0; j < count; j += 2) {
            float px = items[j];
            float py = items[j + 1];
            path.add(new LongPoint((long)(px * scale), (long)(py * scale)));
        }
        return path;
    }

    public static FloatArray toFloatArray(ClipperPath path, double scale, FloatArray out) {
        out.ensureCapacity(path.size() << 1);
        int lastIndex = path.size() - 1;
        LongPoint point = path.get(lastIndex);
        float prevX = (float)(point.x / scale);
        float prevY = (float)(point.y / scale);
        for (int j = 0; j <= lastIndex; ++j) {
            point = path.get(j);
            float px = (float)(point.x / scale);
            float py = (float)(point.y / scale);
            if (MathUtils.isEqual(px, prevX) && MathUtils.isEqual(py, prevY)) continue;
            out.add(px);
            out.add(py);
            prevX = px;
            prevY = py;
        }
        return out;
    }

    public static ClipperPath findLargestPath(ClipperPaths paths) {
        ClipperPath largest = paths.get(0);
        if (paths.size() > 1) {
            ClipperPaths single = new ClipperPaths(1);
            long maxArea = Long.MIN_VALUE;
            int count = paths.size();
            for (int j = 0; j < count; ++j) {
                single.clear();
                single.add(paths.get(j));
                ClipperLongRect bounds = single.getBounds();
                long width = bounds.right - bounds.left;
                long height = bounds.bottom - bounds.top;
                long area = width * height;
                if (area <= maxArea) continue;
                maxArea = area;
                largest = paths.get(j);
            }
        }
        return largest;
    }

    public static long signedArea(ClipperPath path) {
        int lastIndex = path.size() - 1;
        long sum1 = 0L;
        long sum2 = 0L;
        long prevX = path.get(lastIndex).x;
        long prevY = path.get(lastIndex).y;
        for (int j = 0; j <= lastIndex; ++j) {
            long px = path.get(j).x;
            long py = path.get(j).y;
            sum1 += prevX * py;
            sum2 += prevY * px;
            prevX = px;
            prevY = py;
        }
        return sum1 - sum2 >> 1;
    }

    public static ClipperPath computeNfp(ClipperPath pathA, ClipperPath pathB) {
        ClipperPath negatedB = new ClipperPath(pathB.size());
        for (LongPoint pointB : pathB) {
            negatedB.add(new LongPoint(-pointB.x, -pointB.y));
        }
        boolean isSum = true;
        int closed = 1;
        int countA = pathA.size();
        int countB = negatedB.size();
        ClipperPaths translatedPaths = new ClipperPaths(countB);
        if (isSum) {
            for (int i = 0; i < countB; ++i) {
                ClipperPath translated = new ClipperPath(countA);
                Iterator<LongPoint> pointIterator = pathA.iterator();
                while (pointIterator.hasNext()) {
                    LongPoint point = pointIterator.next();
                    translated.add(new LongPoint(negatedB.get(i).x + point.x, negatedB.get(i).y + point.y, 0L));
                }
                translatedPaths.add(translated);
            }
        } else {
            for (int i = 0; i < countB; ++i) {
                ClipperPath translated = new ClipperPath(countA);
                Iterator<LongPoint> pointIterator = pathA.iterator();
                while (pointIterator.hasNext()) {
                    LongPoint point = pointIterator.next();
                    translated.add(new LongPoint(negatedB.get(i).x - point.x, negatedB.get(i).y - point.y, 0L));
                }
                translatedPaths.add(translated);
            }
        }
        ClipperPaths quads = new ClipperPaths((countB + closed) * (countA + 1));
        for (int j = 0; j < countB - 1 + closed; ++j) {
            for (int k = 0; k < countA; ++k) {
                ClipperPath clipperPath = new ClipperPath(4);
                clipperPath.add(translatedPaths.get(j % countB).get(k % countA));
                clipperPath.add(translatedPaths.get((j + 1) % countB).get(k % countA));
                clipperPath.add(translatedPaths.get((j + 1) % countB).get((k + 1) % countA));
                clipperPath.add(translatedPaths.get(j % countB).get((k + 1) % countA));
                if (!clipperPath.orientation()) {
                    Collections.reverse(clipperPath);
                }
                quads.add(clipperPath);
            }
        }
        DefaultClipper clipper = new DefaultClipper();
        clipper.addPaths(quads, ClipperPolyType.SUBJECT, true);
        int fillType = ClipperPolyFillType.NON_ZERO;
        clipper.execute(ClipperJoinType.UNION, quads, fillType, fillType);
        ClipperPath largestPath = null;
        long maxArea = 0L;
        for (ClipperPath clipperPath : quads) {
            long area = PolygonClipper.signedArea(clipperPath);
            if (Math.abs(area) <= maxArea) continue;
            if (area < 0L) {
                Collections.reverse(clipperPath);
            }
            maxArea = Math.abs(area);
            largestPath = clipperPath;
        }
        Iterator<LongPoint> iterator = largestPath.iterator();
        while (iterator.hasNext()) {
            LongPoint longPoint = iterator.next();
            longPoint.x += pathB.get(0).x;
            longPoint.y += pathB.get(0).y;
        }
        return largestPath;
    }

    public static ClipperPaths unionAll(ArrayList<ClipperPath> paths) {
        DefaultClipper clipper = new DefaultClipper();
        for (ClipperPath path : paths) {
            clipper.addPath(path, ClipperPolyType.SUBJECT, true);
        }
        ClipperPaths result = new ClipperPaths();
        int fillType = ClipperPolyFillType.NON_ZERO;
        clipper.execute(ClipperJoinType.UNION, result, fillType, fillType);
        return result;
    }

    public static ClipperPath translate(ClipperPath path, long dx, long dy) {
        if (dx == 0L && dy == 0L) {
            return path;
        }
        ClipperPath result = new ClipperPath(path.size());
        Iterator<LongPoint> iterator = path.iterator();
        while (iterator.hasNext()) {
            LongPoint point = iterator.next();
            result.add(new LongPoint(point.x + dx, point.y + dy));
        }
        return result;
    }

    public static long getMinX(ClipperPath path) {
        LongPoint extreme = path.get(0);
        for (int j = 1; j < path.size(); ++j) {
            LongPoint point = path.get(j);
            if (point.x >= extreme.x) continue;
            extreme = point;
        }
        return extreme.x;
    }

    public static long getMaxX(ClipperPath path) {
        LongPoint extreme = path.get(0);
        for (int j = 1; j < path.size(); ++j) {
            LongPoint point = path.get(j);
            if (point.x <= extreme.x) continue;
            extreme = point;
        }
        return extreme.x;
    }

    public static long getMinY(ClipperPath path) {
        LongPoint extreme = path.get(0);
        for (int j = 1; j < path.size(); ++j) {
            LongPoint point = path.get(j);
            if (point.y >= extreme.y) continue;
            extreme = point;
        }
        return extreme.y;
    }

    public static long getMaxY(ClipperPath path) {
        LongPoint extreme = path.get(0);
        for (int j = 1; j < path.size(); ++j) {
            LongPoint point = path.get(j);
            if (point.y <= extreme.y) continue;
            extreme = point;
        }
        return extreme.y;
    }

    public static ClipperPath rotateToLowestPoint(ClipperPath path) {
        LongPoint lowest = path.get(0);
        int lowestIndex = 0;
        for (int j = 1; j < path.size(); ++j) {
            LongPoint point = path.get(j);
            if (point.y >= lowest.y && (point.y != lowest.y || point.x >= lowest.x)) continue;
            lowest = point;
            lowestIndex = j;
        }
        if (lowestIndex == 0) {
            return path;
        }
        ClipperPath result = new ClipperPath(path.size());
        int index;
        for (index = lowestIndex; index < path.size(); ++index) {
            result.add(path.get(index));
        }
        for (index = 0; index < lowestIndex; ++index) {
            result.add(path.get(index));
        }
        return result;
    }
}

