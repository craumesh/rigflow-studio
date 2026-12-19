package com.ownProject.rigflow.editor.skins;

import com.badlogic.gdx.math.Interpolation;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.Group;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.actions.Actions;
import com.badlogic.gdx.scenes.scene2d.ui.Cell;
import com.badlogic.gdx.scenes.scene2d.ui.Container;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.badlogic.gdx.scenes.scene2d.ui.ImageButton;
import com.badlogic.gdx.scenes.scene2d.ui.ImageButton.ImageButtonStyle;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.Tree.Node;
import com.badlogic.gdx.scenes.scene2d.ui.Value;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.badlogic.gdx.scenes.scene2d.utils.DragAndDrop.Payload;
import com.badlogic.gdx.scenes.scene2d.utils.DragAndDrop.Source;
import com.badlogic.gdx.scenes.scene2d.utils.DragAndDrop.Target;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.SkinModel;
import com.ownProject.rigflow.editor.tree.SelectableModelTreeNode;
import com.ownProject.rigflow.editor.ui.pane.PaneHeaderProvider;
import com.ownProject.rigflow.editor.ui.theme.UiTheme;
import com.ownProject.rigflow.editor.ui.tooltip.EditorTooltip;
import com.ownProject.rigflow.editor.ui.widget.EditorScrollPane;
import com.ownProject.rigflow.editor.ui.widget.EditorSelectBox;
import com.ownProject.rigflow.editor.undo.UndoManager;

public final class SkinPanel extends Table implements PaneHeaderProvider {
    ImageButtonStyle imageButtonStyle;
    private Table settingsButtonTable;
    private ImageButton newSkinButton;
    EditorSelectBox<SkeletonModel> skeletonSelectBox;
    private Table contentTable;
    private Cell pinnedHeaderCell;
    private Cell pinnedTreeCell;
    public SkinTree skinTree;
    public SkinTree pinnedSkinTree;
    private SkeletonModel skeletonModel;
    SkinModel skinModel;

