package com.ownProject.rigflow.editor.properties.event;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.dopesheet.DuplicateKeyedItemsDialog;
import com.ownProject.rigflow.editor.model.EventModel;
import com.ownProject.rigflow.editor.model.HierarchyModel;
import com.ownProject.rigflow.editor.tree.ItemTreeNode;
import com.ownProject.rigflow.editor.ui.dialog.RenameItemsDialog;

public final class MultiEventEditPanel extends EventPropertiesPanel {
    final Array<EventModel> selectedEvents = new Array<>();

    public MultiEventEditPanel() {
        this.intValueSlider.setValue(0.0f);
        this.intValueSlider.setDisabled(true);
        this.intValueSlider.textField.setText("");
        this.floatValueSlider.setDisabled(true);
        this.floatValueSlider.setValue(0.0f);
        this.floatValueSlider.textField.setText("");
        this.stringValueField.setDisabled(true);
        this.audioPathField.setDisabled(true);
        this.volumeSlider.setDisabled(true);
        this.balanceSlider.setDisabled(true);
        this.folderSelectBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                String selected = folderSelectBox.getSelected();
                if (selected == null) {
                    return;
                }
                if (selected.equals(EditorGlobals.localize("Folder"))) {
                    EventModel event = selectedEvents.first();
                    EditorGlobals.projectActions.showNewFolderDialog(event.skeleton, event.folder, selectedEvents.toArray(HierarchyModel.class));
                }
                folderSelectBox.setSelectedIndex(0);
            }
        });
    }

    @Override
    public void onDelete() {
        EditorGlobals.projectActions.confirmDeleteEvents();
    }

    @Override
    public void onRename() {
        new RenameItemsDialog(this.selectedEvents).show(EditorGlobals.stage);
    }

    @Override
    public void onDuplicate() {
        new DuplicateKeyedItemsDialog(this.selectedEvents);
    }

    @Override
    public void setSelection(Array<ItemTreeNode> nodes) {
        this.duplicateButton.setDisabled(EditorGlobals.editor.animateMode);
        this.selectedEvents.clear();
        for (ItemTreeNode node : nodes) {
            this.selectedEvents.add((EventModel)node.getValue());
        }
        this.label.setText(nodes.size + " " + EditorGlobals.localize("Events"));
        this.propertiesGroupBox.highlightLabel(EditorGlobals.localize("Integer"), true);
        this.propertiesGroupBox.highlightLabel(EditorGlobals.localize("Float"), true);
        this.propertiesGroupBox.highlightLabel(EditorGlobals.localize("String"), true);
        this.propertiesGroupBox.highlightLabel(EditorGlobals.localize("Volume"), true);
        this.propertiesGroupBox.highlightLabel(EditorGlobals.localize("Balance"), true);
        this.setAudioRowsShown(false);
    }
}

