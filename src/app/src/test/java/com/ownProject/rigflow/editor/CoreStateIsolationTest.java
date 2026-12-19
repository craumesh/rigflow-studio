package com.ownProject.rigflow.editor;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.JsonWriter;
import com.badlogic.gdx.utils.OrderedSet;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.format.SkeletonBinaryExporter;
import com.ownProject.rigflow.editor.format.SkeletonJsonExporter;
import com.ownProject.rigflow.editor.importer.SkeletonFileImporter;
import com.ownProject.rigflow.editor.model.AnimationKey;
import com.ownProject.rigflow.editor.model.AnimationModel;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.TimelineGroupModel;
import com.ownProject.rigflow.editor.model.TimelineModel;
import com.ownProject.rigflow.editor.project.Project;
import com.ownProject.rigflow.editor.project.io.ProjectIO;
import com.ownProject.rigflow.editor.runtime.animation.RotateTimeline;
import com.ownProject.rigflow.editor.tool.RedundantKeyCleaner;
import com.ownProject.rigflow.editor.tool.SelectionManager;
import com.ownProject.rigflow.editor.undo.UndoManager;
import com.ownProject.rigflow.editor.utils.SparseFloatArray;
import com.ownProject.rigflow.test.ExportScenes;
import com.ownProject.rigflow.test.Test;
import com.ownProject.rigflow.test.TestFixtures;

import java.io.File;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * Tests for Commit 2A core shared-state isolation and data-structure hardening:
 * <ul>
 * <li>Shared mutable skeleton/animation selection arrays no longer alias across callers.</li>
 * <li>Non-interactive animation cleanup during export and CLI clean no longer pollutes UndoManager.</li>
 * <li>SparseFloatArray.setValues and equals/nearlyEquals handle sparse gaps, null, and wrong types safely.</li>
 * <li>AdvancedPrefs.getBoneScaleFactor reads this.boneScale rather than the global EditorGlobals.advancedPrefs.</li>
 * </ul>
 */
public class CoreStateIsolationTest {
    private static final class TestSelectionManager extends SelectionManager {
    }

