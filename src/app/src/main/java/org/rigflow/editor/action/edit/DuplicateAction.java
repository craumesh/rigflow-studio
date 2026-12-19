package org.rigflow.editor.action.edit;

import com.badlogic.gdx.scenes.scene2d.ui.Button;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import org.rigflow.editor.action.EditorAction;
import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.properties.PropertyPanelBase;
import org.rigflow.editor.properties.TreePropertyContainer;
import org.rigflow.editor.tree.TreePanel;

public final class DuplicateAction extends EditorAction {

    @Override
    public boolean execute() {
        Table table = EditorGlobals.tree;
        TreePropertyContainer propertyContainer = ((TreePanel)table).treePropertyContainer;
        if (propertyContainer instanceof PropertyPanelBase) {
            PropertyPanelBase propertyPanelBase = (PropertyPanelBase)propertyContainer;
            table = propertyPanelBase.duplicateButton;
            if (!((Button)table).isDisabled()) {
                propertyPanelBase.duplicateButton.toggle();
            }
            return true;
        }
        return false;
    }
}

