package com.ownProject.rigflow.editor.model;

import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.Editor;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.project.Project;
import com.ownProject.rigflow.editor.project.io.ProjectIO;
import com.ownProject.rigflow.editor.runtime.animation.CurveType;
import com.ownProject.rigflow.editor.runtime.animation.DeformTimeline;
import com.ownProject.rigflow.editor.tool.SelectionManager;
import com.ownProject.rigflow.editor.ui.EditorUi;
import com.ownProject.rigflow.editor.undo.UndoEngine;
import com.ownProject.rigflow.editor.undo.UndoManager;
import com.ownProject.rigflow.editor.undo.UndoRecord;
import com.ownProject.rigflow.editor.undo.UndoRefreshListener;
import com.ownProject.rigflow.test.ExportScenes;
import com.ownProject.rigflow.test.Test;
import com.ownProject.rigflow.test.TestFixtures;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * Unit tests for model/UI decoupling: decoupling {@code editor.model} and {@code editor.undo} from direct UI updates via
 * {@link ModelUiPort}, {@link ModelUiBridge}, {@link ModelChangeScope}, {@link UndoRefreshListener}, and
 * {@link UndoEngine}.
 */
public class ModelUiDecouplingTest {
    private static final class RecordingModelUiPort implements ModelUiPort {
        int rebuildDopesheetRowsCalls;
        int updateToolbarCalls;
        int invalidateAudioKeyListCalls;
        int confirmDeformKeysCalls;
        int confirmWeightsCalls;
        boolean nextConfirmResult = true;
        final List<String> toasts = new ArrayList<>();
        final List<String> stickyToasts = new ArrayList<>();
        final List<SkeletonModel> dirtyAnimationSkeletons = new ArrayList<>();
        final List<SkeletonModel> dirtySkinSkeletons = new ArrayList<>();
        final List<TreeFolderModel> dirtyFolders = new ArrayList<>();
        final List<SkeletonModel> rebuiltSkeletonTrees = new ArrayList<>();
        final List<SkeletonModel> updatedDrawOrderSkeletons = new ArrayList<>();

        @Override
        public void rebuildDopesheetRows() {
            ++this.rebuildDopesheetRowsCalls;
        }

        @Override
        public void updateToolbar() {
            ++this.updateToolbarCalls;
        }

        @Override
        public void showToast(String localizedMessage) {
            this.toasts.add(localizedMessage);
        }

        @Override
        public void showStickyToast(String localizedMessage) {
            this.stickyToasts.add(localizedMessage);
        }

        @Override
        public void markAnimationTreesDirty(SkeletonModel skeleton) {
            this.dirtyAnimationSkeletons.add(skeleton);
        }

        @Override
        public void markSkinTreesDirty(SkeletonModel skeleton) {
            this.dirtySkinSkeletons.add(skeleton);
        }

        @Override
        public void markFolderTreesDirty(TreeFolderModel folder) {
            this.dirtyFolders.add(folder);
        }

        @Override
        public void rebuildSkeletonTree(SkeletonModel skeleton, boolean restoreSelection, boolean updateAllAttachments) {
            this.rebuiltSkeletonTrees.add(skeleton);
        }

        @Override
        public void updateDrawOrderNodes(SkeletonModel skeleton) {
            this.updatedDrawOrderSkeletons.add(skeleton);
        }

        @Override
        public void invalidateAudioKeyList() {
            ++this.invalidateAudioKeyListCalls;
        }

        @Override
        public void confirmRemoveDeformKeys(VertexAttachmentModel attachment, ConfirmationCallback callback) {
            ++this.confirmDeformKeysCalls;
            if (callback != null) {
                callback.onConfirm(this.nextConfirmResult);
            }
        }

        @Override
        public void confirmRemoveWeights(VertexAttachmentModel sourceAttachment, ConfirmationCallback callback) {
            ++this.confirmWeightsCalls;
            if (callback != null) {
                callback.onConfirm(this.nextConfirmResult);
            }
        }
    }