    @Test(timeout = 120000)
    public void visibleAndSelectedSkeletonListsDoNotAlias() throws Exception {
        TestFixtures.headless(() -> {
            Project project = ExportScenes.fixture();
            SkeletonModel s1 = project.skeletons.first();
            SkeletonModel s2 = new SkeletonModel(s1, project);
            s2.name = s1.name + "_copy";
            project.skeletons.add(s2);
            s1.visible = true;
            s2.visible = true;
            assertEquals("two skeletons in project", 2, project.skeletons.size);
            assertTrue("s1 has animation", s1.animations.notEmpty());
            assertTrue("s1 has skins", s1.skins.notEmpty());

            Editor editor = TestFixtures.allocate(Editor.class);
            editor.project = project;
            editor.headlessFlag = true;
            SelectionManager selectionMgr = TestFixtures.allocate(TestSelectionManager.class);
            setField(selectionMgr, "selected", new OrderedSet<>());
            setField(selectionMgr, "selectedVertices", new Array<>());
            editor.selectionMgr = selectionMgr;
            // Initialize list fields needed by getActiveSkeleton / getActiveSkinSkeleton (uninitialized on Unsafe.allocateInstance)
            setField(editor, "animationBackHistory", new Array<>());
            setField(editor, "animationForwardHistory", new Array<>());
            setField(editor, "skinBackHistory", new Array<>());
            setField(editor, "skinForwardHistory", new Array<>());

            com.ownProject.rigflow.editor.tree.TreePanel prevTree = EditorGlobals.tree;
            EditorGlobals.tree = null;
            try {
                // 1. Visible skeletons returned as [s2, s1] in fresh non-aliasing lists
                Array<SkeletonModel> visible1 = editor.getVisibleSkeletons();
                assertEquals("visible count", 2, visible1.size);
                assertSame("visible first is last skeleton", s2, visible1.get(0));
                assertSame("visible second is first skeleton", s1, visible1.get(1));

                Array<SkeletonModel> visible2 = editor.getVisibleSkeletons();
                assertTrue("getVisibleSkeletons returns distinct Array instances", visible1 != visible2);

                // Calling selection/active queries when selection is empty and EditorGlobals.tree == null
                Array<SkeletonModel> selectedEmpty = editor.selectionMgr.getSelectedSkeletons();
                assertEquals("empty selection", 0, selectedEmpty.size);
                Array<SkeletonModel> orVisible = editor.getSelectedOrVisibleSkeletons();
                assertEquals("selected or visible count", 2, orVisible.size);
                assertTrue("orVisible distinct from visible1", orVisible != visible1);

                assertNotNull("active skeleton resolved", editor.getActiveSkeleton());
                assertNotNull("active skin skeleton resolved", editor.getActiveSkinSkeleton());

                // 2. Populating selectionMgr.selected with a bone from s1 does not affect prior lists
                BoneModel s1Bone = s1.bones.first();
                s1.animations.first().selected = true;
                editor.selectionMgr.selected.add(s1Bone);
                Array<SkeletonModel> selA = editor.selectionMgr.getSelectedSkeletons();
                Array<SkeletonModel> selB = editor.selectionMgr.getSelectedSkeletons();
                assertTrue("getSelectedSkeletons returns distinct Array instances", selA != selB);
                assertEquals("selected skeletons size", 1, selA.size);
                assertSame("selected skeleton is s1", s1, selA.first());

                Array<AnimationModel> animsA = editor.getSelectedAnimationsOfAnimatedSkeletons();
                Array<AnimationModel> animsB = editor.getSelectedAnimationsOfAnimatedSkeletons();
                assertTrue("getSelectedAnimationsOfAnimatedSkeletons returns distinct Array instances", animsA != animsB);
                assertEquals("selected animations count", 1, animsA.size);

                // Mutating returned lists must never corrupt earlier snapshots or subsequent calls
                selB.clear();
                animsB.clear();
                orVisible.removeIndex(0);
                visible2.clear();

                assertEquals("earlier selA unaffected by clearing selB", 1, selA.size);
                assertEquals("earlier animsA unaffected by clearing animsB", 1, animsA.size);
                assertEquals("earlier visible1 unaffected by clearing visible2 & mutating orVisible", 2, visible1.size);
                assertEquals("fresh call still sees selection", 1, editor.selectionMgr.getSelectedSkeletons().size);
                assertEquals("fresh call still sees animations", 1, editor.getSelectedAnimationsOfAnimatedSkeletons().size);
                assertEquals("fresh call still sees visible skeletons", 2, editor.getVisibleSkeletons().size);
            } finally {
                EditorGlobals.tree = prevTree;
            }
            return null;
        });
    }

