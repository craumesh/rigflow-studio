package com.ownProject.rigflow.editor.properties.event;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.properties.TreePropertyContainer;
import com.ownProject.rigflow.editor.tree.ItemTreeNode;
import com.ownProject.rigflow.editor.ui.widget.IconSelectBox;

public final class EventsPanel extends TreePropertyContainer {
    public SkeletonModel skeleton;
    public IconSelectBox eventSelectBox;

    public EventsPanel() {
        this.label.setText(EditorGlobals.localize("Events"));
        Array<String> icons = Array.with("icon-new", "icon-event", "icon-folder");
        this.eventSelectBox = new IconSelectBox(Array.with(EditorGlobals.localize("New..."), EditorGlobals.localize("Event"), EditorGlobals.localize("Folder")), icons, "icons");
        this.contentTable.add(this.eventSelectBox);
        this.eventSelectBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                String selected = eventSelectBox.getSelected();
                if (selected == null) {
                    return;
                }
                if (selected.equals(EditorGlobals.localize("Event"))) {
                    EditorGlobals.projectActions.showNewEventDialog(skeleton, skeleton.eventsRoot);
                } else if (selected.equals(EditorGlobals.localize("Folder"))) {
                    EditorGlobals.projectActions.showNewFolderDialog(skeleton, skeleton.eventsRoot);
                }
                eventSelectBox.setSelectedIndex(0);
            }
        });
    }

    @Override
    public void setSelection(Array<ItemTreeNode> selectedNodes) {
        ItemTreeNode node = selectedNodes.first();
        ItemTreeNode parent = (ItemTreeNode)node.getParent();
        SkeletonModel skeletonModel = (SkeletonModel)parent.getValue();
        this.skeleton = skeletonModel;
    }
}