    @Test(timeout = 120000)
    public void deleteBoneCoalescesDopesheetRebuildsAndDeduplicatesConstraintToasts() throws Exception {
        TestFixtures.headless(() -> {
            Project project = ExportScenes.fixture();
            SkeletonModel skeleton = TestFixtures.skeleton(project);
            // Delete arm_upper (which owns child arm_lower -> 손목, slots/keys, and arm-ik constraint),
            // plus attach an extra TransformConstraint targeting 손목 so recursive deletion removes multiple
            // bones, slots, and multiple constraints in one operation.
            BoneModel armUpper = skeleton.findBone("arm_upper");
            BoneModel wrist = skeleton.findBone("손목");
            assertNotNull("arm_upper exists", armUpper);
            assertNotNull("wrist exists", wrist);

            TransformConstraintModel extraConstraint = new TransformConstraintModel();
            extraConstraint.skeleton = skeleton;
            extraConstraint.name = "extra-wrist-tc";
            extraConstraint.targetBone = wrist;
            extraConstraint.bones.add(armUpper);
            skeleton.transformConstraints.add(extraConstraint);
            skeleton.constraints.add(extraConstraint);

            RecordingModelUiPort recordingPort = new RecordingModelUiPort();
            ModelUiPort previousPort = ModelUiBridge.setPort(recordingPort);
            EditorUi previousUi = EditorGlobals.ui;
            EditorGlobals.ui = null;
            try {
                skeleton.updateWorldTransform();
                int deleted = skeleton.deleteBone(armUpper, 0);
                assertTrue("deleted arm subtree (>= 3 bones)", deleted >= 3);
                assertEquals("dopesheet rebuildRows coalesced to exactly once", 1, recordingPort.rebuildDopesheetRowsCalls);
                String expectedToast = EditorGlobals.localize("Constraints have been deleted.");
                int constraintToastCount = 0;
                for (String toast : recordingPort.stickyToasts) {
                    if (expectedToast.equals(toast)) {
                        ++constraintToastCount;
                    }
                }
                assertEquals("repeated constraint deletion toast deduplicated to 1", 1, constraintToastCount);
                assertFalse("extra constraint removed", skeleton.transformConstraints.contains(extraConstraint, true));
            } finally {
                EditorGlobals.ui = previousUi;
                ModelUiBridge.setPort(previousPort);
            }
            return null;
        });
    }

    @Test(timeout = 120000)
    public void headlessModelMutationsRunWithoutUiOrNpe() throws Exception {
        TestFixtures.headless(() -> {
            Project project = ExportScenes.fixture();
            SkeletonModel skeleton = TestFixtures.skeleton(project);
            Editor editor = EditorGlobals.editor;
            Project previousProject = editor.project;
            editor.project = project;
            ensureEditorHistoryCollections(editor);

            ModelUiPort previousPort = ModelUiBridge.setPort(ModelUiPort.NOOP);
            EditorUi previousUi = EditorGlobals.ui;
            EditorGlobals.ui = null;
            try {
                skeleton.updateWorldTransform();
                // 1. Delete an attachment
                SlotModel multiTargetSlot = skeleton.findSlot("arm_slot");
                assertNotNull("arm_slot exists", multiTargetSlot);
                int beforeAttachments = skeleton.attachments.size;
                AttachmentModel toDeleteAttachment = null;
                for (AttachmentModel candidate : skeleton.attachments) {
                    if (candidate.slot == multiTargetSlot) {
                        toDeleteAttachment = candidate;
                        break;
                    }
                }
                assertNotNull("attachment in arm_slot", toDeleteAttachment);
                skeleton.deleteAttachment(toDeleteAttachment, true, true);
                assertTrue("attachment count decreased", skeleton.attachments.size < beforeAttachments);

                // 2. Delete a slot
                SlotModel slotToDelete = skeleton.findSlot("body_slot");
                assertNotNull("body_slot exists", slotToDelete);
                skeleton.deleteSlot(slotToDelete, true);
                assertFalse("body_slot removed", skeleton.slots.contains(slotToDelete, true));

                // 3. Delete a bone subtree headlessly
                BoneModel tail1 = skeleton.findBone("tail1");
                assertNotNull("tail1 exists", tail1);
                int deletedTail = skeleton.deleteBone(tail1, 0);
                assertEquals("deleted tail1 + tail2", 2, deletedTail);
                assertFalse("tail1 removed", skeleton.bones.contains(tail1, true));

                // 4. Delete a skin headlessly
                SkinModel altSkin = null;
                for (SkinModel candidateSkin : skeleton.skins) {
                    if ("alt".equals(candidateSkin.name)) {
                        altSkin = candidateSkin;
                        break;
                    }
                }
                assertNotNull("alt skin exists", altSkin);
                altSkin.delete();
                assertFalse("alt skin deleted", skeleton.skins.contains(altSkin, true));

                // 5. TreeFolderModel mutations headlessly
                TreeFolderModel folder = new TreeFolderModel("sample_folder", skeleton, skeleton.animationsRoot);
                skeleton.animationsRoot.addFolder(folder);
                assertTrue("folder added", skeleton.animationsRoot.subfolders.contains(folder, true));
                folder.setItemName("sample_folder_renamed", true);
                assertEquals("folder renamed", "sample_folder_renamed", folder.getItemName());

                AnimationModel anim = skeleton.animations.first();
                anim.setItemName("sample_anim_renamed", true);
                assertEquals("animation renamed", "sample_anim_renamed", anim.getItemName());
                folder.addItem(anim, false);
                assertSame("animation moved to folder", folder, anim.getFolder());
                folder.removeItem(anim);
                skeleton.animationsRoot.addItem(anim, false);
                folder.delete();
                assertFalse("folder deleted", skeleton.animationsRoot.subfolders.contains(folder, true));

                // 6. Event rename + animation rebuild + runtime sync + key curve application headlessly
                if (skeleton.events.notEmpty()) {
                    EventModel event = skeleton.events.first();
                    event.setItemName("sample_event", true);
                    assertEquals("event renamed", "sample_event", event.getItemName());
                }
                anim.selected = true;
                skeleton.updateWorldTransform();
                anim.rebuildAnimation();
                skeleton.syncFromRuntime();

                AnimationKey testKey = new AnimationKey(anim.summaryGroup);
                testKey.curveType = CurveType.linear;
                assertEquals("HEADLESS NOOP dopesheet loop end frame", -1.0f, ModelUiBridge.getDopesheetLoopEndFrame());
                assertFalse("HEADLESS NOOP stepped playback", ModelUiBridge.isSteppedPlaybackEnabled());
            } finally {
                EditorGlobals.ui = previousUi;
                ModelUiBridge.setPort(previousPort);
                editor.project = previousProject;
            }
            return null;
        });
    }

