package com.ownProject.rigflow.editor.importer;

import com.badlogic.gdx.Input.Keys;
import com.badlogic.gdx.scenes.scene2d.ui.Container;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.utils.ArraySelection;
import com.badlogic.gdx.utils.OrderedSet;
import com.badlogic.gdx.utils.OrderedSet.OrderedSetIterator;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.project.Project;
import com.ownProject.rigflow.editor.tree.AssetFolderTreeNode;
import com.ownProject.rigflow.editor.ui.dialog.EditorDialog;
import com.ownProject.rigflow.editor.ui.widget.EditorList;
import com.ownProject.rigflow.editor.ui.widget.EditorScrollPane;
import com.ownProject.rigflow.editor.undo.UndoManager;

final class ImportSkeletonsDialog extends EditorDialog {
    private EditorList<SkeletonModel> skeletonList;
    private EditorScrollPane scrollPane;

    public ImportSkeletonsDialog(Project project) {
        super(EditorGlobals.localize("Import Skeletons"));
        this.skeletonList = new EditorList<>();
        this.skeletonList.getSelection().setMultiple(true);
        this.skeletonList.getSelection().setRequired(true);
        this.skeletonList.setTypeToSelect(true);
        this.scrollPane = new EditorScrollPane(new Container(this.skeletonList).padRight(5.0f).fill(), "list");
        this.scrollPane.setScrollingDisabled(true, false);
        this.scrollPane.reserveScrollBarWidth = true;
        Table layoutTable = new Table(EditorGlobals.skin);
        layoutTable.columnDefaults(0).right();
        layoutTable.defaults().space(6.0f).left();
        layoutTable.add(EditorGlobals.localize("Skeletons:")).top();
        layoutTable.add(this.scrollPane).grow();
        this.button(EditorGlobals.createImageTextButton(EditorGlobals.localize("OK"), "ok"), Boolean.TRUE).button(EditorGlobals.createImageTextButton(EditorGlobals.localize("Cancel"), "cancel"), Boolean.FALSE).key(Keys.ENTER, Boolean.TRUE).key(Keys.ESCAPE, Boolean.FALSE);
        this.getContentTable().padTop(6.0f);
        this.getContentTable().add(layoutTable).grow();
        this.skeletonList.setItems(project.skeletons);
        this.skeletonList.getItems().reverse();
        this.skeletonList.setItems(this.skeletonList.getItems());
        this.getCell(this.getContentTable()).minWidth(this.getContentTable().getPrefWidth() + 5.0f);
        this.setResizable(true);
        this.pack();
    }

    @Override
    public void onResult(Object result) {
        if (!((Boolean)result)) {
            return;
        }
        EditorGlobals.tree.saveAndSyncSelection();
        UndoManager.beginAndRecord(EditorGlobals.editor.project.skeletons);
        ArraySelection<SkeletonModel> selection = this.skeletonList.getSelection();
        OrderedSet.OrderedSetIterator<SkeletonModel> orderedSetIterator = selection.items().iterator();
        while (orderedSetIterator.hasNext()) {
            SkeletonModel sourceSkeleton = orderedSetIterator.next();
            SkeletonModel copy = new SkeletonModel(sourceSkeleton, EditorGlobals.editor.project);
            copy.name = EditorGlobals.uniqueName(sourceSkeleton.name, EditorGlobals.editor.project.skeletons, null);
            EditorGlobals.editor.project.skeletons.add(copy);
            EditorGlobals.tree.addSelectedItem(copy);
        }
        EditorGlobals.tree.rebuildAllTrees(true);
        EditorGlobals.ui.updateToolbar();
        EditorGlobals.editor.updateAllSkeletons();
        AssetFolderTreeNode.reloadAll(500, 1000);
        EditorGlobals.ui.showToast(EditorGlobals.localize("Skeleton import complete."));
    }
}

