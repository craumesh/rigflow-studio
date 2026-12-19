package com.ownProject.rigflow.editor.action.edit;

import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.action.EditorAction;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.ModelComparator;
import com.ownProject.rigflow.editor.model.PointAttachmentModel;
import com.ownProject.rigflow.editor.model.RegionAttachmentModel;
import com.ownProject.rigflow.editor.model.VertexAttachmentModel;
import com.ownProject.rigflow.editor.tool.CopiedAttachmentTransform;
import com.ownProject.rigflow.editor.tool.CopiedBoneTransform;
import com.ownProject.rigflow.editor.tool.CopiedVertexPositions;
import com.ownProject.rigflow.editor.tree.ItemTreeNode;

public final class CopyAction extends EditorAction {

    @Override
    public boolean execute() {
        if (EditorGlobals.editor.dopesheetFocused) {
            boolean keysCopied;
            if (EditorGlobals.ui.dopesheet.dopesheet.keyCopyButton.isDisabled()) {
                keysCopied = false;
            } else {
                this.clearClipboard();
                EditorGlobals.ui.dopesheet.dopesheet.keyCopyButton.toggle();
                if (EditorGlobals.editor.copiedKeys.size == 1) {
                    EditorGlobals.ui.showToast(EditorGlobals.localize("Key copied."));
                } else {
                    EditorGlobals.ui.showToast(EditorGlobals.localize("Keys copied."));
                }
                keysCopied = true;
            }
            if (keysCopied) {
                return true;
            }
        }
        if (EditorGlobals.editor.treeFocused && this.copyAttachmentTransform()) {
            return true;
        }
        if (EditorGlobals.editor.viewportFocused || EditorGlobals.editor.treeFocused) {
            Array<BoneModel> bones = new Array<>();
            if (EditorGlobals.editor.selectionMgr.selected.notEmpty() && EditorGlobals.editor.selectionMgr.isSelectionOfType(BoneModel.class)) {
                Object[] selection = EditorGlobals.editor.selectionMgr.selected.orderedItems().items;
                int count = EditorGlobals.editor.selectionMgr.selected.size;
                for (int j = 0; j < count; ++j) {
                    bones.add((BoneModel)selection[j]);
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
            boolean bonesCopied;
            if (bones.isEmpty()) {
                bonesCopied = false;
            } else {
                this.clearClipboard();
                ModelComparator.sortBonesParentFirst(bones);
                for (BoneModel bone : bones) {
                    EditorGlobals.editor.copiedBoneTransforms.add(new CopiedBoneTransform(bone));
                }
                if (bones.size == 1) {
                    EditorGlobals.ui.showToast(EditorGlobals.localize("Bone transform copied."));
                } else {
                    EditorGlobals.ui.showToast(EditorGlobals.localize("Bone transforms copied."));
                }
                bonesCopied = true;
            }
            if (bonesCopied) {
                return true;
            }
        }
        return (EditorGlobals.editor.viewportFocused || EditorGlobals.editor.treeFocused) && this.copyAttachmentTransform();
    }

    private void clearClipboard() {
        EditorGlobals.editor.copiedKeys.clear();
        EditorGlobals.editor.copiedBoneTransforms.clear();
        EditorGlobals.editor.copiedAttachmentTransform = null;
        EditorGlobals.editor.copiedVertexTransform = null;
    }

    public static Object resolveCopyAttachmentTarget(Object selectedFirst, Object treeFirst) {
        if (selectedFirst instanceof RegionAttachmentModel
            || selectedFirst instanceof PointAttachmentModel
            || selectedFirst instanceof VertexAttachmentModel) {
            return selectedFirst;
        }
        return treeFirst;
    }

    private boolean copyAttachmentTransform() {
        Object firstSelected = EditorGlobals.editor.selectionMgr.selected.notEmpty()
            ? EditorGlobals.editor.selectionMgr.selected.orderedItems().first()
            : null;
        Object attachment = resolveCopyAttachmentTarget(firstSelected, EditorGlobals.tree.getFirstSelectedItem());
        if (attachment instanceof RegionAttachmentModel) {
            this.clearClipboard();
            EditorGlobals.editor.copiedAttachmentTransform = new CopiedAttachmentTransform((RegionAttachmentModel)attachment);
        } else if (attachment instanceof PointAttachmentModel) {
            this.clearClipboard();
            EditorGlobals.editor.copiedAttachmentTransform = new CopiedAttachmentTransform((PointAttachmentModel)attachment);
        } else if (attachment instanceof VertexAttachmentModel) {
            VertexAttachmentModel vertexAttachmentModel = (VertexAttachmentModel)attachment;
            this.clearClipboard();
            if (EditorGlobals.editor.selectionMgr.selectedVertices.notEmpty()) {
                EditorGlobals.editor.copiedVertexTransform = new CopiedVertexPositions(vertexAttachmentModel, EditorGlobals.editor.selectionMgr.selectedVertices);
            } else {
                EditorGlobals.editor.copiedAttachmentTransform = new CopiedAttachmentTransform(vertexAttachmentModel);
            }
        } else {
            return false;
        }
        if (EditorGlobals.editor.copiedAttachmentTransform != null) {
            EditorGlobals.ui.showToast(EditorGlobals.localize("Attachment transform copied."));
        } else if (EditorGlobals.editor.copiedVertexTransform.vertexIndices.size == 1) {
            EditorGlobals.ui.showToast(EditorGlobals.localize("Vertex position copied."));
        } else {
            EditorGlobals.ui.showToast(EditorGlobals.localize("Vertex positions copied."));
        }
        return true;
    }
}

