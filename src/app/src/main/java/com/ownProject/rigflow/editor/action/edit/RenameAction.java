package com.ownProject.rigflow.editor.action.edit;

import com.badlogic.gdx.scenes.scene2d.ui.Button;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.ownProject.rigflow.editor.action.EditorAction;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.properties.PropertyPanelBase;
import com.ownProject.rigflow.editor.properties.TreePropertyContainer;
import com.ownProject.rigflow.editor.tree.TreePanel;

public final class RenameAction extends EditorAction {

    @Override
    public boolean execute() {
        Table widget = EditorGlobals.tree;
        TreePropertyContainer propertyContainer = ((TreePanel)widget).treePropertyContainer;
        if (propertyContainer instanceof PropertyPanelBase) {
            PropertyPanelBase propertyPanelBase = (PropertyPanelBase)propertyContainer;
            widget = propertyPanelBase.renameButton;
            if (!((Button)widget).isDisabled()) {
                propertyPanelBase.renameButton.toggle();
            }
            return true;
        }
        return false;
    }
}