    @Test(timeout = 120000)
    public void exportCleanUpAndCliCleanUpDoNotPolluteUndoManager() throws Exception {
        TestFixtures.headless(() -> {
            ProjectIO prevIo = EditorGlobals.editor.projectIO;
            File dir = TestFixtures.tempDir("rigflow-cleanup-undo");
            try {
                EditorGlobals.editor.projectIO = new ProjectIO();
                Project exportProject = makeProjectWithRedundantKey();
                Project cliProject = makeProjectWithRedundantKey();
                Project controlProject = makeProjectWithRedundantKey();

                UndoManager.setDisabled(false);
                UndoManager.clearHistory();
                UndoManager.markClean();

                long baselineHash = UndoManager.getStateHash();
                int baselineRecordId = UndoManager.getLatestRecordId();
                assertTrue("UndoManager starts clean", UndoManager.isClean());

                // 1. Export JSON & RFB with cleanUp=true on a skeleton containing a redundant middle key
                SkeletonModel exportSkel = exportProject.skeletons.first();
                new SkeletonJsonExporter().exportSkeleton(exportSkel, new FileHandle(new File(dir, "out.json")),
                        JsonWriter.OutputType.json, false, true, true, new StringBuilder());
                SkeletonBinaryExporter.INSTANCE.exportTo(exportSkel, new FileHandle(new File(dir, "out.rfb")),
                        true, true, new StringBuilder());
                UndoManager.commitGroup();

                assertEquals("JSON/RFB cleanUp export kept UndoManager stateHash", baselineHash, UndoManager.getStateHash());
                assertEquals("JSON/RFB cleanUp export kept UndoManager latestRecordId", baselineRecordId, UndoManager.getLatestRecordId());
                assertTrue("JSON/RFB cleanUp export kept UndoManager clean", UndoManager.isClean());

                // 2. CLI cleanUpProject on a project with a redundant key removes it without recording undo
                int removed = SkeletonFileImporter.cleanUpProject(cliProject);
                UndoManager.commitGroup();

                assertTrue("CLI cleanup removed redundant key", removed >= 1);
                assertEquals("CLI cleanUp kept UndoManager stateHash", baselineHash, UndoManager.getStateHash());
                assertEquals("CLI cleanUp kept UndoManager latestRecordId", baselineRecordId, UndoManager.getLatestRecordId());
                assertTrue("CLI cleanUp kept UndoManager clean", UndoManager.isClean());

                // 3. Control: interactive default RedundantKeyCleaner() DOES record undo
                AnimationModel controlAnim = controlProject.skeletons.first().animations.first();
                RedundantKeyCleaner interactiveCleaner = new RedundantKeyCleaner();
                interactiveCleaner.cleanUp(controlAnim);
                UndoManager.commitGroup();

                assertTrue("control cleaner removed key", interactiveCleaner.removedCount >= 1);
                assertTrue("interactive RedundantKeyCleaner incremented latestRecordId", UndoManager.getLatestRecordId() > baselineRecordId);
                assertFalse("interactive RedundantKeyCleaner marked UndoManager dirty", UndoManager.isClean());
            } finally {
                UndoManager.clearHistory();
                UndoManager.setDisabled(true);
                EditorGlobals.editor.projectIO = prevIo;
                TestFixtures.deleteRecursively(dir);
            }
            return null;
        });
    }

    @Test(timeout = 120000)
    public void sparseFloatArraySetValuesAndEqualsContract() {
        SparseFloatArray empty = new SparseFloatArray();
        empty.setValues(new float[0], 0);
        assertEquals("empty size", 0, empty.size);
        assertEquals("empty blocks", 0, empty.blocks.size);

        // Single block + multi-block with sparse null gaps (blocks 0, 2, 4 -> blocks 1 and 3 are null gaps)
        float[] dense = new float[520];
        dense[0] = 1.5f;
        dense[5] = -2.25f;
        dense[260] = 3.75f;
        dense[515] = 9.0f;

        SparseFloatArray arr = new SparseFloatArray();
        arr.setValues(dense, dense.length);
        assertEquals("multi-block size", dense.length, arr.size);
        assertEquals("blocks.size truncates to block 4 + 1", 5, arr.blocks.size);
        assertNull("gap block 1 is null", arr.blocks.get(1));
        assertNull("gap block 3 is null", arr.blocks.get(3));
        assertTrue("round-trip toFloatArray equals source", java.util.Arrays.equals(dense, arr.toFloatArray().toArray()));

        // Overwrite multi-block array with a smaller array (previously entered the buggy block-reuse loop)
        float[] smaller = new float[20];
        smaller[3] = 4.5f;
        arr.setValues(smaller, smaller.length);
        assertEquals("shrunk size", smaller.length, arr.size);
        assertEquals("shrunk blocks.size", 1, arr.blocks.size);
        assertTrue("shrunk values match", java.util.Arrays.equals(smaller, arr.toFloatArray().toArray()));

        // Overwrite again with a larger multi-block array starting in block 2 (block 0 and 1 null)
        float[] shifted = new float[300];
        shifted[270] = 7.25f;
        arr.setValues(shifted, shifted.length);
        assertEquals("shifted size", shifted.length, arr.size);
        assertEquals("shifted blocks.size", 3, arr.blocks.size);
        assertNull("leading block 0 is null", arr.blocks.get(0));
        assertNull("leading block 1 is null", arr.blocks.get(1));
        assertTrue("shifted values match", java.util.Arrays.equals(shifted, arr.toFloatArray().toArray()));

        // equals & nearlyEquals contracts
        SparseFloatArray copy = new SparseFloatArray(arr);
        assertTrue("self equals", arr.equals(arr));
        assertTrue("copy equals", arr.equals(copy));
        assertFalse("equals(null) must be false", arr.equals(null));
        assertFalse("equals wrong type must be false", arr.equals("not-a-sparse-array"));
        assertTrue("self nearlyEquals", arr.nearlyEquals(arr));
        assertTrue("copy nearlyEquals", arr.nearlyEquals(copy));
        assertFalse("nearlyEquals(null) must be false", arr.nearlyEquals(null));
    }

