package org.rigflow.editor.tree;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.badlogic.gdx.utils.Array;
import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.model.SkeletonModel;
import org.rigflow.editor.properties.TreePropertyContainer;
import org.rigflow.editor.ui.widget.IconSelectBox;

public final class AnimationsPanel extends TreePropertyContainer {
    public SkeletonModel skeletonModel;
    public IconSelectBox animationSelectBox;

    public AnimationsPanel() {
        this.label.setText(EditorGlobals.localize("Animations"));
        Array<String> icons = Array.with("icon-new", "icon-animation", "icon-folder");
        this.animationSelectBox = new IconSelectBox(Array.with(EditorGlobals.localize("New..."), EditorGlobals.localize("Animation"), EditorGlobals.localize("Folder")), icons, "icons");
        this.contentTable.add(this.animationSelectBox);
        this.animationSelectBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                String selected = animationSelectBox.getSelected();
                if (selected == null) {
                    return;
                }
                if (selected.equals(EditorGlobals.localize("Animation"))) {
                    EditorGlobals.projectActions.showNewAnimationDialog(skeletonModel, skeletonModel.animationsRoot);
                } else if (selected.equals(EditorGlobals.localize("Folder"))) {
                    EditorGlobals.projectActions.showNewFolderDialog(skeletonModel, skeletonModel.animationsRoot);
                }
                animationSelectBox.setSelectedIndex(0);
            }
        });
    }

    @Override
    public void setSelection(Array<ItemTreeNode> nodes) {
        ItemTreeNode node = nodes.first();
        ItemTreeNode parent = (ItemTreeNode)node.getParent();
        SkeletonModel skeleton = (SkeletonModel)parent.getValue();
        this.skeletonModel = skeleton;
    }
}

