package com.ownProject.rigflow.editor.action.edit;

import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.ownProject.rigflow.editor.action.EditorAction;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.images.MultiImageFilePropertyPanel;
import com.ownProject.rigflow.editor.properties.ImageFilePropertyPanel;
import com.ownProject.rigflow.editor.properties.attachment.BoundingBoxEditPanel;
import com.ownProject.rigflow.editor.properties.attachment.ClippingEditPanel;
import com.ownProject.rigflow.editor.properties.attachment.MeshAttachmentPropertyPanel;
import com.ownProject.rigflow.editor.properties.attachment.PathAttachmentPropertyPanel;
import com.ownProject.rigflow.editor.properties.attachment.RegionPropertyPanel;
import com.ownProject.rigflow.editor.properties.attachment.SkinPlaceholderNewAttachmentPanel;
import com.ownProject.rigflow.editor.properties.bone.BoneEditPanel;
import com.ownProject.rigflow.editor.properties.bone.MultiBoneEditPanel;
import com.ownProject.rigflow.editor.properties.slot.MultiSlotEditPanel;
import com.ownProject.rigflow.editor.properties.slot.SlotEditPanel;
import com.ownProject.rigflow.editor.tree.PointAttachmentPropertyPanel;
import com.ownProject.rigflow.editor.tree.TreePanel;

public final class SetParentAction extends EditorAction {

    public SetParentAction(int context) {
        super(context);
    }

    @Override
    public boolean execute() {
        Table propertyPanel = EditorGlobals.tree;
        propertyPanel = ((TreePanel)propertyPanel).treePropertyContainer;
        if (propertyPanel instanceof BoneEditPanel) {
            ((BoneEditPanel)propertyPanel).setParentButton.toggle();
            return true;
        }
        if (propertyPanel instanceof MultiBoneEditPanel) {
            ((MultiBoneEditPanel)propertyPanel).setParentButton.toggle();
            return true;
        }
        if (propertyPanel instanceof SlotEditPanel) {
            ((SlotEditPanel)propertyPanel).setParentButton.toggle();
            return true;
        }
        if (propertyPanel instanceof MultiSlotEditPanel) {
            ((MultiSlotEditPanel)propertyPanel).setParentButton.toggle();
            return true;
        }
        if (propertyPanel instanceof BoundingBoxEditPanel) {
            ((BoundingBoxEditPanel)propertyPanel).setParentButton.toggle();
            return true;
        }
        if (propertyPanel instanceof ClippingEditPanel) {
            ((ClippingEditPanel)propertyPanel).setParentButton.toggle();
            return true;
        }
        if (propertyPanel instanceof MeshAttachmentPropertyPanel) {
            ((MeshAttachmentPropertyPanel)propertyPanel).setParentButton.toggle();
            return true;
        }
        if (propertyPanel instanceof PathAttachmentPropertyPanel) {
            ((PathAttachmentPropertyPanel)propertyPanel).setParentButton.toggle();
            return true;
        }
        if (propertyPanel instanceof PointAttachmentPropertyPanel) {
            ((PointAttachmentPropertyPanel)propertyPanel).setParentButton.toggle();
            return true;
        }
        if (propertyPanel instanceof RegionPropertyPanel) {
            ((RegionPropertyPanel)propertyPanel).setParentButton.toggle();
            return true;
        }
        if (propertyPanel instanceof SkinPlaceholderNewAttachmentPanel) {
            ((SkinPlaceholderNewAttachmentPanel)propertyPanel).setParentButton.toggle();
            return true;
        }
        if (propertyPanel instanceof ImageFilePropertyPanel) {
            ((ImageFilePropertyPanel)propertyPanel).setParentButton.toggle();
            return true;
        }
        if (propertyPanel instanceof MultiImageFilePropertyPanel) {
            ((MultiImageFilePropertyPanel)propertyPanel).setParentButton.toggle();
            return true;
        }
        return false;
    }
}

