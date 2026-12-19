package com.ownProject.rigflow.editor.packer.polygon;

import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.Sort;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.geometry.PolygonAreaComparator;
import com.ownProject.rigflow.editor.geometry.PolygonClipper;
import com.ownProject.rigflow.editor.lib.clipper.ClipperJoinType;
import com.ownProject.rigflow.editor.lib.clipper.ClipperPath;
import com.ownProject.rigflow.editor.lib.clipper.ClipperPaths;
import com.ownProject.rigflow.editor.lib.clipper.ClipperPolyFillType;
import com.ownProject.rigflow.editor.lib.clipper.ClipperPolyType;
import com.ownProject.rigflow.editor.lib.clipper.DefaultClipper;
import com.ownProject.rigflow.editor.lib.clipper.LongPoint;
import com.ownProject.rigflow.editor.packer.ProgressTracker;
import com.ownProject.rigflow.editor.packer.RigflowPackerSettings;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedList;
import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.atomic.AtomicReference;

public final class PolygonBinPacker {
    private static final PolygonPackerLogLevel logLevel = PolygonPackerLogLevel.none;
    private static final ThreadPoolExecutor executor = EditorGlobals.createThreadPool(Runtime.getRuntime().availableProcessors(), 20, "PolygonPacker", true, false);
    final RigflowPackerSettings settings;
    private final HashMap<String, ClipperPath> ifpCache = new HashMap<>();
    final ConcurrentHashMap<String, ClipperPath> nfpCache = new ConcurrentHashMap<>();
    final Sort sort = new Sort();
    ProgressTracker progressTracker;

    public PolygonBinPacker(RigflowPackerSettings rigflowPackerSettings) {
        this.settings = rigflowPackerSettings;
        if (rigflowPackerSettings.minWidth > rigflowPackerSettings.maxWidth) {
            throw new RuntimeException("Page min width cannot be higher than max width.");
        }
        if (rigflowPackerSettings.minHeight > rigflowPackerSettings.maxHeight) {
            throw new RuntimeException("Page min height cannot be higher than max height.");
        }
    }

