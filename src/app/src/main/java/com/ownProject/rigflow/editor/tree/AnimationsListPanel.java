package com.ownProject.rigflow.editor.tree;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.Group;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.ui.Cell;
import com.badlogic.gdx.scenes.scene2d.ui.ImageButton;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.AnimationModel;
import com.ownProject.rigflow.editor.model.HierarchyModel;
import com.ownProject.rigflow.editor.model.SelectableModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.TreeFolderModel;
import com.ownProject.rigflow.editor.ui.pane.PaneHeaderProvider;
import com.ownProject.rigflow.editor.ui.theme.UiTheme;
import com.ownProject.rigflow.editor.ui.tooltip.EditorTooltip;
import com.ownProject.rigflow.editor.ui.widget.EditorSelectBox;

public final class AnimationsListPanel extends Table implements PaneHeaderProvider {
    public ItemTree itemTree;
    EditorSelectBox<SkeletonModel> skeletonSelectBox;
    private Table skeletonTable;
    private Cell skeletonCell;
    private Table headerTable;
    private ImageButton newAnimationButton;
    private SkeletonModel currentSkeleton;

    public AnimationsListPanel() {
        super(EditorGlobals.skin);
        this.setTouchable(Touchable.enabled);
        this.setBackground(EditorGlobals.skin.getDrawable("bg-paneContent"));
        this.newAnimationButton = new ImageButton(EditorGlobals.skin, "newAnimation");
        this.headerTable = new Table().padBottom(1.0f);
        this.headerTable.add(this.newAnimationButton).expand().fill().size(EditorGlobals.buttonHeight);
        this.itemTree = new ItemTree(EditorGlobals.skin.getDrawable("icon-animation")) {
            @Override
            protected void onDoubleClick(SelectableModel selectableModel, int button) {
                if (EditorGlobals.isLeftButton(button)) {
                    EditorGlobals.ui.startRename(selectableModel.getActiveSkeleton(), selectableModel);
                }
            }

            @Override
            protected void onModelSelected(HierarchyModel hierarchyModel) {
                AnimationModel targetAnimation = (AnimationModel)hierarchyModel;
                if (targetAnimation != null && !targetAnimation.selected) {
                    boolean select = true;
                    AnimationModel previousAnimation = targetAnimation.skeleton.getSelectedAnimation(true);
                    if (previousAnimation != null) {
                        if (EditorGlobals.editor.animationBackHistory.size > 50) {
                            EditorGlobals.editor.animationBackHistory.removeIndex(0);
                        }
                        EditorGlobals.editor.animationBackHistory.add(previousAnimation);
                    }
                    EditorGlobals.editor.animationForwardHistory.clear();
                    targetAnimation.setSelected(select);
                    EditorGlobals.ui.refreshAfterAnimationChange(targetAnimation);
                }
            }
        };
        this.skeletonSelectBox = new EditorSelectBox<>(false);
        this.skeletonSelectBox.getSelection().setProgrammaticChangeEvents(false);
        this.skeletonTable = new Table(EditorGlobals.skin);
        this.skeletonTable.padBottom(6.0f).padTop(-1.0f).defaults().space(6.0f);
        this.skeletonTable.add(EditorGlobals.localize("Skeleton:"), "default", UiTheme.current().textSecondary).padBottom(2.0f);
        this.skeletonTable.add(this.skeletonSelectBox).minWidth(30.0f).padRight(-7.0f).row();
        Table groupTable = new Table(EditorGlobals.skin);
        groupTable.pad(0.0f).defaults();
        this.skeletonCell = groupTable.add().left();
        groupTable.row();
        groupTable.add(this.itemTree.scrollPane).grow();
        this.pad(8.0f);
        this.add(groupTable).expand().fill();
        AnimationsListPanel listPanel = this;
        listPanel.skeletonSelectBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                EditorGlobals.editor.selectionMgr.clearSelection();
                EditorGlobals.tree.saveAndSyncSelection();
                listPanel.itemTree.needsRebuild = true;
            }
        });
        listPanel.newAnimationButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                SkeletonModel skeletonModel = listPanel.skeletonSelectBox.getSelection().first();
                if (skeletonModel == null) {
                    Array<SkeletonModel> skeletons = EditorGlobals.editor.getVisibleSkeletons();
                    if (skeletons.isEmpty()) {
                        skeletons = EditorGlobals.editor.project.skeletons;
                    }
                    if (skeletons.notEmpty()) {
                        skeletonModel = skeletons.first();
                    }
                }
                if (skeletonModel != null) {
                    TreeFolderModel treeFolderModel = skeletonModel.animationsRoot;
                    SelectableModel selectedItem = (SelectableModel)listPanel.itemTree.getSelectedValue();
                    if (selectedItem instanceof TreeFolderModel) {
                        treeFolderModel = (TreeFolderModel)selectedItem;
                    } else if (selectedItem instanceof AnimationModel) {
                        treeFolderModel = ((AnimationModel)selectedItem).folder;
                    }
                    EditorGlobals.projectActions.showNewAnimationDialog(skeletonModel, treeFolderModel);
                }
            }
        });
        new EditorTooltip(listPanel.newAnimationButton, EditorGlobals.localizeTooltip("New animation"));
    }

    @Override
    public void act(float delta) {
        super.act(delta);
        Group ancestor;
        for (ancestor = this.getParent(); ancestor != null; ancestor = ancestor.getParent()) {
            if (ancestor.isVisible()) continue;
            return;
        }
        Array<SkeletonModel> skeletons = EditorGlobals.editor.getVisibleSkeletons();
        for (int j = skeletons.size - 1; j >= 0; --j) {
            if (!skeletons.get(j).animations.isEmpty()) continue;
            skeletons.removeIndex(j);
        }
        if (!skeletons.equals(this.skeletonSelectBox.getItems())) {
            this.skeletonSelectBox.setItems(skeletons);
        }
        this.skeletonCell.setActor(skeletons.size > 1 ? this.skeletonTable : null);
        if (skeletons.size == 1) {
            this.skeletonSelectBox.setSelected(skeletons.first());
        } else {
            Array<SkeletonModel> selectedSkeletons = EditorGlobals.editor.selectionMgr.getSelectedSkeletons();
            if (selectedSkeletons.notEmpty()) {
                this.skeletonSelectBox.setSelected(selectedSkeletons.first());
            }
        }
        SkeletonModel selectedSkeleton = this.skeletonSelectBox.getSelection().first();
        if (selectedSkeleton == null) {
            this.itemTree.setRootFolder((TreeFolderModel)null);
        } else {
            this.itemTree.setHierarchyModel(selectedSkeleton.getSelectedAnimation(true));
            if (this.itemTree.rootFolder != selectedSkeleton.animationsRoot) {
                if (this.currentSkeleton != null) {
                    this.currentSkeleton.expandedAnimationFolders.clear();
                    this.itemTree.findExpandedValues(this.currentSkeleton.expandedAnimationFolders);
                }
                this.itemTree.setRootFolder(selectedSkeleton.animationsRoot);
                this.itemTree.restoreExpandedValues(selectedSkeleton.expandedAnimationFolders);
                this.currentSkeleton = selectedSkeleton;
            }
        }
    }

    @Override
    public Table getHeaderTable() {
        return this.headerTable;
    }
}

