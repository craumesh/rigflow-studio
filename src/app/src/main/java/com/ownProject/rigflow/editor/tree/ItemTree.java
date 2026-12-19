package com.ownProject.rigflow.editor.tree;

import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.ui.Container;
import com.badlogic.gdx.scenes.scene2d.ui.Tree;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.scenes.scene2d.utils.DragAndDrop;
import com.badlogic.gdx.scenes.scene2d.utils.DragAndDrop.Source;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.HierarchyModel;
import com.ownProject.rigflow.editor.model.SelectableModel;
import com.ownProject.rigflow.editor.model.TreeFolderModel;
import com.ownProject.rigflow.editor.ui.widget.EditorScrollPane;

public class ItemTree extends Tree {
    private static final Array<Object> tempSelection = new Array<>();
    public final EditorScrollPane scrollPane;
    public TreeFolderModel rootFolder;
    public boolean needsRebuild;
    HierarchyModel hierarchyModel;
    private Drawable folderDrawable;
    private Drawable itemDrawable;
    public boolean isEditable = true;
    SelectableModel lastSelected;

    public ItemTree(Drawable itemIcon) {
        super(EditorGlobals.skin, "itemTree");
        this.itemDrawable = itemIcon;
        this.folderDrawable = EditorGlobals.skin.getDrawable("icon-folder");
        this.setPadding(6.0f, 4.0f);
        this.setIconSpacing(5.0f, 4.0f);
        this.setIndentSpacing(EditorGlobals.advancedPrefs.treeIndent);
        this.setYSpacing(0.0f);
        this.getSelection().setToggle(true);
        this.getSelection().setMultiple(false);
        this.getSelection().setProgrammaticChangeEvents(false);
        this.scrollPane = this.createScrollPane();
        this.scrollPane.setFlickScroll(false);
        this.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                SelectableModel selected = (SelectableModel)getSelectedValue();
                if (selected != null) {
                    EditorGlobals.tree.selectItem(selected, false);
                }
                if (selected == null) {
                    if (lastSelected == hierarchyModel) {
                        onModelSelected(null);
                    } else {
                        syncSelection();
                        selected = hierarchyModel;
                        if (selected != null) {
                            EditorGlobals.tree.selectItem(selected, false);
                        }
                    }
                    lastSelected = null;
                } else if (!(selected instanceof TreeFolderModel)) {
                    onModelSelected((HierarchyModel)selected);
                    syncSelection();
                }
                lastSelected = selected;
            }
        });
        this.addListener(new ClickListener(-1) {
            private SelectableModel lastClickedModel;

            @Override
            public void clicked(InputEvent inputEvent, float x, float y) {
                SelectableModelTreeNode node = (SelectableModelTreeNode)getNodeAt(y);
                if (this.getPressedButton() == Input.Buttons.RIGHT && node != null) {
                    if (node.getValue() instanceof TreeFolderModel) {
                        if (node.isExpanded()) {
                            node.collapseAll();
                        } else {
                            node.expandAll();
                        }
                    } else {
                        EditorGlobals.tree.selectItem(node.getValue(), true);
                    }
                }
                if (node == null || node.hasChildren() && x < node.getActor().getX()) {
                    this.lastClickedModel = null;
                    return;
                }
                SelectableModel clickedModel = (SelectableModel)node.getValue();
                if (this.getTapCount() == 2 && EditorGlobals.advancedPrefs.doubleClick) {
                    if (clickedModel == this.lastClickedModel && clickedModel != null) {
                        onDoubleClick(clickedModel, this.getPressedButton());
                    }
                    this.lastClickedModel = null;
                } else {
                    this.lastClickedModel = clickedModel;
                }
            }
        });
    }

    protected EditorScrollPane createScrollPane() {
        return new EditorScrollPane(new Container(this).padRight(5.0f).fill(), "list");
    }

    protected void onModelSelected(HierarchyModel model) {
    }

    protected void onDoubleClick(SelectableModel model, int button) {
    }

    @Override
    public void validate() {
        if (this.needsRebuild) {
            this.rebuild();
        }
        super.validate();
    }

    protected void rebuild() {
        this.needsRebuild = false;
        if (this.rootFolder == null) {
            this.clearChildren();
            return;
        }
        this.findExpandedValues(tempSelection);
        this.clearChildren();
        this.addFolderContents(null, this.rootFolder);
        this.restoreExpandedValues(tempSelection);
        tempSelection.clear();
        if (this.rootFolder.subfolders.isEmpty()) {
            this.setPadding(0.0f, 4.0f);
            this.setIconSpacing(0.0f, 4.0f);
        } else {
            this.setPadding(6.0f, 4.0f);
            this.setIconSpacing(5.0f, 4.0f);
        }
        this.syncSelection();
    }

    public final void setRootFolder(TreeFolderModel folder) {
        if (folder == this.rootFolder) {
            return;
        }
        this.rootFolder = folder;
        this.clearChildren();
        this.rebuild();
    }

    public final void setHierarchyModel(HierarchyModel model) {
        this.hierarchyModel = model;
        this.syncSelection();
    }

    final void syncSelection() {
        SelectableModel selectedModel = (SelectableModel)this.getSelectedValue();
        if (selectedModel != this.hierarchyModel && !(selectedModel instanceof TreeFolderModel)) {
            if (this.hierarchyModel != null) {
                SelectableModelTreeNode selectableModelTreeNode = (SelectableModelTreeNode)this.findNode(this.hierarchyModel);
                if (selectableModelTreeNode == null) {
                    this.hierarchyModel = null;
                } else {
                    this.getSelection().set(selectableModelTreeNode);
                    selectableModelTreeNode.expandTo();
                }
            } else {
                this.getSelection().clear();
            }
            this.lastSelected = this.hierarchyModel;
        }
    }

    private void addFolderContents(SelectableModelTreeNode parentNode, TreeFolderModel folder) {
        for (TreeFolderModel childFolder : folder.subfolders) {
            SelectableModelTreeNode folderNode = this.createNode(childFolder);
            this.addNode(parentNode, folderNode);
            this.addFolderContents(folderNode, childFolder);
        }
        for (HierarchyModel item : folder.items) {
            this.addNode(parentNode, this.createNode(item));
        }
    }

    private void addNode(SelectableModelTreeNode parentNode, SelectableModelTreeNode node) {
        node.setIcon(node.getValue() instanceof TreeFolderModel ? this.folderDrawable : this.itemDrawable);
        if (parentNode == null) {
            this.add(node);
        } else {
            parentNode.add(node);
        }
    }

    protected SelectableModelTreeNode createNode(SelectableModel model) {
        return new SelectableModelTreeNode(model);
    }

    @Override
    public void draw(Batch batch, float parentAlpha) {
        if (EditorGlobals.ui.dragAndDrop.getDragSource() != null) {
            DragAndDrop.Source dragSource = EditorGlobals.ui.dragAndDrop.getDragSource();
            if (dragSource.getActor() != this) {
                this.setOverNode(null);
            }
        }
        super.draw(batch, parentAlpha);
    }
}