    PolygonBinPackerPage packPage(boolean requireAllPlaced, int pageWidth, int pageHeight, int padding, Array<PackerPolygon> polygons) {
        PolygonBinPackerPage bestPage = null;
        PolygonPlacementMode[] placements = PolygonPlacementMode.cachedValues;
        int placementCount = PolygonPlacementMode.cachedValues.length;
        for (int j = 0; j < placementCount; ++j) {
            PolygonPlacementMode current = placements[j];
            if (this.progressTracker.isCancelled()) {
                return bestPage;
            }
            PolygonBinPacker.log(PolygonPackerLogLevel.info, "Trying to pack %d polygons in page of size %dx%d using placement %s", polygons.size, pageWidth, pageHeight, current);
            long startTime = System.currentTimeMillis();
            LinkedList<PackedPolygonEntry> pending = new LinkedList<PackedPolygonEntry>();
            for (PackerPolygon polygon : polygons) {
                pending.add(new PackedPolygonEntry(padding / 2, polygon));
            }
            Collections.sort(pending, new BinPackerAreaComparator());
            ArrayList<PackedPolygonEntry> placedEntries = new ArrayList<>();
            ArrayList<PackedPolygonEntry> unplacedEntries = new ArrayList<>();
            while (!pending.isEmpty()) {
                PackedPolygonEntry entry = pending.removeFirst();
                int[] rotations;
                if (!this.settings.rotation) {
                    rotations = new int[]{0};
                } else {
                    rotations = new int[]{0, 90, 180, 270};
                    if (entry.clipperPath.size() == 4) {
                        LongPoint firstPoint = entry.clipperPath.get(0);
                        LongPoint secondPoint = entry.clipperPath.get(1);
                        LongPoint thirdPoint = entry.clipperPath.get(2);
                        LongPoint fourthPoint = entry.clipperPath.get(3);
                        if (firstPoint.y == secondPoint.y && secondPoint.x == thirdPoint.x && thirdPoint.y == fourthPoint.y && fourthPoint.x == firstPoint.x) {
                            rotations = secondPoint.x == thirdPoint.y ? new int[]{0} : new int[]{0, 90};
                        }
                    }
                }
                PackedPolygonEntry bestPlacement = null;
                int bestCost = Integer.MAX_VALUE;
                for (int rotation : rotations) {
                    PackedPolygonEntry candidate = new PackedPolygonEntry(entry, rotation);
                    PolygonBinPacker.log(PolygonPackerLogLevel.debug, "Trying to place polygon %s with rotation %d", candidate.polygon.name, candidate.rotation);
                    ClipperPaths candidateRegions = this.computeFeasibleRegions(placedEntries, candidate, pageWidth, pageHeight);
                    if (candidateRegions.isEmpty()) continue;
                    PackedPolygonEntry placement;
                    if (current == PolygonPlacementMode.bottomLeft) {
                        LongPoint refPoint = candidate.clipperPath.get(0);
                        LongPoint firstPoint = candidateRegions.get(0).get(0);
                        placement = new PackedPolygonEntry(candidate);
                        placement.x = firstPoint.x - refPoint.x;
                        placement.y = firstPoint.y - refPoint.y;
                    } else if (current == PolygonPlacementMode.closeToOrigin) {
                        placement = this.placeCloseToOrigin(candidate, candidateRegions, placedEntries);
                    } else {
                        throw new RuntimeException("Unimplemented placement: " + current);
                    }
                    ArrayList<PackedPolygonEntry> trial = new ArrayList<>(placedEntries);
                    trial.add(placement);
                    int cost = this.computeArea(trial);
                    if (cost < bestCost) {
                        bestCost = cost;
                        bestPlacement = placement;
                    }
                    PolygonBinPacker.log(PolygonPackerLogLevel.debug, "cost = %g, bestCost = %g", cost, bestCost);
                }
                if (bestPlacement == null) {
                    unplacedEntries.add(entry);
                    continue;
                }
                placedEntries.add(bestPlacement);
                PolygonBinPacker.log(PolygonPackerLogLevel.debug, "Placed %s at %d,%d with rotation %d", bestPlacement.polygon.name, bestPlacement.x, bestPlacement.y, bestPlacement.rotation);
            }
            PolygonBinPackerPage page = new PolygonBinPackerPage();
            page.width = this.computeWidth(placedEntries);
            page.height = this.computeHeight(placedEntries);
            page.occupancy = this.computeArea(placedEntries);
            page.placedPolygons = new Array<>();
            page.unplacedPolygons = new Array<>();
            page.placedOutlines = new Array<>();
            page.outputRects = new Array<>();
            for (PackedPolygonEntry placed : placedEntries) {
                PackerPolygon placedPolygon = placed.toPolygon().withPosition(placed.x / 100000.0f, placed.y / 100000.0f);
                page.placedPolygons.add(placedPolygon);
                page.placedOutlines.add(placed.normalizedPolygon.withPosition((placed.x + placed.offsetX) / 100000.0f, (placed.y + placed.offsetY) / 100000.0f));
            }
            for (PackedPolygonEntry unplaced : unplacedEntries) {
                page.unplacedPolygons.add(unplaced.polygon);
            }
            if (logLevel.ordinal() <= PolygonPackerLogLevel.info.ordinal()) {
                PolygonBinPacker.log(PolygonPackerLogLevel.info, "Placement done in %g seconds", (System.currentTimeMillis() - startTime) / 1000.0);
                PolygonBinPacker.log(PolygonPackerLogLevel.info, "Number of input polygons: %d", polygons.size);
                PolygonBinPacker.log(PolygonPackerLogLevel.info, "Number of placed polygons: %d", placedEntries.size());
                PolygonBinPacker.log(PolygonPackerLogLevel.info, "Number of unplacable polygons: %d", unplacedEntries.size());
                PolygonBinPacker.log(PolygonPackerLogLevel.info, "Number of NFPs computed: %d", this.nfpCache.size());
                PolygonBinPacker.log(PolygonPackerLogLevel.info, "Final placement area: %d", page.occupancy);
            }
            if (requireAllPlaced && page.unplacedPolygons.size > 0 || page.placedPolygons.isEmpty()) continue;
            bestPage = bestPage == null ? page : (page == null ? bestPage : (bestPage.occupancy < page.occupancy ? bestPage : page));
            if (this.settings.fast) break;
        }
        return bestPage;
    }

