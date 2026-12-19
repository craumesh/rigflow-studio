package com.ownProject.rigflow.editor.properties.attachment;

import com.badlogic.gdx.Input.Keys;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.ui.Cell;
import com.badlogic.gdx.scenes.scene2d.ui.CheckBox;
import com.badlogic.gdx.scenes.scene2d.ui.ImageButton;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.hotkey.HotkeyTooltip;
import com.ownProject.rigflow.editor.mesh.UnlinkMeshConfirmDialog;
import com.ownProject.rigflow.editor.model.MeshAttachmentModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.SkinModel;
import com.ownProject.rigflow.editor.properties.PropertyGroupHeader;
import com.ownProject.rigflow.editor.ui.pane.OverlayStack;
import com.ownProject.rigflow.editor.ui.tooltip.EditorTooltip;
import com.ownProject.rigflow.editor.ui.widget.EditorCheckBox;
import com.ownProject.rigflow.editor.viewport.AttachmentLabelWidget;
import com.ownProject.rigflow.editor.viewport.SkinLabelWidget;

public final class LinkedMeshPropertyPanel extends MeshAttachmentPropertyPanel {
    private HotkeyTooltip inheritDeformTooltip = new HotkeyTooltip(EditorGlobals.localize("Animations that deform the parent mesh will also deform this mesh"));
    private HotkeyTooltip inheritDeformDisabledTooltip = new HotkeyTooltip(EditorGlobals.localize("Inheriting deform is only possible in the same slot as the parent mesh"));
    SkinLabelWidget skinLabelWidget;
    private AttachmentLabelWidget attachmentLabelWidget;
    CheckBox inheritDeformCheckBox;
    private Table linkTable;
    private ImageButton meshUnlinkButton;

    public LinkedMeshPropertyPanel() {
        this.inheritDeformDisabledTooltip.delayScale = 0.5f;
        this.skinLabelWidget = new SkinLabelWidget(EditorGlobals.skin);
        this.attachmentLabelWidget = new AttachmentLabelWidget();
        this.inheritDeformCheckBox = new EditorCheckBox(EditorGlobals.localize("Inherit deform"));
        Cell<Label> cell = (Cell)this.inheritDeformCheckBox.getLabelCell().fillX().minWidth(0.0f);
        cell.getActor().setEllipsis(true);
        this.meshUnlinkButton = EditorGlobals.createImageButton("meshUnlink", "hover");
        this.linkTable = new Table();
        Actor[] actors = new Actor[]{this.imagePathField};
        Actor header = new PropertyGroupHeader("icon-imagePath", EditorGlobals.localize("Image path"));
        this.attachmentPropertyBox.addRow(false, header, actors);
        actors = new Actor[]{this.linkTable};
        header = new PropertyGroupHeader("icon-mesh", EditorGlobals.localize("Mesh"));
        this.attachmentPropertyBox.addRow(false, header, actors).pad(0.0f);
        actors = new Actor[]{this.selectCheckBox, this.exportCheckBox, this.nameCheckBox};
        header = new PropertyGroupHeader("icon-options", EditorGlobals.localize("Options"));
        this.attachmentPropertyBox.addRow(false, header, actors);
        actors = new Actor[]{new OverlayStack(this.inheritDeformCheckBox), new OverlayStack(this.wireframeCheckBox)};
        header = null;
        this.attachmentPropertyBox.addRow(false, header, actors);
        actors = new Actor[]{this.colorPreviewButton};
        header = new PropertyGroupHeader("icon-color", EditorGlobals.localize("Color"));
        this.attachmentPropertyBox.addRow(true, header, actors);
        this.contentTable.clearChildren();
        this.contentTable.add(this.attachmentPropertyBox).expandX().fillX().padLeft(-2.0f);
        this.contentTable.row();
        this.contentTable.add(EditorGlobals.rowTable(4, new OverlayStack(this.freezeButton), new OverlayStack(this.resetButton))).row();
        this.contentTable.add(this.slotButtonsTable).row();
        this.meshUnlinkButton.addListener(new LinkedMeshUnlinkListener(this, -1));
        this.skinLabelWidget.addListener(new ClickListener(-1) {
            @Override
            public void clicked(InputEvent inputEvent, float x, float y) {
                if (skinLabelWidget.skinModel != null) {
                    SkinModel skin = skinLabelWidget.skinModel;
                    EditorGlobals.tree.selectItem(skin, true);
                }
            }
        });
        this.attachmentLabelWidget.addListener(new ClickListener(-1) {
            @Override
            public void clicked(InputEvent inputEvent, float x, float y) {
                MeshAttachmentModel meshAttachmentModel = (MeshAttachmentModel)attachmentModel;
                if (meshAttachmentModel.parentMesh.hasSkinPlaceholder()) {
                    meshAttachmentModel.parentMesh.skin.skeleton.setSkinActive(meshAttachmentModel.parentMesh.skin, true, true);
                    SkeletonModel skeletonModel = meshAttachmentModel.parentMesh.skin.skeleton;
                    EditorGlobals.tree.rebuildSkeletonTree(skeletonModel, true, true);
                }
                MeshAttachmentModel parentMesh = meshAttachmentModel.parentMesh;
                EditorGlobals.tree.selectItem(parentMesh, true);
            }
        });
        this.inheritDeformCheckBox.addListener(new LinkedMeshInheritDeformListener(this));
        new EditorTooltip(this.meshUnlinkButton, EditorGlobals.localizeTooltip("Unlink this mesh from the source mesh"));
    }