    @Test(timeout = 120000)
    public void modelChangeScopeNestedReentrancyDoubleCloseAndExceptionRecovery() throws Exception {
        TestFixtures.headless(() -> {
            Project project = ExportScenes.fixture();
            SkeletonModel skeleton = TestFixtures.skeleton(project);
            TreeFolderModel rootFolder = skeleton.animationsRoot;

            RecordingModelUiPort port = new RecordingModelUiPort();
            ModelUiPort previousPort = ModelUiBridge.setPort(port);
            try {
                assertFalse("scope starts inactive", ModelChangeScope.isActive());
                assertEquals("initial depth 0", 0, ModelChangeScope.getDepth());

                // 3-level nested scope with duplicate notifications across levels
                try (ModelChangeScope outer = ModelChangeScope.begin()) {
                    assertTrue("outer scope active", ModelChangeScope.isActive());
                    assertEquals("depth 1", 1, ModelChangeScope.getDepth());
                    ModelUiBridge.showToast("Toast A");
                    ModelUiBridge.showStickyToast("Sticky A");
                    ModelUiBridge.rebuildDopesheetRows();

                    try (ModelChangeScope middle = ModelChangeScope.begin()) {
                        assertEquals("depth 2", 2, ModelChangeScope.getDepth());
                        ModelUiBridge.showToast("Toast A");
                        ModelUiBridge.showToast("Toast B");
                        ModelUiBridge.markAnimationTreesDirty(skeleton);
                        ModelUiBridge.markSkinTreesDirty(skeleton);
                        ModelUiBridge.invalidateAudioKeyList();

                        try (ModelChangeScope inner = ModelChangeScope.begin()) {
                            assertEquals("depth 3", 3, ModelChangeScope.getDepth());
                            ModelUiBridge.showStickyToast("Sticky A");
                            ModelUiBridge.showStickyToast("Sticky B");
                            ModelUiBridge.markAnimationTreesDirty(skeleton);
                            ModelUiBridge.markSkinTreesDirty(skeleton);
                            ModelUiBridge.markFolderTreesDirty(rootFolder);
                            ModelUiBridge.markFolderTreesDirty(rootFolder);
                            ModelUiBridge.rebuildDopesheetRows();
                            ModelUiBridge.updateToolbar();
                            ModelUiBridge.updateToolbar();
                        }
                        assertEquals("still nothing flushed at depth 2", 0, port.rebuildDopesheetRowsCalls);
                        assertEquals("still no toasts at depth 2", 0, port.stickyToasts.size());
                    }
                    assertEquals("still nothing flushed at depth 1", 0, port.rebuildDopesheetRowsCalls);
                    assertEquals("still no animations marked dirty at depth 1", 0, port.dirtyAnimationSkeletons.size());

                    // Double close on an inner scope must be a safe no-op
                    ModelChangeScope doubleClosed = ModelChangeScope.begin();
                    assertEquals("depth 2 before double close", 2, ModelChangeScope.getDepth());
                    doubleClosed.close();
                    doubleClosed.close();
                    assertEquals("depth restored to 1 after double close", 1, ModelChangeScope.getDepth());
                }

                assertFalse("scope inactive after outer close", ModelChangeScope.isActive());
                assertEquals("depth 0 after outer close", 0, ModelChangeScope.getDepth());
                assertEquals("dopesheet rows rebuilt once", 1, port.rebuildDopesheetRowsCalls);
                assertEquals("toolbar updated once", 1, port.updateToolbarCalls);
                assertEquals("audio key list invalidated once", 1, port.invalidateAudioKeyListCalls);
                assertEquals("folder dirty flushed once", 1, port.dirtyFolders.size());
                assertEquals("animation tree dirty flushed once", 1, port.dirtyAnimationSkeletons.size());
                assertEquals("skin tree dirty flushed once", 1, port.dirtySkinSkeletons.size());
                assertEquals("2 unique regular toasts", 2, port.toasts.size());
                assertEquals("2 unique sticky toasts", 2, port.stickyToasts.size());

                // Exception unwinding test
                RecordingModelUiPort afterExceptionPort = new RecordingModelUiPort();
                ModelUiBridge.setPort(afterExceptionPort);
                try (ModelChangeScope failingScope = ModelChangeScope.begin()) {
                    ModelUiBridge.rebuildDopesheetRows();
                    ModelUiBridge.showStickyToast("Unwound Sticky");
                    throw new IllegalStateException("simulated failure");
                } catch (IllegalStateException expected) {
                    // expected
                }
                assertFalse("depth 0 restored after exception", ModelChangeScope.isActive());
                assertEquals("depth is 0", 0, ModelChangeScope.getDepth());
                // Subsequent immediate dispatch and empty scope must not carry leaked state
                try (ModelChangeScope emptyNextScope = ModelChangeScope.begin()) {
                    assertEquals("depth 1", 1, ModelChangeScope.getDepth());
                }
                RecordingModelUiPort cleanCheckPort = new RecordingModelUiPort();
                ModelUiBridge.setPort(cleanCheckPort);
                ModelUiBridge.showToast("Immediate");
                assertEquals("immediate toast dispatched without waiting", 1, cleanCheckPort.toasts.size());
                assertEquals("no leaked sticky toasts", 0, cleanCheckPort.stickyToasts.size());
            } finally {
                ModelUiBridge.setPort(previousPort);
            }
            return null;
        });
    }