    public SkinPanel() {
        super(EditorGlobals.skin);
        this.setTouchable(Touchable.enabled);
        this.setBackground(EditorGlobals.skin.getDrawable("bg-paneContent"));
        this.skinTree = new SkinTree(this) {
            @Override
            protected void rebuild() {
                super.rebuild();
                if (skinModel != null) {
                    SelectableModelTreeNode node = (SelectableModelTreeNode)this.findNode(skinModel);
                    if (node instanceof SkinTreeNode) {
                        SkinPinButton pinButton = ((SkinTreeNode)node).pinButton;
                        if (EditorGlobals.advancedPrefs.animations) {
                            Image image = pinButton.getImage();
                            image.setScale(1.0f);
                            if (pinButton.isChecked()) {
                                image.addAction(Actions.sequence(Actions.scaleTo(0.85f, 0.85f, 0.1f, Interpolation.pow2Out), Actions.scaleTo(1.0f, 1.0f, 0.1f, Interpolation.linear)));
                            } else {
                                image.addAction(Actions.sequence(Actions.moveBy(2.0f, 2.2f, 0.1f, Interpolation.pow2Out), Actions.moveBy(-2.0f, -2.2f, 0.1f, Interpolation.linear)));
                            }
                        }
                    }
                    skinModel = null;
                }
            }
        };
        this.pinnedSkinTree = new SkinTree(this) {
            @Override
            protected EditorScrollPane createScrollPane() {
                return new EditorScrollPane(new Container(this).padRight(5.0f).fill(), "list") {
                    @Override
                    public float getPrefHeight() {
                        return Math.min(Math.round(SkinPanel.this.getHeight() / 2.0f), super.getPrefHeight());
                    }
                };
            }
        };
        this.imageButtonStyle = new ImageButtonStyle();
        this.imageButtonStyle.imageChecked = EditorGlobals.skin.getDrawable("icon-pin-checked");
        this.imageButtonStyle.imageOver = EditorGlobals.skin.getDrawable("icon-pin-over");
        this.imageButtonStyle.down = EditorGlobals.skin.newDrawable("button-default-down");
        this.imageButtonStyle.down.setTopHeight(0.0f);
        this.imageButtonStyle.down.setBottomHeight(0.0f);
        this.newSkinButton = new ImageButton(EditorGlobals.skin, "newSkin");
        this.settingsButtonTable = new Table().padBottom(1.0f);
        this.settingsButtonTable.add(this.newSkinButton).expand().fill().size(EditorGlobals.buttonHeight);
        this.skeletonSelectBox = new EditorSelectBox<>(false);
        this.skeletonSelectBox.getSelection().setProgrammaticChangeEvents(false);
        this.contentTable = new Table(EditorGlobals.skin);
        this.contentTable.padBottom(6.0f).padTop(-1.0f).defaults().space(6.0f);
        this.contentTable.add(EditorGlobals.localize("Skeleton:"), "default", UiTheme.current().textSecondary).padBottom(2.0f);
        this.contentTable.add(this.skeletonSelectBox).minWidth(30.0f).padRight(-7.0f).row();
        Table groupTable = new Table(EditorGlobals.skin);
        groupTable.pad(0.0f);
        this.pinnedHeaderCell = groupTable.add().left();
        groupTable.row();
        groupTable.add(this.skinTree.scrollPane).expand().fill().minHeight(0.0f);
        groupTable.row();
        this.pinnedTreeCell = groupTable.add().fill().minHeight(Value.prefHeight);
        this.pad(8.0f);
        this.add(groupTable).expand().fill();
        this.skeletonSelectBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                EditorGlobals.editor.selectionMgr.clearSelection();
                EditorGlobals.tree.saveAndSyncSelection();
            }
        });
        this.newSkinButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                SkeletonModel skeletonModel = skeletonSelectBox.getSelection().first();
                if (skeletonModel == null) {
                    Array<?> skeletons = EditorGlobals.editor.getVisibleSkeletons();
                    if (skeletons.isEmpty()) {
                        skeletons = EditorGlobals.editor.project.skeletons;
                    }
                    if (skeletons.notEmpty()) {
                        skeletonModel = (SkeletonModel)skeletons.first();
                    }
                }
                if (skeletonModel != null) {
                    EditorGlobals.projectActions.showNewSkinDialog(skeletonModel, skeletonModel.skinsRoot);
                }
            }
        });
        EditorGlobals.ui.dragAndDrop.setCancelTouchFocus(false);
        EditorGlobals.ui.dragAndDrop.addSource(new Source(this.pinnedSkinTree) {
            @Override
            public Payload dragStart(InputEvent inputEvent, float x, float y, int pointer) {
                SelectableModelTreeNode node = (SelectableModelTreeNode)pinnedSkinTree.getNodeAt(y);
                if (node == null) {
                    return null;
                }
                SkinModel skin = (SkinModel)node.getValue();
                UndoManager.setBatching(true);
                UndoManager.record(skin.skeleton.pinnedSkins);
                Payload payload = new Payload();
                payload.setObject(skin);
                return payload;
            }

            @Override
            public void dragStop(InputEvent inputEvent, float x, float y, int pointer, Payload dragPayload, Target dropTarget) {
                UndoManager.setBatching(false);
            }
        });
        EditorGlobals.ui.dragAndDrop.addTarget(new Target(this.pinnedSkinTree) {
            @Override
            public boolean drag(Source dragSource, Payload dragPayload, float x, float y, int pointer) {
                if (dragSource.getActor() != pinnedSkinTree) {
                    return false;
                }
                SkinModel skin = (SkinModel)dragPayload.getObject();
                SelectableModelTreeNode nodeAt = (SelectableModelTreeNode)pinnedSkinTree.getNodeAt(y);
                int targetIndex;
                if (nodeAt == null) {
                    targetIndex = pinnedSkinTree.getRootNodes().size - 1;
                } else {
                    targetIndex = pinnedSkinTree.getRootNodes().indexOf(nodeAt, true);
                }
                int currentIndex = skin.skeleton.pinnedSkins.indexOf(skin, true);
                if (targetIndex != currentIndex) {
                    skin.skeleton.pinnedSkins.removeValue(skin, true);
                    skin.skeleton.pinnedSkins.insert(targetIndex, skin);
                    EditorGlobals.ui.refreshAfterSkinChange(skin);
                    EditorGlobals.ui.markSkinTreesDirty(skin.skeleton);
                    pinnedSkinTree.validate();
                }
                pinnedSkinTree.setOverNode((Node)pinnedSkinTree.getRootNodes().get(targetIndex));
                return true;
            }

            @Override
            public void drop(Source dragSource, Payload dragPayload, float x, float y, int pointer) {
            }
        });
        new EditorTooltip(this.newSkinButton, EditorGlobals.localizeTooltip("New Skin"));
    }

    @Override
    public void act(float delta) {
        super.act(delta);
        for (Group parent = this.getParent(); parent != null; parent = parent.getParent()) {
            if (!parent.isVisible()) {
                return;
            }
        }
        Array<SkeletonModel> visibleSkeletons = EditorGlobals.editor.getVisibleSkeletons();
        for (int j = visibleSkeletons.size - 1; j >= 0; --j) {
            if (!visibleSkeletons.get(j).skins.isEmpty()) continue;
            visibleSkeletons.removeIndex(j);
        }
        if (!visibleSkeletons.equals(this.skeletonSelectBox.getItems())) {
            this.skeletonSelectBox.setItems(visibleSkeletons);
        }
        this.pinnedHeaderCell.setActor(EditorGlobals.editor.project.skeletons.size > 1 && visibleSkeletons.notEmpty() ? this.contentTable : null);
        Array<SkeletonModel> skeletonList = EditorGlobals.editor.getVisibleSkeletons();
        if (skeletonList.size == 1) {
            this.skeletonSelectBox.setSelected(skeletonList.first());
        } else {
            Array<SkeletonModel> selectedSkeletons = EditorGlobals.editor.selectionMgr.getSelectedSkeletons();
            if (selectedSkeletons.notEmpty()) {
                this.skeletonSelectBox.setSelected(selectedSkeletons.first());
            }
        }
        SkeletonModel skeleton = this.skeletonSelectBox.getSelection().first();
        if (skeleton == null) {
            this.skinTree.setRootFolder(null);
            this.pinnedTreeCell.setActor(null);
        } else {
            EditorScrollPane pinnedScrollPane = skeleton.pinnedSkins.notEmpty() ? this.pinnedSkinTree.scrollPane : null;
            if (pinnedScrollPane != this.pinnedTreeCell.getActor()) {
                this.pinnedTreeCell.setActor(pinnedScrollPane);
                this.pinnedTreeCell.padTop(pinnedScrollPane == null ? 0.0f : 4.0f);
            }
            if (skeleton.skins.isEmpty()) {
                this.skinTree.setRootFolder(null);
                this.pinnedSkinTree.clearChildren();
            } else {
                this.pinnedSkinTree.setHierarchyModel(skeleton.skin);
                this.pinnedSkinTree.setRootFolder(skeleton.pinnedSkinsRoot);
                this.skinTree.setHierarchyModel(skeleton.skin);
                if (this.skinTree.rootFolder != skeleton.skinsRoot) {
                    if (this.skeletonModel != null) {
                        this.skeletonModel.expandedSkinFolders.clear();
                        this.skinTree.findExpandedValues(this.skeletonModel.expandedSkinFolders);
                    }
                    this.skinTree.setRootFolder(skeleton.skinsRoot);
                    this.skinTree.restoreExpandedValues(skeleton.expandedSkinFolders);
                    this.skeletonModel = skeleton;
                }
            }
        }
    }

    @Override
    public Table getHeaderTable() {
        return this.settingsButtonTable;
    }
}

