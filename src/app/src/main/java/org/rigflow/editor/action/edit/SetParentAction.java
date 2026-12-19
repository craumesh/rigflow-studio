package org.rigflow.editor.action.edit;

import com.badlogic.gdx.scenes.scene2d.ui.Table;
import org.rigflow.editor.action.EditorAction;
import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.images.MultiImageFilePropertyPanel;
import org.rigflow.editor.properties.ImageFilePropertyPanel;
import org.rigflow.editor.properties.attachment.BoundingBoxEditPanel;
import org.rigflow.editor.properties.attachment.ClippingEditPanel;
import org.rigflow.editor.properties.attachment.MeshAttachmentPropertyPanel;
import org.rigflow.editor.properties.attachment.PathAttachmentPropertyPanel;
import org.rigflow.editor.properties.attachment.RegionPropertyPanel;
import org.rigflow.editor.properties.attachment.SkinPlaceholderNewAttachmentPanel;
import org.rigflow.editor.properties.bone.BoneEditPanel;
import org.rigflow.editor.properties.bone.MultiBoneEditPanel;
import org.rigflow.editor.properties.slot.MultiSlotEditPanel;
import org.rigflow.editor.properties.slot.SlotEditPanel;
import org.rigflow.editor.tree.PointAttachmentPropertyPanel;
import org.rigflow.editor.tree.TreePanel;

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