    @Override
    public void loadMesh(MeshAttachmentModel mesh) {
        super.loadMesh(mesh);
        this.label.setText(EditorGlobals.localize("Linked Mesh") + ": " + mesh.name);
        this.attachmentLabelWidget.setAttachmentModel(mesh.parentMesh);
        this.linkTable.clearChildren();
        if (mesh.isLinkedMesh() && mesh.parentMesh.hasSkinPlaceholder()) {
            this.skinLabelWidget.setSkinModel(mesh.parentMesh.skin);
            this.linkTable.add(this.skinLabelWidget).height(EditorGlobals.buttonHeight + 2.0f);
        } else {
            this.skinLabelWidget.setSkinModel((SkinModel)null);
        }
        this.linkTable.add(this.attachmentLabelWidget).height(EditorGlobals.buttonHeight + 2.0f);
        this.linkTable.add(this.meshUnlinkButton).expand().left();
        this.inheritDeformCheckBox.setChecked(mesh.inheritDeform);
        this.inheritDeformCheckBox.setDisabled(EditorGlobals.editor.animateMode || mesh.slot != mesh.parentMesh.slot);
        this.inheritDeformCheckBox.removeListener(this.inheritDeformTooltip);
        this.inheritDeformCheckBox.removeListener(this.inheritDeformDisabledTooltip);
        if (!EditorGlobals.editor.animateMode && mesh.slot != mesh.parentMesh.slot) {
            this.inheritDeformCheckBox.addListener(this.inheritDeformDisabledTooltip);
        } else {
            this.inheritDeformCheckBox.addListener(this.inheritDeformTooltip);
        }
    }

    public static final class LinkedMeshUnlinkListener extends ClickListener {
        private LinkedMeshPropertyPanel panel;

        LinkedMeshUnlinkListener(LinkedMeshPropertyPanel panel, int button) {
            super(button);
            this.panel = panel;
        }

        @Override
        public void clicked(InputEvent inputEvent, float x, float y) {
            MeshAttachmentModel meshAttachmentModel = (MeshAttachmentModel)this.panel.attachmentModel;
            UnlinkMeshConfirmDialog dialog = new UnlinkMeshConfirmDialog(EditorGlobals.localize("Unlink Mesh"), meshAttachmentModel);
            dialog.text(EditorGlobals.localize("The source mesh has been keyed in animations.") + "\n\n" + EditorGlobals.localize("Do you want to duplicate the keys?"));
            dialog.button(EditorGlobals.createImageTextButton(EditorGlobals.localize("Yes"), "ok"), Boolean.TRUE).button(EditorGlobals.createImageTextButton(EditorGlobals.localize("No"), "cancel"), Boolean.FALSE).key(Keys.ENTER, Boolean.TRUE).key(Keys.SPACE, Boolean.TRUE).key(Keys.Y, Boolean.TRUE).key(Keys.N, Boolean.FALSE).key(Keys.ESCAPE, Boolean.FALSE);
            if (meshAttachmentModel.inheritDeform && meshAttachmentModel.parentMesh.isKeyedInAnimations()) {
                dialog.show(EditorGlobals.stage);
            } else {
                dialog.result(Boolean.FALSE);
            }
        }
    }
}