    @Test(timeout = 120000)
    public void confirmRemoveDeformKeysAndWeightsRouteThroughPort() throws Exception {
        TestFixtures.headless(() -> {
            Project project = ExportScenes.fixture();
            SkeletonModel skeleton = TestFixtures.skeleton(project);
            SlotModel meshSlot = skeleton.findSlot("mesh_slot");
            assertNotNull("mesh_slot exists", meshSlot);
            AttachmentModel rawMesh = skeleton.findAttachmentModel(meshSlot, "cloth");
            assertTrue("cloth is VertexAttachmentModel", rawMesh instanceof VertexAttachmentModel);
            VertexAttachmentModel cloth = (VertexAttachmentModel)rawMesh;
            assertTrue("cloth is weighted across >= 2 bones", cloth.weights.bones.size >= 2);
            if (!cloth.isKeyedInAnimations()) {
                AnimationModel anim = skeleton.animations.first();
                TimelineModel deform = anim.getDeformTimeline(cloth.slot.bone, cloth.slot, cloth);
                AnimationKey key = new AnimationKey(deform);
                key.time = 1.0f;
                deform.insertKey(key, false);
            }
            assertTrue("cloth has deform keys", cloth.isKeyedInAnimations());

            ModelUiPort previousPort = ModelUiBridge.setPort(ModelUiPort.NOOP);
            EditorUi previousUi = EditorGlobals.ui;
            EditorGlobals.ui = null;
            try {
                boolean[] noopDeformResult = new boolean[1];
                boolean[] noopWeightsResult = new boolean[1];
                noopDeformResult[0] = true;
                noopWeightsResult[0] = true;
                VertexAttachmentModel.confirmRemoveDeformKeys(cloth, confirmed -> noopDeformResult[0] = confirmed);
                VertexAttachmentModel.confirmRemoveWeights(cloth, confirmed -> noopWeightsResult[0] = confirmed);
                assertFalse("NOOP port cancels deform key removal safely", noopDeformResult[0]);
                assertFalse("NOOP port cancels weight removal safely", noopWeightsResult[0]);

                RecordingModelUiPort port = new RecordingModelUiPort();
                port.nextConfirmResult = true;
                ModelUiBridge.setPort(port);

                boolean[] portDeformResult = new boolean[1];
                boolean[] portWeightsResult = new boolean[1];
                VertexAttachmentModel.confirmRemoveDeformKeys(cloth, confirmed -> portDeformResult[0] = confirmed);
                VertexAttachmentModel.confirmRemoveWeights(cloth, confirmed -> portWeightsResult[0] = confirmed);

                assertEquals("deform confirmation routed once", 1, port.confirmDeformKeysCalls);
                assertEquals("weights confirmation routed once", 1, port.confirmWeightsCalls);
                assertTrue("deform callback propagated confirmation", portDeformResult[0]);
                assertTrue("weights callback propagated confirmation", portWeightsResult[0]);
            } finally {
                EditorGlobals.ui = previousUi;
                ModelUiBridge.setPort(previousPort);
            }
            return null;
        });
    }

