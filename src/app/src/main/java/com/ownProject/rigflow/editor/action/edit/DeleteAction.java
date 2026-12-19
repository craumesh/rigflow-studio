package com.ownProject.rigflow.editor.action.edit;

import com.badlogic.gdx.scenes.scene2d.ui.Button;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.ownProject.rigflow.editor.action.EditorAction;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.mesh.MeshEditMode;
import com.ownProject.rigflow.editor.properties.PropertyPanelBase;
import com.ownProject.rigflow.editor.properties.TreePropertyContainer;
import com.ownProject.rigflow.editor.tree.TreePanel;

public final class DeleteAction extends EditorAction {

    @Override
    public boolean execute() {
        if (EditorGlobals.editor.selectionMgr instanceof MeshEditMode) {
            MeshEditMode.meshEditDialog.deleteSelectedVertices();
            return true;
        }
        Table control;
        if (EditorGlobals.editor.dopesheetFocused) {
            control = EditorGlobals.ui.dopesheet.dopesheet.keyDeleteButton;
            if (!((Button)control).isDisabled()) {
                EditorGlobals.ui.dopesheet.dopesheet.keyDeleteButton.toggle();
                return true;
            }
        }
        control = EditorGlobals.tree;
        TreePropertyContainer propertyContainer = ((TreePanel)control).treePropertyContainer;
        if (propertyContainer instanceof PropertyPanelBase) {
            PropertyPanelBase propertyPanelBase = (PropertyPanelBase)propertyContainer;
            control = propertyPanelBase.deleteButton;
            if (!((Button)control).isDisabled()) {
                propertyPanelBase.deleteButton.toggle();
            }
            return true;
        }
        return false;
    }
}

