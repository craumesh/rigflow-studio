package org.rigflow.editor.properties.skin;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.ImageTextButton;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.badlogic.gdx.utils.Array;
import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.dopesheet.DuplicateKeyedItemsDialog;
import org.rigflow.editor.model.HierarchyModel;
import org.rigflow.editor.model.SkinMembershipService;
import org.rigflow.editor.model.SkinModel;
import org.rigflow.editor.properties.PropertyGroupBox;
import org.rigflow.editor.properties.PropertyGroupHeader;
import org.rigflow.editor.properties.PropertyPanelBase;
import org.rigflow.editor.tree.ItemTreeNode;
import org.rigflow.editor.ui.dialog.RenameItemsDialog;
import org.rigflow.editor.ui.pane.OverlayStack;
import org.rigflow.editor.ui.tooltip.EditorTooltip;
import org.rigflow.editor.ui.widget.EditorCheckBox;
import org.rigflow.editor.ui.widget.IconSelectBox;
import org.rigflow.editor.undo.UndoManager;

public final class MultiSkinPropertyPanel extends PropertyPanelBase {
    Array<SkinModel> items = new Array<>();
    private PropertyGroupBox propertyGroupBox = new PropertyGroupBox();
    EditorCheckBox exportCheckBox = new EditorCheckBox(EditorGlobals.localize("Export"));
    IconSelectBox folderSelectBox;
    ImageTextButton addToSkinButton;

    public MultiSkinPropertyPanel() {
        Array<String> iconNames = (Array)Array.with("icon-new", "icon-folder");
        this.folderSelectBox = new IconSelectBox(Array.with(EditorGlobals.localize("New..."), EditorGlobals.localize("Folder")), iconNames, "icons");
        this.addToSkinButton = EditorGlobals.createImageTextButton(EditorGlobals.localize("Add to Skin"), "skinAdd", "toggle");
        Table buttonTable = new Table();
        buttonTable.add(this.folderSelectBox);
        buttonTable.add(new OverlayStack(this.addToSkinButton)).padLeft(-3.0f);
        Actor[] actors = new Actor[]{this.exportCheckBox};
        PropertyGroupHeader propertyGroupHeader = new PropertyGroupHeader("icon-options", EditorGlobals.localize("Options"));
        this.propertyGroupBox.addRow(true, propertyGroupHeader, actors);
        this.contentTable.add(this.propertyGroupBox).expandX().fillX().padLeft(-2.0f).row();
        this.contentTable.add(buttonTable);
        new EditorTooltip(this.exportCheckBox, EditorGlobals.localizeTooltip("When unchecked, the skin won't be exported"));
        this.folderSelectBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                String selected = folderSelectBox.getSelected();
                if (selected == null) {
                    return;
                }
                if (selected.equals(EditorGlobals.localize("Folder"))) {
                    SkinModel skinModel = items.first();
                    EditorGlobals.projectActions.showNewFolderDialog(skinModel.skeleton, skinModel.folder, items.toArray(HierarchyModel.class));
                }
                folderSelectBox.setSelectedIndex(0);
            }
        });
        this.exportCheckBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                EditorGlobals.editor.cancelMode();
                UndoManager.beginGroup();
                for (SkinModel skin : items) {
                    UndoManager.record(skin);
                    skin.exportEnabled = exportCheckBox.isChecked();
                }
                EditorGlobals.tree.refreshTree();
                UndoManager.commitGroup();
            }
        });
        this.addToSkinButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (!addToSkinButton.isChecked()) {
                    addToSkinButton.setChecked(false);
                    EditorGlobals.editor.cancelMode();
                    return;
                }
                SkinMembershipService.beginAddToSkins(items, addToSkinButton);
            }
        });
    }

    @Override
    public void onDuplicate() {
        new DuplicateKeyedItemsDialog(this.items);
    }

    @Override
    public void onDelete() {
        EditorGlobals.projectActions.confirmDeleteSkins();
    }

    @Override
    public void onRename() {
        new RenameItemsDialog(this.items).show(EditorGlobals.stage);
    }

    @Override
    public void setSelection(Array<ItemTreeNode> selectedNodes) {
        this.label.setText(selectedNodes.size + " " + EditorGlobals.localize("Skins"));
        this.duplicateButton.setDisabled(EditorGlobals.editor.animateMode);
        this.addToSkinButton.setDisabled(EditorGlobals.editor.animateMode);
        this.items.clear();
        Boolean exportState = null;
        for (ItemTreeNode itemTreeNode : selectedNodes) {
            SkinModel skin = (SkinModel)itemTreeNode.getValue();
            this.items.add(skin);
            if (exportState == null) {
                exportState = skin.exportEnabled;
            }
            if (exportState == skin.exportEnabled) continue;
            exportState = Boolean.FALSE;
        }
        this.exportCheckBox.setChecked(exportState);
    }
}