    private int computeWidth(ArrayList<PackedPolygonEntry> entries) {
        long maxRight = 0L;
        for (PackedPolygonEntry entry : entries) {
            maxRight = Math.max(maxRight, entry.x + entry.width);
        }
        return (int)Math.ceil(maxRight / 100000.0f);
    }

    private int computeHeight(ArrayList<PackedPolygonEntry> entries) {
        long maxBottom = 0L;
        for (PackedPolygonEntry entry : entries) {
            maxBottom = Math.max(maxBottom, entry.y + entry.height);
        }
        return (int)Math.ceil(maxBottom / 100000.0f);
    }

    private int computeArea(ArrayList<PackedPolygonEntry> entries) {
        if (entries.isEmpty()) {
            return 0;
        }
        long minX = Long.MAX_VALUE;
        long minY = Long.MAX_VALUE;
        long maxX = Long.MIN_VALUE;
        long maxY = Long.MIN_VALUE;
        for (PackedPolygonEntry entry : entries) {
            minX = Math.min(minX, entry.x);
            minY = Math.min(minY, entry.y);
            maxX = Math.max(maxX, entry.x + entry.width);
            maxY = Math.max(maxY, entry.y + entry.height);
        }
        return (int)((maxX - minX) / 100000.0f * ((maxY - minY) / 100000.0f));
    }

    private PackedPolygonEntry placeCloseToOrigin(PackedPolygonEntry entry, ClipperPaths regions, ArrayList<PackedPolygonEntry> placed) {
        LongPoint refPoint = entry.clipperPath.get(0);
        ClipperPath closestRegion = null;
        double closestDistance = Double.MAX_VALUE;
        Iterator<ClipperPath> iterator = regions.iterator();
        while (iterator.hasNext()) {
            ClipperPath candidate = iterator.next();
            LongPoint origin = new LongPoint(0L, 0L);
            double minDistance = Double.MAX_VALUE;
            for (int j = 0; j < candidate.size(); ++j) {
                LongPoint point = candidate.get(j);
                long dx = point.x - origin.x;
                long dy = point.y - origin.y;
                minDistance = Math.min(minDistance, Math.sqrt(dx * dx + dy * dy));
            }
            double regionDistance = minDistance;
            if (!(regionDistance < closestDistance)) continue;
            closestDistance = regionDistance;
            closestRegion = candidate;
        }
        LongPoint firstPoint = closestRegion.get(0);
        LongPoint lowestPoint = null;
        long minX = Long.MAX_VALUE;
        long minY = Long.MAX_VALUE;
        for (LongPoint vertex : closestRegion) {
            if (vertex.x > minX) continue;
            if (vertex.x < minX) {
                minX = vertex.x;
                minY = vertex.y;
                lowestPoint = vertex;
                continue;
            }
            if (vertex.y >= minY) continue;
            minY = vertex.y;
            lowestPoint = vertex;
        }
        int startIndex = closestRegion.indexOf(lowestPoint);
        ArrayList<LongPoint> rotatedRegion = new ArrayList<>(closestRegion.size() - startIndex + 1);
        rotatedRegion.addAll(closestRegion.subList(startIndex, closestRegion.size()));
        rotatedRegion.add(firstPoint);
        PackedPolygonEntry bestPlacement = null;
        int bestCost = Integer.MAX_VALUE;
        for (int i = 0; i < rotatedRegion.size(); ++i) {
            LongPoint candidatePoint = rotatedRegion.get(i);
            PackedPolygonEntry placement = new PackedPolygonEntry(entry);
            placement.x = candidatePoint.x - refPoint.x;
            placement.y = candidatePoint.y - refPoint.y;
            ArrayList<PackedPolygonEntry> trial = new ArrayList<>(placed);
            trial.add(placement);
            int cost = this.computeArea(trial);
            if (cost >= bestCost) continue;
            bestCost = cost;
            bestPlacement = placement;
        }
        return bestPlacement;
    }

