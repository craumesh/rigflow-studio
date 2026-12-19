package com.ownProject.rigflow.editor.ui.dialog;

import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.AnimationModel;
import com.ownProject.rigflow.editor.model.DrawOrderEntryModel;
import com.ownProject.rigflow.editor.model.EventModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.SkinModel;
import com.ownProject.rigflow.editor.model.SlotModel;
import com.ownProject.rigflow.editor.project.ProjectActions;
import com.ownProject.rigflow.editor.tree.ItemTreeNode;
import com.ownProject.rigflow.editor.undo.UndoManager;
import java.util.function.Consumer;

/**
 * Confirmation dialog shared by tree selection deletions (skeletons, slots, animations, skins, events).
 */
public final class DeleteSelectionConfirmDialog extends ConfirmDialog {
    private final ProjectActions projectActions;
    private final Consumer<ItemTreeNode> nodeDeleter;
    private final boolean rebuildDopesheetRows;
    private final boolean refreshDopesheet;
    private final boolean updateAllSkeletons;
    private final boolean updateToolbar;

    private DeleteSelectionConfirmDialog(
        ProjectActions projectActions,
        String title,
        Consumer<ItemTreeNode> nodeDeleter,
        boolean rebuildDopesheetRows,
        boolean refreshDopesheet,
        boolean updateAllSkeletons,
        boolean updateToolbar
    ) {
        super(title);
        this.projectActions = projectActions;
        this.nodeDeleter = nodeDeleter;
        this.rebuildDopesheetRows = rebuildDopesheetRows;
        this.refreshDopesheet = refreshDopesheet;
        this.updateAllSkeletons = updateAllSkeletons;
        this.updateToolbar = updateToolbar;
    }

    public static DeleteSelectionConfirmDialog forSkeletons(ProjectActions actions, String title) {
        return new DeleteSelectionConfirmDialog(actions, title, node -> ((SkeletonModel)node.getValue()).delete(), true, false, false, true);
    }

    public static DeleteSelectionConfirmDialog forSlots(ProjectActions actions, String title) {
        return new DeleteSelectionConfirmDialog(
            actions,
            title,
            node -> {
                Object value = node.getValue();
                SlotModel slot = value instanceof SlotModel ? (SlotModel)value : ((DrawOrderEntryModel)value).slotModel;
                slot.delete();
            },
            true,
            true,
            true,
            false
        );
    }

    public static DeleteSelectionConfirmDialog forAnimations(ProjectActions actions, String title) {
        return new DeleteSelectionConfirmDialog(actions, title, node -> ((AnimationModel)node.getValue()).delete(), true, false, false, false);
    }

    public static DeleteSelectionConfirmDialog forSkins(ProjectActions actions, String title) {
        return new DeleteSelectionConfirmDialog(actions, title, node -> ((SkinModel)node.getValue()).delete(), false, false, false, false);
    }

    public static DeleteSelectionConfirmDialog forEvents(ProjectActions actions, String title) {
        return new DeleteSelectionConfirmDialog(actions, title, node -> ((EventModel)node.getValue()).delete(), true, false, false, false);
    }

    @Override
    public void onResult(Object result) {
        if (!((Boolean)result)) {
            return;
        }
        if (this.projectActions.uiSelection.isEmpty()) {
            return;
        }
        UndoManager.beginGroup();
        Array<ItemTreeNode> selectedNodes = this.projectActions.uiSelection.toArray();
        for (ItemTreeNode node : selectedNodes) {
            this.nodeDeleter.accept(node);
        }
        this.projectActions.uiSelection.clear();
        this.projectActions.treePanel.rebuildAllTrees(true);
        EditorGlobals.actions.clearSelection();
        if (this.rebuildDopesheetRows) {
            EditorGlobals.ui.dopesheet.dopesheet.itemList.rebuildRows();
        }
        if (this.refreshDopesheet) {
            EditorGlobals.ui.dopesheet.dopesheet.refresh();
        }
        if (this.updateAllSkeletons) {
            EditorGlobals.editor.updateAllSkeletons();
        }
        if (this.updateToolbar) {
            EditorGlobals.ui.updateToolbar();
        }
    }
}
