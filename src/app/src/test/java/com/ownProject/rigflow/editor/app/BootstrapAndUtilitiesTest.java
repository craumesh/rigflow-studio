package com.ownProject.rigflow.editor.app;

import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.FloatArray;
import com.ownProject.rigflow.editor.PrefsRecent;
import com.ownProject.rigflow.editor.files.RecentPathType;
import com.ownProject.rigflow.editor.model.RenderPassContext;
import com.ownProject.rigflow.editor.runtime.Bone;
import com.ownProject.rigflow.editor.runtime.BoneData;
import com.ownProject.rigflow.editor.runtime.Skeleton;
import com.ownProject.rigflow.editor.runtime.SkeletonData;
import com.ownProject.rigflow.editor.runtime.Slot;
import com.ownProject.rigflow.editor.runtime.SlotData;
import com.ownProject.rigflow.editor.utils.RecentPath;
import com.ownProject.rigflow.editor.utils.RecentPaths;
import com.ownProject.rigflow.test.TempHome;
import com.ownProject.rigflow.test.Test;
import com.ownProject.rigflow.test.TestFixtures;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;

import static com.ownProject.rigflow.test.Assert.*;

/** Unit tests for extracted EditorGlobals utilities, EditorBootstrap, PrefsRecent seeding, and RenderPassContext. */
public class BootstrapAndUtilitiesTest {
    private static void assertNear(String message, float expected, float actual, float tolerance) {
        assertTrue(message + ": expected " + expected + " +/- " + tolerance + ", got " + actual,
                Math.abs(expected - actual) <= tolerance);
    }

    @Test
    public void geometryUtilsAngleSnapSegmentAndFormatting() {
        assertNear("normalizeAngle 270 -> -90", -90.0f, GeometryUtils.normalizeAngle(270.0f), 1e-4f);
        assertNear("normalizeAngle -180 -> 180", 180.0f, GeometryUtils.normalizeAngle(-180.0f), 1e-4f);
        assertNear("positiveAngle -45 -> 315", 315.0f, GeometryUtils.positiveAngle(-45.0f), 1e-4f);
        assertEquals("formatRounded trims .0", "12", GeometryUtils.formatRounded(12.001f, 2));
        assertNear("parseFloat handles comma and NaN", 1.5f, GeometryUtils.parseFloat("1,5"), 1e-5f);
        assertNear("parseFloat NaN -> 0", 0.0f, GeometryUtils.parseFloat("NaN"), 1e-5f);
        assertTrue("crossing segments intersect", GeometryUtils.segmentsIntersect(new Vector2(0, 0), new Vector2(10, 10), new Vector2(0, 10), new Vector2(10, 0)));
        assertFalse("parallel segments do not intersect", GeometryUtils.segmentsIntersect(0, 0, 10, 0, 0, 2, 10, 2));
        assertTrue("segment intersects rect", GeometryUtils.segmentIntersectsRect(2, 2, 4, 4, 0, 3, 8, 3));
        assertNear("ceilSnap near int", 5.0f, GeometryUtils.ceilSnap(5.0002f), 1e-5f);
        assertNear("floorSnap near next int", 6.0f, GeometryUtils.floorSnap(5.9995f), 1e-5f);
        Vector3 v = GeometryUtils.legacyScreenCoords(new Vector3(10, 20, 0));
        assertNear("legacyScreenCoords y+1", 21.0f, v.y, 1e-5f);
    }

    @Test
    public void pathFileUtilsPathParsingSanitizeAndCauseChain() {
        assertEquals("name without ext", "hero", PathFileUtils.getNameWithoutExtension("dir/sub/hero.json"));
        assertEquals("file name", "hero.json", PathFileUtils.getFileName("dir/sub/hero.json"));
        assertEquals("parent path", "dir/sub/", PathFileUtils.getParentPath("dir/sub/hero.json"));
        assertEquals("extension", ".json", PathFileUtils.getExtension("dir/sub/hero.json"));
        assertEquals("removeExtension", "dir/sub/hero", PathFileUtils.removeExtension("dir/sub/hero.json"));
        assertEquals("sanitizeFileName", "a_b_c", PathFileUtils.sanitizeFileName("a/b:c"));
        assertEquals("zeroPad", "007", PathFileUtils.zeroPad(7, 100));
        assertEquals("joinValues", "bone: arm, slot: hand", PathFileUtils.joinValues("bone:", "arm", "slot:", "hand"));

        IllegalStateException root = new IllegalStateException("root problem");
        IOException mid = new IOException("mid problem", root);
        RuntimeException outer = new RuntimeException("outer", mid);
        assertTrue("hasCause IllegalStateException", PathFileUtils.hasCause(outer, IllegalStateException.class));
        assertEquals("getCauseMessage", "root problem", PathFileUtils.getCauseMessage(outer, IllegalStateException.class));
        assertEquals("indexOf", 1, PathFileUtils.indexOf("b", new String[]{"a", "b", "c"}));
    }

    @Test
    public void editorLocalizationStripsHintsWithoutLocalization() {
        assertEquals("plain key", "New Project", EditorLocalization.stripLocalizationHint("New Project#startcaps"));
        assertEquals("no hint", "Cancel", EditorLocalization.stripLocalizationHint("Cancel"));
    }