    private ClipperPaths computeFeasibleRegions(ArrayList<PackedPolygonEntry> placed, PackedPolygonEntry entry, int pageWidth, int pageHeight) {
        if (entry.width > pageWidth * 100000.0f || entry.height > pageHeight * 100000.0f) {
            return new ClipperPaths();
        }
        String cacheKey = entry.key + '-' + pageWidth + '-' + pageHeight;
        ClipperPath ifp = this.ifpCache.get(cacheKey);
        if (ifp == null) {
            LongPoint refPoint = entry.clipperPath.get(0);
            ifp = new ClipperPath(4);
            ifp.add(new LongPoint(refPoint.x, refPoint.y));
            ifp.add(new LongPoint((long)(pageWidth * 100000.0f) - entry.width + refPoint.x, refPoint.y));
            ifp.add(new LongPoint((long)(pageWidth * 100000.0f) - entry.width + refPoint.x, (long)(pageHeight * 100000.0f) - entry.height + refPoint.y));
            ifp.add(new LongPoint(refPoint.x, (long)(pageHeight * 100000.0f) - entry.height + refPoint.y));
            this.ifpCache.put(cacheKey, ifp);
            PolygonBinPacker.log(PolygonPackerLogLevel.trace, "IFP(%s) = %s", cacheKey, ifp);
        }
        ClipperPaths nfps = this.computeCombinedNfp(placed, entry);
        DefaultClipper clipper = new DefaultClipper();
        clipper.addPath(ifp, ClipperPolyType.SUBJECT, true);
        clipper.addPaths(nfps, ClipperPolyType.CLIP, true);
        ClipperPaths regions = new ClipperPaths();
        int fillType = ClipperPolyFillType.NON_ZERO;
        clipper.execute(ClipperJoinType.DIFFERENCE, regions, fillType, fillType);
        int regionCount = regions.size();
        for (int j = 0; j < regionCount; ++j) {
            regions.set(j, PolygonClipper.rotateToLowestPoint(regions.get(j)));
        }
        Collections.sort(regions, new PolygonAreaComparator());
        PolygonBinPacker.log(PolygonPackerLogLevel.trace, "CFRs = %s", regions);
        return regions;
    }

    public static void runLatched(ArrayList<Runnable> tasks) {
        CountDownLatch latch = new CountDownLatch(tasks.size());
        AtomicReference<Throwable> errorRef = new AtomicReference<>();
        for (Runnable task : tasks) {
            executor.submit(new Runnable() {
                @Override
                public void run() {
                    try {
                        task.run();
                    }
                    catch (Throwable t) {
                        errorRef.compareAndSet(null, t);
                    }
                    finally {
                        latch.countDown();
                    }
                }
            });
        }
        try {
            latch.await();
        }
        catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }
        Throwable error = errorRef.get();
        if (error != null) {
            throw error instanceof RuntimeException ? (RuntimeException)error : new RuntimeException(error);
        }
    }

    private ClipperPaths computeCombinedNfp(ArrayList<PackedPolygonEntry> placed, PackedPolygonEntry entry) {
        ClipperPaths nfps = new ClipperPaths();
        ArrayList<Runnable> tasks = new ArrayList<>(placed.size());
        for (PackedPolygonEntry placedEntry : placed) {
            tasks.add(new Runnable() {
                @Override
                public void run() {
                    String key = placedEntry.key + '-' + entry.key;
                    ClipperPath nfp = nfpCache.get(key);
                    if (nfp == null) {
                        nfp = PolygonClipper.computeNfp(placedEntry.clipperPath, entry.clipperPath);
                        nfpCache.put(key, nfp);
                        PolygonBinPacker.log(PolygonPackerLogLevel.trace, "NFP(%s) = %s", key, nfp);
                    }
                    ClipperPath translatedNfp = PolygonClipper.translate(nfp, placedEntry.x, placedEntry.y);
                    synchronized (nfps) {
                        nfps.add(translatedNfp);
                    }
                }
            });
        }
        PolygonBinPacker.runLatched(tasks);
        ClipperPaths combined = PolygonClipper.unionAll(nfps);
        PolygonBinPacker.log(PolygonPackerLogLevel.trace, "Combined NFP = %s", combined);
        return combined;
    }

    static void log(PolygonPackerLogLevel level, String format, Object ... args) {
        if (logLevel.ordinal() > level.ordinal()) {
            return;
        }
        EditorGlobals.logInfo(String.format("%5s", level.name().toUpperCase(Locale.ROOT)) + ": " + String.format(format, args));
    }

    /** Orders polygons largest area first (the order PolygonBinPacker places them in). */
    public static final class BinPackerAreaComparator implements Comparator<PackedPolygonEntry> {

        @Override
        public int compare(PackedPolygonEntry first, PackedPolygonEntry second) {
            return Long.compare(second.area, first.area);
        }
    }
}
