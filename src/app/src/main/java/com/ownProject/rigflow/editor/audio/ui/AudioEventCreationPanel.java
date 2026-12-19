package com.ownProject.rigflow.editor.audio.ui;

import com.badlogic.gdx.scenes.scene2d.ui.ImageTextButton;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.properties.TreePropertyContainer;
import com.ownProject.rigflow.editor.properties.event.CreateAudioEventsListener;
import com.ownProject.rigflow.editor.tree.ItemTreeNode;
import com.ownProject.rigflow.editor.ui.pane.OverlayStack;

public final class AudioEventCreationPanel extends TreePropertyContainer {
    public final Array<AudioFileItem> audioFiles = new Array<>();
    private ImageTextButton newEventButton = EditorGlobals.createImageTextButton(EditorGlobals.localize("New Event"), "newEvent");

    public AudioEventCreationPanel() {
        this.contentTable.add(new OverlayStack(this.newEventButton));
        this.newEventButton.addListener(new CreateAudioEventsListener(this));
    }

    @Override
    public void setSelection(Array<ItemTreeNode> gdxArray) {
        this.label.setText(gdxArray.size + " " + EditorGlobals.localize("Audio Files"));
        this.audioFiles.clear();
        int count = gdxArray.size;
        for (int j = 0; j < count; ++j) {
            ItemTreeNode itemTreeNode = gdxArray.get(j);
            this.audioFiles.add((AudioFileItem)itemTreeNode.getValue());
        }
    }
}

