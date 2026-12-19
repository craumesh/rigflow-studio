package com.ownProject.rigflow.editor.properties.event;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.audio.ui.AudioEventCreationPanel;
import com.ownProject.rigflow.editor.audio.ui.AudioFileItem;
import com.ownProject.rigflow.editor.model.EventModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.undo.UndoManager;

public final class CreateAudioEventsListener extends ChangeListener {
    private AudioEventCreationPanel panel;

    public CreateAudioEventsListener(AudioEventCreationPanel audioEventCreationPanel) {
        this.panel = audioEventCreationPanel;
    }

    @Override
    public void changed(ChangeEvent changeEvent, Actor actor) {
        EditorGlobals.tree.saveAndSyncSelection();
        UndoManager.setBatching(true);
        UndoManager.beginGroup();
        for (AudioFileItem audioFileItem : this.panel.audioFiles) {
            SkeletonModel skeleton = audioFileItem.folderNode.skeletonModel;
            UndoManager.record(skeleton.events);
            EventModel event = new EventModel();
            event.skeleton = skeleton;
            event.name = EditorGlobals.uniqueName(EditorGlobals.removeExtension(audioFileItem.name), skeleton.events, null);
            event.audioPath = audioFileItem.relativePath;
            skeleton.events.add(event);
            skeleton.eventsRoot.addItemInFolderPath(audioFileItem.parentPath, event, false);
            EditorGlobals.refreshItemName(event);
            EditorGlobals.tree.rebuildSkeletonTree(skeleton);
            EditorGlobals.tree.addSelectedItem(event);
        }
        EditorGlobals.tree.syncSelectionState();
        EditorGlobals.tree.scrollToSelection(false);
        EditorGlobals.ui.updateToolbar();
        UndoManager.setBatching(false);
    }
}

