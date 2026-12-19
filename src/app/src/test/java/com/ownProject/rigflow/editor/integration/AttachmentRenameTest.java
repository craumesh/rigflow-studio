package com.ownProject.rigflow.editor.integration;

import com.badlogic.gdx.utils.Array;
import com.esotericsoftware.reflectasm.FieldAccess;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.AttachmentModel;
import com.ownProject.rigflow.editor.model.MeshAttachmentModel;
import com.ownProject.rigflow.editor.model.RegionAttachmentModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.preview.PreviewPanel;
import com.ownProject.rigflow.editor.runtime.Bone;
import com.ownProject.rigflow.editor.runtime.attachment.Attachment;
import com.ownProject.rigflow.editor.ui.EditorUi;
import com.ownProject.rigflow.editor.viewport.ViewportRenderer;
import com.ownProject.rigflow.test.Test;
import com.ownProject.rigflow.test.TestFixtures;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * Renaming an attachment writes the new name into the runtime attachment's package-private Attachment.name through a
 * reflectasm FieldAccess (AttachmentModel.updateAttachment). The accessor class must be defined next to Attachment (same
 * loader and package, through Lookup.defineClass); an accessor in a child loader cannot reach the package-private field
 * and the write fails with IllegalAccessError (reflection access check). This is the only place in the editor
 * where that happens.
 */
public class AttachmentRenameTest {
    @Test(timeout = 60000)
    public void renamedRegionAttachmentKeepsItsNewNameInTheRuntimeAttachment() throws Exception {
        rename(RegionAttachmentModel.class, "arm");
    }

    @Test(timeout = 60000)
    public void renamedMeshAttachmentKeepsItsNewNameInTheRuntimeAttachment() throws Exception {
        rename(MeshAttachmentModel.class, "badge");
    }

    @Test(timeout = 60000)
    public void fieldAccessOfAttachmentIsDefinedNextToAttachment() {
        ClassLoader target = Attachment.class.getClassLoader();
        ClassLoader accessor = FieldAccess.get(Attachment.class).getClass().getClassLoader();
        assertTrue("접근자가 대상 옆에 정의되지 않음(자식 로더 대체): Attachment 로더 " + target + ", 접근자 로더 " + accessor, accessor == target);
    }

    /**
     * MeshAttachmentModel.updateAttachment() writes the name first (super.updateAttachment(), the reflectasm access under
     * test) and then computes the world vertices through EditorMeshAttachment, which asks the editor UI whether the
     * preview panel or the ghosting pass is rendering. A headless editor has neither, so empty stand-ins (no
     * constructor run, flags false) are put in EditorGlobals.ui and .viewport for the call and taken out again.
     */
    private static void rename(Class<? extends AttachmentModel> type, String name) throws Exception {
        TestFixtures.headless(() -> {
            EditorUi previousUi = EditorGlobals.ui;
            ViewportRenderer previousViewport = EditorGlobals.viewport;
            EditorUi ui = TestFixtures.allocate(EditorUi.class);
            ui.previewPanel = TestFixtures.allocate(PreviewPanel.class);
            EditorGlobals.ui = ui;
            EditorGlobals.viewport = TestFixtures.allocate(ViewportRenderer.class);
            // Every EditorBone starts in EditorGlobals.dummySkeleton; the test adds its bones there, so put its bone list back.
            Array<Bone> dummyBones = EditorGlobals.dummySkeleton.bones;
            Array<Bone> previousDummyBones = new Array<>(dummyBones);
            dummyBones.clear();
            try {
                renameInHeadlessEditor(type, name);
            } finally {
                dummyBones.clear();
                dummyBones.addAll(previousDummyBones);
                EditorGlobals.ui = previousUi;
                EditorGlobals.viewport = previousViewport;
            }
            return null;
        });
    }

    private static void renameInHeadlessEditor(Class<? extends AttachmentModel> type, String name) throws Exception {
        SkeletonModel skeleton = TestFixtures.skeleton(TestFixtures.importFixture(new StringBuilder()));
        // The importer leaves bone.index unset (-1) and the runtime skeleton empty when headless, and a mesh packs the bone
        // indices into its runtime weights and computes world vertices from the runtime bones: give the bones their
        // indices, fill the runtime skeleton and pack the weights again, as the editor does when it rebuilds the skeleton.
        for (int i = 0; i < skeleton.bones.size; i++) {
            skeleton.bones.get(i).index = i;
            EditorGlobals.dummySkeleton.bones.add(skeleton.bones.get(i).runtimeBone);
        }
        for (AttachmentModel a : skeleton.attachments) if (a instanceof MeshAttachmentModel) ((MeshAttachmentModel)a).weights.update();
        AttachmentModel attachment = null;
        for (AttachmentModel a : skeleton.attachments) if (type.isInstance(a) && name.equals(a.name)) attachment = a;
        assertNotNull(type.getSimpleName() + " named " + name + " in the fixture", attachment);
        assertNotNull("runtime attachment of " + name, attachment.getAttachment());
        String renamed = "이름변경-" + name;
        attachment.setItemName(renamed, false);
        attachment.updateAttachment();
        assertEquals("model name after setItemName", renamed, attachment.getItemName());
        assertEquals("runtime attachment name after updateAttachment", renamed, attachment.getAttachment().getName());
    }
}
