package com.ownProject.rigflow.editor.tree;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.badlogic.gdx.utils.OrderedSet;
import com.ownProject.rigflow.editor.app.EditorGlobals;

final class TreeSelectionChangeListener extends ChangeListener {
    private ItemTreeNode lastSelectedNode;
    final SelectionHistory selectionHistory;

    TreeSelectionChangeListener(SelectionHistory selectionHistory) {
        this.selectionHistory = selectionHistory;
    }

    @Override
    public void changed(ChangeEvent changeEvent, Actor actor) {
        EditorGlobals.editor.cancelMode();
        OrderedSet<ItemTreeNode> orderedSet = this.selectionHistory.treeSelection.items();
        if (orderedSet.size == 1) {
            ItemTreeNode itemTreeNode = orderedSet.first();
            if (this.lastSelectedNode != itemTreeNode) {
                Gdx.app.postRunnable(new ScrollToNodeTask(this, itemTreeNode));
            }
            this.lastSelectedNode = itemTreeNode;
        } else if (orderedSet.isEmpty()) {
            this.lastSelectedNode = null;
        }
        EditorGlobals.tree.refreshTree();
    }

    static final class ScrollToNodeTask implements Runnable {
        private ItemTreeNode targetNode;
        private TreeSelectionChangeListener outerListener;

        ScrollToNodeTask(TreeSelectionChangeListener listener, ItemTreeNode node) {
            this.outerListener = listener;
            this.targetNode = node;
        }

        @Override
        public void run() {
            OrderedSet<ItemTreeNode> selectedSet = this.outerListener.selectionHistory.treeSelection.items();
            if (selectedSet.size == 1 && selectedSet.first() == this.targetNode) {
                ItemTreeNode selectedNode = this.targetNode;
                TreePanel tree = EditorGlobals.tree;
                tree.validate();
                tree.treeScrollPane.validate();
                ItemTreeNodeLabel actor = (ItemTreeNodeLabel)selectedNode.getActor();
                float padding = selectedNode.hasChildren() ? 36.0f : 20.0f;
                tree.treeScrollPane.scrollTo(actor.getX() - padding, actor.getY() - 2.0f, actor.getBasePrefWidth() + padding + 3.0f, actor.getHeight() + 4.0f);
            }
        }
    }
}