    @Test
    public void prefsRecentSeedsHomeFavoriteWithoutMainThread() throws Exception {
        TempHome.run("rigflow-bootstrap-prefs", data -> {
            File recentFile = new File(data, "recent.json");
            recentFile.delete();
            boolean prevHeadless = EditorGlobals.editor.headlessFlag;
            Thread prevMain = EditorGlobals.editor.mainThread;
            try {
                EditorGlobals.editor.headlessFlag = false;
                EditorGlobals.editor.mainThread = null;
                PrefsRecent loaded = PrefsRecent.loadRecentPrefs();
                assertNotNull("loadRecentPrefs returns instance", loaded);
                assertTrue("loadRecentPrefs writes recent.json", recentFile.isFile());
            } finally {
                EditorGlobals.editor.headlessFlag = prevHeadless;
                EditorGlobals.editor.mainThread = prevMain;
            }

            File favDir = Files.createTempDirectory(data.toPath(), "home-fav").toFile();
            PrefsRecent manual = new PrefsRecent();
            assertTrue("seedHomeFavorite adds missing favorite", PrefsRecent.seedHomeFavorite(manual, favDir));
            RecentPaths dirs = (RecentPaths)manual.recentDirs.get(RecentPathType.dirs.name());
            assertNotNull("dirs bucket created", dirs);
            assertEquals("one favorite added", 1, dirs.paths.size);
            RecentPath entry = dirs.paths.first();
            assertTrue("entry marked favorite", entry.favorite);
            assertFalse("duplicate seedHomeFavorite does not duplicate", PrefsRecent.seedHomeFavorite(manual, favDir));
            assertEquals("still one favorite after duplicate call", 1, dirs.paths.size);
            TestFixtures.deleteRecursively(favDir);
        });
    }

    @Test
    public void renderPassContextReentrantSuppressionAndDeformSync() {
        Skeleton skeleton = new Skeleton(new SkeletonData());
        BoneData boneData = new BoneData(0, "root", null);
        Bone bone = new Bone(boneData, skeleton, null);
        Slot slot = new Slot(new SlotData(0, "s1", boneData), bone);
        FloatArray weights = new FloatArray(new float[]{1.0f, 2.0f});

        assertTrue("default allows deform sync", RenderPassContext.shouldApplyEditorDeform());
        RenderPassContext.syncSlotDeform(slot, weights, true);
        assertEquals("unsuppressed animate mode populates slot.deform", 2, slot.deform.size);

        try (RenderPassContext.Scope outer = RenderPassContext.suppressEditorDeform()) {
            assertFalse("suppressed under outer scope", RenderPassContext.shouldApplyEditorDeform());
            try (RenderPassContext.Scope inner = RenderPassContext.suppressEditorDeform()) {
                assertFalse("suppressed under nested scope", RenderPassContext.shouldApplyEditorDeform());
                RenderPassContext.syncSlotDeform(slot, new FloatArray(), false);
                assertEquals("suppressed syncSlotDeform preserves slot.deform", 2, slot.deform.size);
                inner.close();
                inner.close(); // idempotent close
            }
            assertFalse("outer scope stays suppressed after double inner close", RenderPassContext.shouldApplyEditorDeform());
        }
        assertTrue("deform sync re-enabled after all scopes closed", RenderPassContext.shouldApplyEditorDeform());

        RenderPassContext.syncSlotDeform(slot, weights, false);
        assertEquals("unsuppressed setup mode clears slot.deform", 0, slot.deform.size);
    }

    @Test
    public void editorBootstrapPhaseOrdering() {
        EditorBootstrap.Phase prev = EditorBootstrap.currentPhase();
        try {
            EditorBootstrap.resetForTest();
            assertEquals("reset to UNINITIALIZED", EditorBootstrap.Phase.UNINITIALIZED, EditorBootstrap.currentPhase());
            assertThrows("UI_READY before CORE_READY", IllegalStateException.class,
                    () -> EditorBootstrap.markPhase(EditorBootstrap.Phase.UI_READY));
            EditorBootstrap.markPhase(EditorBootstrap.Phase.PREFS_LOADED);
            assertThrows("RUNNING before UI_READY", IllegalStateException.class,
                    () -> EditorBootstrap.markPhase(EditorBootstrap.Phase.RUNNING));
            EditorBootstrap.markPhase(EditorBootstrap.Phase.CORE_READY);
            EditorBootstrap.markPhase(EditorBootstrap.Phase.UI_READY);
            EditorBootstrap.markPhase(EditorBootstrap.Phase.RUNNING);
            assertEquals("reached RUNNING", EditorBootstrap.Phase.RUNNING, EditorBootstrap.currentPhase());
        } finally {
            EditorBootstrap.resetForTest();
            if (prev.ordinal() >= EditorBootstrap.Phase.PREFS_LOADED.ordinal()) EditorBootstrap.markPhase(EditorBootstrap.Phase.PREFS_LOADED);
            if (prev.ordinal() >= EditorBootstrap.Phase.CORE_READY.ordinal()) EditorBootstrap.markPhase(EditorBootstrap.Phase.CORE_READY);
            if (prev.ordinal() >= EditorBootstrap.Phase.UI_READY.ordinal()) EditorBootstrap.markPhase(EditorBootstrap.Phase.UI_READY);
            if (prev.ordinal() >= EditorBootstrap.Phase.RUNNING.ordinal()) EditorBootstrap.markPhase(EditorBootstrap.Phase.RUNNING);
        }
    }
}
