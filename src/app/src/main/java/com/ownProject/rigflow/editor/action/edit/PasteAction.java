package com.ownProject.rigflow.editor.action.edit;

import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.action.EditorAction;
import com.ownProject.rigflow.editor.app.DiagnosticContext;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.AnimationKeyStateManager;
import com.ownProject.rigflow.editor.model.AttachmentModel;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.ModelComparator;
import com.ownProject.rigflow.editor.model.RegionAttachmentModel;
import com.ownProject.rigflow.editor.model.VertexAttachmentModel;
import com.ownProject.rigflow.editor.tool.AxisSpace;
import com.ownProject.rigflow.editor.tool.CopiedBoneTransform;
import com.ownProject.rigflow.editor.tree.ItemTreeNode;
import com.ownProject.rigflow.editor.undo.UndoManager;

public final class PasteAction extends EditorAction {

    @Override
    public boolean execute() {
        if (this.pasteBoneTransforms() || this.pasteAttachmentTransforms()) {
            EditorGlobals.ui.mainToolbar.refreshTransformFields();
            return true;
        }
        if (!EditorGlobals.editor.animateMode) return false;
        EditorGlobals.ui.dopesheet.dopesheet.keyCanvas.updatePasteButtons();
        if (EditorGlobals.ui.dopesheet.dopesheet.keyPasteButton.isDisabled()) {
            return false;
        }
        if (!EditorGlobals.ui.dopesheet.dopesheet.keyCanvas.pasteKeys()) {
            return false;
        }
        if (EditorGlobals.editor.copiedKeys.size == 1) {
            EditorGlobals.ui.showToast(EditorGlobals.localize("Key pasted."));
            return true;
        } else {
            EditorGlobals.ui.showToast(EditorGlobals.localize("Keys pasted."));
        }
        return true;
    }

    private boolean pasteBoneTransforms() {
        if (EditorGlobals.editor.copiedBoneTransforms.isEmpty()) {
            return false;
        }
        Array<BoneModel> bones = new Array<>();
        int index;
        if (EditorGlobals.editor.selectionMgr.selected.notEmpty() && EditorGlobals.editor.selectionMgr.isSelectionOfType(BoneModel.class)) {
            Object[] items = EditorGlobals.editor.selectionMgr.selected.orderedItems().items;
            int selectedCount = EditorGlobals.editor.selectionMgr.selected.size;
            for (index = 0; index < selectedCount; ++index) {
                bones.add((BoneModel)items[index]);
            }
        } else if (EditorGlobals.editor.selectionMgr.selected.isEmpty() && EditorGlobals.editor.project.skeletons.size == 1) {
            bones.addAll(EditorGlobals.editor.project.skeletons.first().bones);
        }
        if (bones.isEmpty()) {
            Array.ArrayIterator arrayIterator = EditorGlobals.tree.uiSelection.toArray().iterator();
            while (arrayIterator.hasNext()) {
                ItemTreeNode node = (ItemTreeNode)arrayIterator.next();
                if (!(node.getValue() instanceof BoneModel)) continue;
                bones.add((BoneModel)node.getValue());
            }
        }
        if (bones.isEmpty() || bones.size != EditorGlobals.editor.copiedBoneTransforms.size) {
            return false;
        }
        if (EditorGlobals.prefs.axisType == AxisSpace.parent) {
            EditorGlobals.ui.showToast(EditorGlobals.localize("To paste, choose world or local axes."));
            return false;
        }
        DiagnosticContext.addBreadcrumb("paste|bonetransforms|" + bones.size);
        UndoManager.beginGroup();
        ModelComparator.sortBonesParentFirst(bones);
        index = EditorGlobals.editor.copiedBoneTransforms.size;
        for (int j = 0; j < index; ++j) {
            CopiedBoneTransform transform = EditorGlobals.editor.copiedBoneTransforms.get(j);
            BoneModel bone = bones.get(j);
            UndoManager.record(bone);
            transform.applyToBone(bone);
        }
        UndoManager.commitGroup();
        if (bones.size == 1) {
            EditorGlobals.ui.showToast(EditorGlobals.localize("Bone transform pasted."));
        } else {
            EditorGlobals.ui.showToast(EditorGlobals.localize("Bone transforms pasted."));
        }
        return true;
    }

    private boolean pasteAttachmentTransforms() {
        if (EditorGlobals.editor.copiedAttachmentTransform == null && EditorGlobals.editor.copiedVertexTransform == null) {
            return false;
        }
        if (EditorGlobals.prefs.axisType == AxisSpace.parent) {
            EditorGlobals.ui.showToast(EditorGlobals.localize("To paste attachment transforms, choose world or local axes."));
            return false;
        }
        Array<?> attachments;
        if (EditorGlobals.editor.treeFocused) {
            attachments = new Array<>();
            EditorGlobals.tree.getSelectedItems(attachments);
        } else {
            attachments = EditorGlobals.actions.selected.orderedItems();
        }
        int pastedCount = 0;
        UndoManager.beginGroup();
        for (Object item : attachments) {
            if (EditorGlobals.editor.copiedAttachmentTransform != null) {
                if (!(item instanceof RegionAttachmentModel) && !(item instanceof VertexAttachmentModel)) continue;
                UndoManager.record(item);
                EditorGlobals.editor.copiedAttachmentTransform.applyTo((AttachmentModel)item);
                ++pastedCount;
                continue;
            }
            if (EditorGlobals.editor.copiedVertexTransform == null || !(item instanceof VertexAttachmentModel)) continue;
            UndoManager.record(item);
            if (!EditorGlobals.editor.copiedVertexTransform.pasteTo((VertexAttachmentModel)item, EditorGlobals.editor.selectionMgr.selectedVertices)) continue;
            ++pastedCount;
        }
        if (pastedCount > 0) {
            if (EditorGlobals.editor.copiedAttachmentTransform != null) {
                DiagnosticContext.addBreadcrumb("paste|attachmenttransforms|" + pastedCount);
                EditorGlobals.ui.showToast(EditorGlobals.localize("Attachment transform pasted."));
            } else {
                DiagnosticContext.addBreadcrumb("paste|vertices|" + pastedCount);
                if (EditorGlobals.editor.copiedVertexTransform.vertexIndices.size == 1) {
                    EditorGlobals.ui.showToast(EditorGlobals.localize("Vertex position pasted."));
                } else {
                    EditorGlobals.ui.showToast(EditorGlobals.localize("Vertex positions pasted."));
                }
            }
            AnimationKeyStateManager.scheduleAutoKey(false);
        }
        UndoManager.commitGroup();
        return pastedCount > 0;
    }
}