    @Test(timeout = 120000)
    public void advancedPrefsBoneScaleFactorUsesInstanceField() {
        AdvancedPrefs previousGlobal = EditorGlobals.advancedPrefs;
        try {
            AdvancedPrefs global = new AdvancedPrefs();
            global.boneScale = 1.0f;
            EditorGlobals.advancedPrefs = global;

            AdvancedPrefs small = new AdvancedPrefs();
            small.boneScale = 0.5f;
            AdvancedPrefs large = new AdvancedPrefs();
            large.boneScale = 2.0f;

            assertNear("global 1.0", 1.0f, global.getBoneScaleFactor(), 1e-6f);
            assertNear("instance 0.5", 0.65f, small.getBoneScaleFactor(), 1e-6f);
            assertNear("instance 2.0", 1.7f, large.getBoneScaleFactor(), 1e-6f);
        } finally {
            EditorGlobals.advancedPrefs = previousGlobal;
        }
    }

    private static Project makeProjectWithRedundantKey() throws Exception {
        Project project = ExportScenes.fixture();
        SkeletonModel skel = project.skeletons.first();
        AnimationModel anim = skel.animations.first();
        TimelineModel rotTimeline = null;
        for (TimelineGroupModel group : anim.timelineGroups) {
            for (TimelineModel tl : group.timelines) {
                if (tl.timelineClass == RotateTimeline.class) {
                    rotTimeline = tl;
                    break;
                }
            }
            if (rotTimeline != null) break;
        }
        assertNotNull("RotateTimeline in fixture", rotTimeline);
        rotTimeline.keys.clear();
        AnimationKey k0 = new AnimationKey(rotTimeline);
        k0.time = 0.0f;
        k0.setAngle(45.0f);
        AnimationKey k1 = new AnimationKey(rotTimeline);
        k1.time = 5.0f;
        k1.setAngle(45.0f);
        AnimationKey k2 = new AnimationKey(rotTimeline);
        k2.time = 10.0f;
        k2.setAngle(45.0f);
        AnimationKey k3 = new AnimationKey(rotTimeline);
        k3.time = 15.0f;
        k3.setAngle(90.0f);
        rotTimeline.keys.addAll(k0, k1, k2, k3);
        return project;
    }

    private static void setField(Object target, String name, Object value) throws Exception {
        for (Class<?> c = target.getClass(); c != null; c = c.getSuperclass()) {
            try {
                java.lang.reflect.Field field = c.getDeclaredField(name);
                field.setAccessible(true);
                field.set(target, value);
                return;
            } catch (NoSuchFieldException ignored) {
            }
        }
        throw new NoSuchFieldException(name + " on " + target.getClass().getName());
    }

    private static void assertNear(String message, float expected, float actual, float tolerance) {
        assertTrue(message + ": expected <" + expected + "> +- " + tolerance + " but was <" + actual + ">", Math.abs(expected - actual) <= tolerance);
    }
}