    @Test(timeout = 120000)
    public void undoManagerDecouplesUiRefreshAndPreservesReflectionContracts() throws Exception {
        TestFixtures.headless(() -> {
            Project project = ExportScenes.fixture();
            SkeletonModel skeleton = TestFixtures.skeleton(project);
            BoneModel hip = skeleton.findBone("hip");
            assertNotNull("hip bone exists", hip);
            float originalX = hip.setupX;
            float modifiedX = originalX + 42.5f;

            Editor editor = EditorGlobals.editor;
            Project previousProject = editor.project;
            ProjectIO previousIo = editor.projectIO;
            EditorUi previousUi = EditorGlobals.ui;
            UndoRefreshListener previousListener = UndoManager.getRefreshListener();

            editor.project = project;
            editor.projectIO = new ProjectIO();
            EditorGlobals.ui = null;

            // Verify reflection contracts used by UndoManagerTest and ImportDialogDriver
            Field undoRecordField = UndoManager.class.getDeclaredField("undoRecord");
            undoRecordField.setAccessible(true);
            Field isBatchingField = UndoManager.class.getDeclaredField("isBatching");
            isBatchingField.setAccessible(true);
            Field undoHistoryField = UndoManager.class.getDeclaredField("undoHistory");
            undoHistoryField.setAccessible(true);
            Object historyObj = undoHistoryField.get(null);
            Field undoStackField = historyObj.getClass().getDeclaredField("undoStack");
            undoStackField.setAccessible(true);

            List<Integer> callbackTargetCounts = new ArrayList<>();
            List<Object> callbackTargets = new ArrayList<>();
            try {
                UndoManager.setDisabled(false);
                UndoManager.clearHistory();
                UndoManager.markClean();
                assertNotNull("pending undoRecord non-null", undoRecordField.get(null));
                UndoManager.setBatching(true);
                assertTrue("isBatching true reflected", isBatchingField.getBoolean(null));
                UndoManager.setBatching(false);
                assertFalse("isBatching false reflected", isBatchingField.getBoolean(null));

                UndoManager.setRefreshListener(changed -> {
                    callbackTargetCounts.add(changed.size);
                    for (Object obj : changed) {
                        callbackTargets.add(obj);
                    }
                });

                UndoManager.beginAndRecord(hip);
                UndoRecord livePending = (UndoRecord)undoRecordField.get(null);
                assertNotNull("live pending record present", livePending);
                hip.setupX = modifiedX;
                UndoManager.commitGroup();

                Array<?> stack = (Array<?>)undoStackField.get(historyObj);
                assertEquals("undo stack has 1 record", 1, stack.size);
                assertNear("bone setupX updated", modifiedX, hip.setupX, 1e-4f);

                // Undo headlessly with listener
                UndoManager.undo();
                assertNear("bone setupX restored on undo", originalX, hip.setupX, 1e-4f);
                assertEquals("listener fired once on undo", 1, callbackTargetCounts.size());
                assertTrue("listener received bone target on undo", callbackTargets.contains(hip));

                // Redo headlessly with listener
                assertTrue("canRedo is true", UndoManager.canRedo());
                UndoManager.redo();
                assertNear("bone setupX re-applied on redo", modifiedX, hip.setupX, 1e-4f);
                assertEquals("listener fired twice after redo", 2, callbackTargetCounts.size());

                // Verify UndoRefreshListener.NOOP executes without NPE even when EditorGlobals.ui == null
                UndoManager.setRefreshListener(UndoRefreshListener.NOOP);
                UndoManager.undo();
                assertNear("bone setupX restored with NOOP listener", originalX, hip.setupX, 1e-4f);
            } finally {
                UndoManager.clearHistory();
                UndoManager.setRefreshListener(previousListener);
                EditorGlobals.ui = previousUi;
                editor.project = previousProject;
                editor.projectIO = previousIo;
            }
            return null;
        });
    }

