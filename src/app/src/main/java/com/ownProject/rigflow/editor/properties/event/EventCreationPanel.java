package com.ownProject.rigflow.editor.properties.event;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.ImageTextButton;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.audio.ui.AudioFileItem;
import com.ownProject.rigflow.editor.model.EventModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.properties.TreePropertyContainer;
import com.ownProject.rigflow.editor.tree.ItemTreeNode;
import com.ownProject.rigflow.editor.ui.pane.OverlayStack;
import com.ownProject.rigflow.editor.undo.UndoManager;

public final class EventCreationPanel extends TreePropertyContainer {
    AudioFileItem audioFileItem;
    public ImageTextButton newEventButton = EditorGlobals.createImageTextButton(EditorGlobals.localize("New Event"), "newEvent");

    public EventCreationPanel() {
        this.contentTable.add(new OverlayStack(this.newEventButton));
        this.newEventButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                SkeletonModel skeletonModel = audioFileItem.folderNode.skeletonModel;
                UndoManager.beginAndRecord(skeletonModel.events);
                EventModel eventModel = new EventModel();
                eventModel.skeleton = skeletonModel;
                eventModel.name = EditorGlobals.uniqueName(EditorGlobals.removeExtension(audioFileItem.name), skeletonModel.events, null);
                eventModel.audioPath = audioFileItem.relativePath;
                skeletonModel.events.add(eventModel);
                skeletonModel.eventsRoot.addItemInFolderPath(audioFileItem.parentPath, eventModel, false);
                EditorGlobals.refreshItemName(eventModel);
                EditorGlobals.tree.rebuildSkeletonTree(skeletonModel);
                EditorGlobals.tree.selectItem(eventModel, true);
                EditorGlobals.ui.updateToolbar();
            }
        });
    }

    @Override
    public void setSelection(Array<ItemTreeNode> selectedNodes) {
        ItemTreeNode treeNode = selectedNodes.first();
        this.setAudioFileItem((AudioFileItem)treeNode.getValue());
    }

    public void setAudioFileItem(AudioFileItem audioFileItem) {
        this.audioFileItem = audioFileItem;
        this.label.setText(EditorGlobals.localize("Audio File") + ": " + audioFileItem.parentPath + audioFileItem.name);
    }
}

