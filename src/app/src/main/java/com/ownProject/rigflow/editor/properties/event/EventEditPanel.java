package com.ownProject.rigflow.editor.properties.event;

import com.badlogic.gdx.Input.Keys;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.ui.TextField;
import com.badlogic.gdx.scenes.scene2d.ui.TextField.TextFieldListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.badlogic.gdx.scenes.scene2d.utils.FocusListener;
import com.badlogic.gdx.scenes.scene2d.utils.FocusListener.FocusEvent;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.AnimationKeyStateManager;
import com.ownProject.rigflow.editor.model.EventModel;
import com.ownProject.rigflow.editor.tree.ItemTreeNode;
import com.ownProject.rigflow.editor.ui.dialog.RenameNamedItemDialog;
import com.ownProject.rigflow.editor.undo.UndoManager;

public final class EventEditPanel extends EventPropertiesPanel {
    public EventModel eventModel;

    public EventEditPanel() {
        this.intValueSlider.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (intValueSlider.shouldRecordUndo) {
                    UndoManager.beginAndRecord(eventModel);
                }
                eventModel.intValue = (int)intValueSlider.value;
                if (!intValueSlider.slider.isDragging()) {
                    ItemTreeNode itemNode = EditorGlobals.selectionHistory.findNode(eventModel.skeleton);
                    AnimationKeyStateManager.refreshKeyStatesRecursive(itemNode.findNode(eventModel.skeleton.eventsNode));
                    AnimationKeyStateManager.scheduleAutoKey(true);
                }
            }
        });
        this.floatValueSlider.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (floatValueSlider.shouldRecordUndo) {
                    UndoManager.beginAndRecord(eventModel);
                }
                eventModel.floatValue = floatValueSlider.value;
                if (!floatValueSlider.slider.isDragging()) {
                    ItemTreeNode itemNode = EditorGlobals.selectionHistory.findNode(eventModel.skeleton);
                    AnimationKeyStateManager.refreshKeyStatesRecursive(itemNode.findNode(eventModel.skeleton.eventsNode));
                    AnimationKeyStateManager.scheduleAutoKey(true);
                }
            }
        });
        this.stringValueField.addListener(new FocusListener() {
            @Override
            public void keyboardFocusChanged(FocusEvent focusEvent, Actor actor, boolean focused) {
                if (focused) {
                    UndoManager.beginAndRecord(eventModel);
                } else {
                    ItemTreeNode itemTreeNode = EditorGlobals.selectionHistory.findNode(eventModel.skeleton);
                    AnimationKeyStateManager.refreshKeyStatesRecursive(itemTreeNode.findNode(eventModel.skeleton.eventsNode));
                    AnimationKeyStateManager.scheduleAutoKey(true);
                }
            }
        });
        this.stringValueField.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                eventModel.stringValue = stringValueField.getText();
            }
        });
        EventStringEnterKeyFilter enterKeyFilter = new EventStringEnterKeyFilter();
        this.stringValueField.setTextFieldListener(enterKeyFilter);
        this.audioPathField.addListener(new InputListener() {
            @Override
            public boolean keyDown(InputEvent inputEvent, int keycode) {
                if (keycode == Keys.ENTER || keycode == Keys.TAB) {
                    UndoManager.beginAndRecord(eventModel);
                    eventModel.audioPath = audioPathField.getText().trim();
                    eventModel.updateEventData();
                    EditorGlobals.tree.resetEventEditState();
                    EditorGlobals.tree.rebuildSkeletonTree(eventModel.skeleton);
                    if (keycode == Keys.ENTER) {
                        EditorGlobals.stage.setKeyboardFocus((Actor)null);
                    }
                }
                return true;
            }
        });
        this.volumeSlider.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (isUpdatingUi) {
                    return;
                }
                if (volumeSlider.shouldRecordUndo) {
                    UndoManager.beginAndRecord(eventModel);
                }
                eventModel.volume = volumeSlider.value / 100.0f;
                ItemTreeNode itemTreeNode = EditorGlobals.selectionHistory.findNode(eventModel.skeleton);
                AnimationKeyStateManager.refreshKeyStatesRecursive(itemTreeNode.findNode(eventModel.skeleton.eventsNode));
                AnimationKeyStateManager.scheduleAutoKey(true);
            }
        });
        this.balanceSlider.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (isUpdatingUi) {
                    return;
                }
                if (balanceSlider.shouldRecordUndo) {
                    UndoManager.beginAndRecord(eventModel);
                }
                eventModel.balance = balanceSlider.value / 100.0f;
                ItemTreeNode itemTreeNode = EditorGlobals.selectionHistory.findNode(eventModel.skeleton);
                AnimationKeyStateManager.refreshKeyStatesRecursive(itemTreeNode.findNode(eventModel.skeleton.eventsNode));
                AnimationKeyStateManager.scheduleAutoKey(true);
            }
        });
        this.folderSelectBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                String selected = folderSelectBox.getSelected();
                if (selected == null) {
                    return;
                }
                if (selected.equals(EditorGlobals.localize("Folder"))) {
                    EditorGlobals.projectActions.showNewFolderDialog(eventModel.skeleton, eventModel.folder, eventModel);
                }
                folderSelectBox.setSelectedIndex(0);
            }
        });
    }

    @Override
    public void onDuplicate() {
        EventModel event = EditorGlobals.editor.animateMode ? EditorGlobals.tree.selectedEventModel : this.eventModel;
        DuplicateEventDialog duplicateDialog = new DuplicateEventDialog(this, EditorGlobals.localize("Duplicate"), event);
        duplicateDialog.text(EditorGlobals.localize("This event has been keyed in animations.") + "\n\n" + EditorGlobals.localize("Do you want to duplicate the keys?"));
        duplicateDialog.button(EditorGlobals.createImageTextButton(EditorGlobals.localize("Yes"), "ok"), Boolean.TRUE).button(EditorGlobals.createImageTextButton(EditorGlobals.localize("No"), "cancel"), Boolean.FALSE).key(Keys.ENTER, Boolean.TRUE).key(Keys.SPACE, Boolean.TRUE).key(Keys.Y, Boolean.TRUE).key(Keys.N, Boolean.FALSE).key(Keys.ESCAPE, Boolean.FALSE);
        if (!event.isAnimated()) {
            duplicateDialog.result(Boolean.FALSE);
        } else {
            duplicateDialog.show(EditorGlobals.stage);
        }
    }

    @Override
    public void onDelete() {
        EditorGlobals.projectActions.confirmDeleteEvents();
    }

    @Override
    public void onRename() {
        RenameNamedItemDialog.forEvent(this.eventModel).show(EditorGlobals.stage);
    }

    @Override
    public void setSelection(Array<ItemTreeNode> selectedNodes) {
        ItemTreeNode treeNode = selectedNodes.first();
        this.setEvent((EventModel)treeNode.getValue());
    }

    public void setEvent(EventModel event) {
        this.isUpdatingUi = true;
        this.eventModel = event;
        this.duplicateButton.setDisabled(EditorGlobals.editor.animateMode);
        this.label.setText(EditorGlobals.localize("Event") + ": " + event.name);
        this.intValueSlider.setValue(event.intValue);
        this.floatValueSlider.setValue(event.floatValue);
        this.stringValueField.setText(event.stringValue);
        this.audioPathField.setText(event.audioPath);
        this.audioPathField.setDisabled(EditorGlobals.editor.animateMode);
        this.volumeSlider.setValue(EditorGlobals.roundDecimals(event.volume * 100.0f, 2));
        this.balanceSlider.setValue(EditorGlobals.roundDecimals(event.balance * 100.0f, 2));
        this.isUpdatingUi = false;
        this.setAudioRowsShown(event.hasAudioPath());
    }

    static final class EventStringEnterKeyFilter implements TextFieldListener {

        @Override
        public void keyTyped(TextField textField, char ch) {
            if (ch == '\r') {
                EditorGlobals.stage.setKeyboardFocus((Actor)null);
            }
        }
    }
}