    @Test(timeout = 120000)
    public void standaloneUndoEngineOperatesIndependentlyOfStaticUndoManager() throws Exception {
        TestFixtures.headless(() -> {
            Project project = ExportScenes.fixture();
            SkeletonModel skeleton = TestFixtures.skeleton(project);
            BoneModel spine = skeleton.findBone("spine");
            assertNotNull("spine bone exists", spine);
            float originalY = spine.setupY;
            float updatedY = originalY + 19.25f;

            Editor editor = EditorGlobals.editor;
            Project previousProject = editor.project;
            editor.project = project;
            ProjectIO localIo = new ProjectIO();

            try {
                UndoManager.setDisabled(false);
                UndoManager.clearHistory();
                UndoManager.markClean();
                int globalRecordIdBefore = UndoManager.getLatestRecordId();
                boolean globalCleanBefore = UndoManager.isClean();

                List<Object> refreshedObjects = new ArrayList<>();
                UndoEngine engine = new UndoEngine(() -> localIo, changed -> {
                    for (Object obj : changed) {
                        refreshedObjects.add(obj);
                    }
                });
                engine.markClean();
                assertTrue("standalone engine starts clean", engine.isClean());

                engine.beginAndRecord(spine);
                spine.setupY = updatedY;
                engine.commitGroup();

                assertFalse("standalone engine dirty after commit", engine.isClean());
                assertEquals("global UndoManager latestRecordId unaffected", globalRecordIdBefore, UndoManager.getLatestRecordId());
                assertEquals("global UndoManager clean state unaffected", globalCleanBefore, UndoManager.isClean());

                engine.undo();
                assertNear("standalone engine restored spine.setupY", originalY, spine.setupY, 1e-4f);
                assertTrue("standalone listener notified on undo", refreshedObjects.contains(spine));

                assertTrue("standalone engine canRedo", engine.canRedo());
                engine.redo();
                assertNear("standalone engine re-applied spine.setupY", updatedY, spine.setupY, 1e-4f);
                assertEquals("standalone listener notified on redo as well", 2, refreshedObjects.size());
                assertEquals("global UndoManager still unaffected", globalRecordIdBefore, UndoManager.getLatestRecordId());
            } finally {
                UndoManager.clearHistory();
                editor.project = previousProject;
            }
            return null;
        });
    }

    private static void ensureEditorHistoryCollections(Editor editor) throws Exception {
        for (String fieldName : new String[]{"animationBackHistory", "animationForwardHistory", "skinBackHistory", "skinForwardHistory"}) {
            Field f = Editor.class.getDeclaredField(fieldName);
            f.setAccessible(true);
            if (f.get(editor) == null) {
                f.set(editor, new Array<>());
            }
        }
        Field activeAnimationsField = Editor.class.getDeclaredField("tempListA");
        activeAnimationsField.setAccessible(true);
        if (activeAnimationsField.get(editor) == null) {
            activeAnimationsField.set(editor, new Array<>());
        }
    }

    private static void assertNear(String message, float expected, float actual, float tolerance) {
        assertTrue(message + ": expected <" + expected + "> +- " + tolerance + " but was <" + actual + ">", Math.abs(expected - actual) <= tolerance);
    }
}
