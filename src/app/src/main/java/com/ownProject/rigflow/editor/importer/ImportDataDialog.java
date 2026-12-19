package com.ownProject.rigflow.editor.importer;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input.Keys;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.ui.Cell;
import com.badlogic.gdx.scenes.scene2d.ui.ImageButton;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.GdxRuntimeException;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import com.badlogic.gdx.utils.ObjectMap;
import com.ownProject.rigflow.editor.Editor;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.export.ui.MessageDetailsDialog;
import com.ownProject.rigflow.editor.files.RecentPathType;
import com.ownProject.rigflow.editor.model.AttachmentModel;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.MeshAttachmentModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.SkinModel;
import com.ownProject.rigflow.editor.model.SkinPlaceholderModel;
import com.ownProject.rigflow.editor.model.SlotModel;
import com.ownProject.rigflow.editor.model.VertexAttachmentModel;
import com.ownProject.rigflow.editor.project.Project;
import com.ownProject.rigflow.editor.tree.ItemTreeNode;
import com.ownProject.rigflow.editor.tree.SkeletonImagesTreeNode;
import com.ownProject.rigflow.editor.ui.dialog.EditorDialog;
import com.ownProject.rigflow.editor.ui.tooltip.EditorTooltip;
import com.ownProject.rigflow.editor.ui.widget.EditorButtonGroup;
import com.ownProject.rigflow.editor.ui.widget.EditorCheckBox;
import com.ownProject.rigflow.editor.ui.widget.EditorSelectBox;
import com.ownProject.rigflow.editor.ui.widget.EditorTextField;
import com.ownProject.rigflow.editor.ui.widget.NumericSlider;
import com.ownProject.rigflow.editor.undo.UndoManager;
import com.ownProject.rigflow.editor.utils.RecentPaths;
import java.util.Locale;

public final class ImportDataDialog extends EditorDialog {
    public EditorTextField filePathField;
    public EditorTextField folderPathField;
    public EditorCheckBox folderRadio;
    public EditorCheckBox fileRadio = new EditorCheckBox(EditorGlobals.localize("JSON or binary file"), "radio");
    private NumericSlider scaleSlider;
    EditorCheckBox newProjectCheckBox;
    EditorCheckBox existingSkeletonRadio;
    private EditorCheckBox ignoreRadio;
    private EditorCheckBox replaceRadio;
    private EditorSelectBox<SkeletonModel> skeletonSelectBox;
    Label createANewSkeletonLabel;
    EditorCheckBox createANewSkeletonRadio;
    public EditorTextField skeletonNameField;
    Cell<Label> fileLabelCell;
    Cell<EditorTextField> pathFieldCell;

    public ImportDataDialog() {
        super(EditorGlobals.localize("Import Data"));
        this.fileRadio.setChecked(true);
        this.folderRadio = new EditorCheckBox(EditorGlobals.localize("Folder"), "radio");
        new EditorButtonGroup(this.fileRadio, this.folderRadio);
        this.scaleSlider = new NumericSlider("scale", 0.01f, 1.0f, 0.001f);
        this.scaleSlider.maxValue = Integer.MAX_VALUE;
        this.scaleSlider.decimals = 2;
        this.scaleSlider.slider.setSnapToValues(0.03f, new float[]{1.0f});
        this.scaleSlider.setValue(1.0f);
        this.folderPathField = new EditorTextField(RecentPaths.getMostRecentPath(RecentPathType.importDataFolder, true, false), "roundLeft");
        this.filePathField = new EditorTextField(RecentPaths.getMostRecentPath(RecentPathType.importDataFile, false, false), "roundLeft");
        ImageButton favoriteButton = EditorGlobals.createImageButton("favorite-checked", "center");
        ImageButton browseButton = EditorGlobals.createImageButton("browse", "right");
        Table pathTable = new Table();
        this.pathFieldCell = pathTable.add(this.filePathField).padRight(-1.0f).growX();
        pathTable.add(favoriteButton).padRight(-1.0f).size(EditorGlobals.iconButtonWidth, EditorGlobals.buttonHeight);
        pathTable.add(browseButton).size(EditorGlobals.iconButtonWidth, EditorGlobals.buttonHeight);
        pathTable.addListener(new ImportDataBrowseListener(this, browseButton, favoriteButton));
        this.newProjectCheckBox = new EditorCheckBox(EditorGlobals.localize("New project"));
        this.newProjectCheckBox.setChecked(true);
        this.existingSkeletonRadio = new EditorCheckBox(EditorGlobals.localize("Import into an existing skeleton:"), "radio");
        this.skeletonSelectBox = new EditorSelectBox<>(false);
        this.ignoreRadio = new EditorCheckBox(EditorGlobals.localize("Ignore"), "radio");
        this.ignoreRadio.setChecked(true);
        this.replaceRadio = new EditorCheckBox(EditorGlobals.localize("Replace"), "radio");
        new EditorButtonGroup(this.ignoreRadio, this.replaceRadio);
        this.createANewSkeletonLabel = EditorGlobals.createLabel(EditorGlobals.localize("Create a new skeleton:"));
        this.createANewSkeletonRadio = new EditorCheckBox(EditorGlobals.localize("Create a new skeleton:"), "radio");
        this.createANewSkeletonRadio.setChecked(true);
        this.skeletonNameField = new EditorTextField(Gdx.files.absolute(this.filePathField.getText()).nameWithoutExtension());
        new EditorButtonGroup(this.existingSkeletonRadio, this.createANewSkeletonRadio);
        new EditorTooltip(this.existingSkeletonRadio, EditorGlobals.localizeTooltip("Only bones, slots, skins, and attachments are imported into the existing skeleton"));
        Table sourceTypeTable = EditorGlobals.rowTable(12, this.fileRadio, this.folderRadio);
        Table attachmentsTable = EditorGlobals.rowTable(6);
        attachmentsTable.add(EditorGlobals.localize("Existing attachments:")).padTop(-1.0f).padBottom(1.0f);
        attachmentsTable.add(this.ignoreRadio).spaceRight(12.0f);
        attachmentsTable.add(this.replaceRadio);
        Table existingSkeletonTable = new Table().bottom();
        existingSkeletonTable.add(this.existingSkeletonRadio).padRight(6.0f);
        existingSkeletonTable.add(this.skeletonSelectBox).expandX().left();
        existingSkeletonTable.row();
        existingSkeletonTable.add(attachmentsTable).colspan(2).left().padLeft(19.0f).padTop(6.0f);
        Table newSkeletonTable = EditorGlobals.rowTable(6, this.createANewSkeletonLabel, this.skeletonNameField).bottom();
        newSkeletonTable.getCell(this.createANewSkeletonLabel).padTop(-1.0f).padBottom(1.0f);
        Cell<Label> newSkeletonCell = newSkeletonTable.getCell(this.createANewSkeletonLabel);
        Table formTable = new Table(EditorGlobals.skin);
        formTable.columnDefaults(0).right().padTop(-1.0f).padBottom(1.0f);
        formTable.defaults().space(5.0f).left();
        formTable.add(EditorGlobals.localize("Import:"));
        formTable.add(sourceTypeTable);
        formTable.row().spaceBottom(0.0f);
        this.fileLabelCell = formTable.add(EditorGlobals.localize("File:"));
        formTable.add(pathTable).fillX().row();
        formTable.add(EditorGlobals.localize("Scale:"));
        formTable.add(this.scaleSlider).fillX();
        formTable.defaults().space(0.0f);
        formTable.row();
        formTable.add();
        formTable.add(this.newProjectCheckBox).row();
        formTable.add().padTop(0.0f);
        formTable.add(newSkeletonTable).padTop(6.0f).row();
        formTable.add().padTop(0.0f);
        formTable.add(existingSkeletonTable).top().padTop(6.0f).row();
        EditorGlobals.finishActions(EditorGlobals.animateExpand(existingSkeletonTable, 6.0f, false));
        EditorGlobals.finishActions(EditorGlobals.animateExpand(attachmentsTable, 6.0f, false));
        this.button(EditorGlobals.createImageTextButton(EditorGlobals.localize("Import"), "importData"), Boolean.TRUE).button(EditorGlobals.createImageTextButton(EditorGlobals.localize("Cancel"), "cancel"), Boolean.FALSE).key(Keys.ENTER, Boolean.TRUE).key(Keys.ESCAPE, Boolean.FALSE);
        this.getContentTable().padTop(6.0f).padBottom(8.0f);
        this.getContentTable().add(formTable);
        sourceTypeTable.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (fileRadio.isChecked()) {
                    fileLabelCell.setActor(new Label(EditorGlobals.localize("File:"), EditorGlobals.skin));
                    pathFieldCell.setActor(filePathField);
                    boolean isNewProject = newProjectCheckBox.isChecked();
                    EditorGlobals.animateExpand(newSkeletonTable, 6.0f, true);
                    EditorGlobals.animateExpand(existingSkeletonTable, 6.0f, !isNewProject);
                    newSkeletonCell.setActor(isNewProject ? createANewSkeletonLabel : createANewSkeletonRadio);
                    newSkeletonCell.padTop(isNewProject ? -2.0f : 0.0f);
                } else {
                    fileLabelCell.setActor(new Label(EditorGlobals.localize("Folder:"), EditorGlobals.skin));
                    pathFieldCell.setActor(folderPathField);
                    EditorGlobals.animateExpand(newSkeletonTable, 6.0f, false);
                    EditorGlobals.animateExpand(existingSkeletonTable, 6.0f, false);
                }
            }
        });
        this.existingSkeletonRadio.addListener(new ImportDataExistingSkeletonChangeListener(this, attachmentsTable));
        this.newProjectCheckBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (folderRadio.isChecked()) {
                    return;
                }
                boolean isNewProject = newProjectCheckBox.isChecked();
                EditorGlobals.animateExpand(existingSkeletonTable, 6.0f, !isNewProject);
                newSkeletonCell.setActor(isNewProject ? createANewSkeletonLabel : createANewSkeletonRadio);
                newSkeletonCell.padTop(isNewProject ? -2.0f : 0.0f);
            }
        });
    }

    @Override
    public void act(float delta) {
        super.act(delta);
        float previousHeight = this.getHeight();
        this.pack();
        this.moveBy(0.0f, EditorGlobals.round(previousHeight - this.getHeight()));
    }

    public EditorDialog show(Stage targetStage) {
        super.show(targetStage);
        this.skeletonSelectBox.setItems(EditorGlobals.editor.project.skeletons);
        return this;
    }

    @Override
    public void onResult(Object result) {
        if (!((Boolean)result)) {
            return;
        }
        FileHandle fileHandle = Gdx.files.absolute(this.fileRadio.isChecked() ? this.filePathField.getText() : this.folderPathField.getText());
        if (this.fileRadio.isChecked()) {
            if (!fileHandle.exists()) {
                EditorGlobals.ui.showCenteredInfoDialog(EditorGlobals.localize("Invalid selection"), EditorGlobals.localize("The file specified does not exist. Please enter a Rigflow JSON or binary data file."), this);
                return;
            }
            if (this.createANewSkeletonRadio.isChecked()) {
                if (!this.validateNameNotEmpty(this, this.skeletonNameField.getText())) {
                    return;
                }
                if (!this.newProjectCheckBox.isChecked()) {
                    for (SkeletonModel skeleton : EditorGlobals.editor.project.skeletons) {
                        if (!skeleton.getItemName().equals(this.skeletonNameField.getText())) continue;
                        EditorGlobals.ui.showCenteredInfoDialog(EditorGlobals.localize("Name conflict"), EditorGlobals.localize("A skeleton with this name already exists.\nPlease enter a unique skeleton name."), this);
                        return;
                    }
                }
            }
            if (this.existingSkeletonRadio.isChecked() && this.skeletonSelectBox.getSelected() == null) {
                EditorGlobals.ui.showCenteredInfoDialog(EditorGlobals.localize("Invalid selection"), EditorGlobals.localize("This project does not contain any skeletons."), this);
                return;
            }
        } else if (!fileHandle.exists()) {
            EditorGlobals.ui.showCenteredInfoDialog(EditorGlobals.localize("Invalid selection"), EditorGlobals.localize("The file specified does not exist."), this);
            return;
        }
        if (this.newProjectCheckBox.isChecked()) {
            EditorGlobals.ui.runIfSaved(new Runnable() {
                @Override
                public void run() {
                    EditorGlobals.editor.project.updateSkeletons();
                    EditorGlobals.editor.project = new Project();
                    EditorGlobals.ui.mainMenu.finishProjectLoad(null, true, true);
                    EditorGlobals.ui.showToast(EditorGlobals.localize("New project created."));
                    importData(fileHandle);
                }
            });
            return;
        }
        this.importData(fileHandle);
    }

     void importData(FileHandle fileHandle) {
        RecentPaths.addRecentPath(this.fileRadio.isChecked() ? RecentPathType.importDataFile : RecentPathType.importDataFolder, this.folderRadio.isChecked(), fileHandle.path(), true);
        UndoManager.setDisabled(true);
        // setDisabled commits the edits made before the import, so a failed import rolls back only its own records.
        int undoMark = UndoManager.getLatestRecordId();
        Array<SkeletonModel> previousSkeletons = new Array<>(EditorGlobals.editor.project.skeletons);
        try {
            int importedCount = 0;
            StringBuilder warnings = new StringBuilder(256);
            SkeletonModel importedSkeleton = null;
            if (fileHandle.isDirectory()) {
                for (FileHandle file : fileHandle.list()) {
                    if (file.isDirectory() || !ImportDataDialog.isSkeletonDataFile(file)) continue;
                    String baseName = file.nameWithoutExtension();
                    String uniqueName = EditorGlobals.uniqueName(baseName, EditorGlobals.editor.project.skeletons, null);
                    if (!baseName.equals(uniqueName)) {
                        warnings.append("Skeleton renamed: " + baseName + " -> " + uniqueName + "\n");
                    }
                    SkeletonModel skeleton = EditorGlobals.editor.skeletonImporter.importSkeleton(EditorGlobals.editor.project, file, uniqueName, this.scaleSlider.value, warnings);
                    if (importedSkeleton == null) {
                        importedSkeleton = skeleton;
                    }
                    ++importedCount;
                }
                if (importedCount == 0) {
                    throw new GdxRuntimeException("No JSON or binary skeleton data files in folder: " + fileHandle.path());
                }
                UndoManager.setDisabled(false);
            } else {
                String skeletonName = this.createANewSkeletonRadio.isChecked() ? this.skeletonNameField.getText() : "imported";
                importedSkeleton = EditorGlobals.editor.skeletonImporter.importSkeleton(EditorGlobals.editor.project, fileHandle, skeletonName, this.scaleSlider.value, warnings);
                UndoManager.setDisabled(false);
                if (!this.newProjectCheckBox.isChecked() && this.existingSkeletonRadio.isChecked()) {
                    EditorGlobals.editor.project.skeletons.removeValue(importedSkeleton, true);
                    UndoManager.setBatching(true);
                    this.mergeIntoSkeleton(importedSkeleton, this.skeletonSelectBox.getSelected(), warnings);
                }
                if (this.existingSkeletonRadio.isChecked() && this.skeletonSelectBox.getSelected() != null) {
                    importedSkeleton.name = this.skeletonSelectBox.getSelected().name;
                }
                importedCount = 1;
            }
            Array<SkeletonModel> newSkeletons = new Array<>(EditorGlobals.editor.project.skeletons);
            EditorGlobals.editor.project.skeletons.clear();
            EditorGlobals.editor.project.skeletons.addAll(previousSkeletons);
            UndoManager.beginAndRecord(EditorGlobals.editor.project.skeletons);
            EditorGlobals.editor.project.skeletons.clear();
            EditorGlobals.editor.project.skeletons.addAll(newSkeletons);
            UndoManager.setBatching(false);
            SkeletonImagesTreeNode.reloadAll(500, 1000);
            EditorGlobals.ui.topBar.viewportZoomPanel.zoomFitButton.toggle();
            EditorGlobals.tree.rebuildAllTrees();
            ItemTreeNode itemTreeNode = EditorGlobals.selectionHistory.findNode(importedSkeleton);
            if (itemTreeNode != null) {
                itemTreeNode.setExpanded(true);
            }
            EditorGlobals.ui.updateToolbar();
            String warningText = warnings.toString().trim();
            if (warningText.isEmpty()) {
                if (importedCount == 1) {
                    EditorGlobals.ui.showToast(EditorGlobals.localize("Skeleton imported:") + " " + importedSkeleton.name);
                } else {
                    EditorGlobals.ui.showToast(EditorGlobals.localize("Skeletons imported."));
                }
            } else {
                EditorGlobals.logInfo(warningText);
                new MessageDetailsDialog(EditorGlobals.localize("Import warnings"), EditorGlobals.localize("The skeleton data was imported with the following warnings:"), warningText, true, true).show(EditorGlobals.stage);
            }
            EditorGlobals.editor.project.importDataPath = fileHandle.file().getAbsolutePath();
        }
        catch (Throwable throwable) {
            // All or nothing: the skeletons imported before the failure and a partial merge are taken back.
            UndoManager.setDisabled(false);
            UndoManager.setBatching(false);
            if (UndoManager.getLatestRecordId() > undoMark) {
                // Only when the import recorded something: rollbackTo also clears the redo history.
                UndoManager.rollbackTo(undoMark);
            }
            EditorGlobals.editor.project.skeletons.clear();
            EditorGlobals.editor.project.skeletons.addAll(previousSkeletons);
            String versionInfo = "";
            try {
                JsonValue root = new JsonReader().parse(fileHandle);
                JsonValue skeletonJson = root.get("skeleton");
                if (skeletonJson != null) {
                    String jsonVersion = skeletonJson.getString("rigflow", (String)null);
                    if (jsonVersion != null) {
                        versionInfo = "\n\n" + EditorGlobals.localizeFormat("JSON version: %1\n\nRigflow version: %2", jsonVersion, "1.0.0");
                    }
                }
            }
            catch (Throwable ignored) {
                // not readable as JSON: report the import error without version details
            }
            EditorGlobals.tree.rebuildAllTrees();
            EditorGlobals.ui.updateToolbar();
            EditorGlobals.logError("Error importing skeleton:", throwable);
            EditorGlobals.ui.showErrorDialog(EditorGlobals.localize("Error importing skeleton"), EditorGlobals.localize("An error occurred while importing the skeleton. Please be sure to choose a valid skeleton JSON or binary file.") + versionInfo);
        }
    }

    /** The skeleton data files a folder import reads, as a single dropped file is recognized. */
    static boolean isSkeletonDataFile(FileHandle file) {
        String extension = file.extension().toLowerCase(Locale.ROOT);
        return extension.equals("json") || extension.equals("rfb") || extension.equals("skel");
    }

    /**
     * With "Ignore", an existing mesh is kept in place of the imported one of the same name, and the imported linked meshes
     * of that mesh use the existing one as their parent.
     */
    private static void useExistingParentMesh(ObjectMap<VertexAttachmentModel, MeshAttachmentModel> meshCopies, AttachmentModel sourceAttachment, AttachmentModel existing) {
        if (sourceAttachment instanceof MeshAttachmentModel && ((MeshAttachmentModel)sourceAttachment).isUnlinkedMesh()
                && existing instanceof MeshAttachmentModel && ((MeshAttachmentModel)existing).isUnlinkedMesh()) {
            meshCopies.put((MeshAttachmentModel)sourceAttachment, (MeshAttachmentModel)existing);
        }
    }

    private void mergeIntoSkeleton(SkeletonModel source, SkeletonModel target, StringBuilder warnings) {
        UndoManager.record(target.bones);
        for (BoneModel bone : source.bones) {
            if (bone.parent == null || target.findBone(bone.name) != null) continue;
            BoneModel parentBone = bone.parent.parent == null ? target.bones.first() : target.findBone(bone.parent.name);
            Vector2 localPos = Editor.worldToLocal(parentBone, new Vector2(bone.getWorldX(), bone.getWorldY()));
            BoneModel newBone = new BoneModel(bone, target, parentBone);
            newBone.setupX = localPos.x;
            newBone.setupY = localPos.y;
            target.addBone(newBone);
        }
        target.updateWorldTransform();
        UndoManager.record(target.slots);
        UndoManager.record(target.drawOrder);
        int insertIndex = -1;
        for (SlotModel slot : source.slots) {
            int existingIndex = target.findSlotIndex(slot.name);
            if (existingIndex != -1) {
                insertIndex = existingIndex;
                continue;
            }
            SlotModel newSlot = new SlotModel(slot, target);
            target.slots.insert(++insertIndex, newSlot);
            target.drawOrder.add(newSlot);
        }
        UndoManager.record(target.skins);
        for (SkinModel skin : source.skins) {
            if (target.skinsRoot.findItemByPath(skin.getFullPath()) != null) continue;
            SkinModel newSkin = new SkinModel(skin, target);
            target.skins.add(newSkin);
        }
        ObjectMap<VertexAttachmentModel, MeshAttachmentModel> meshCopies = new ObjectMap<>();
        boolean ignoreExisting = this.ignoreRadio.isChecked();
        UndoManager.record(target.attachments);
        for (AttachmentModel sourceAttachment : source.attachments) {
            if (sourceAttachment.hasSkinPlaceholder()) continue;
            SlotModel targetSlot = target.findSlot(sourceAttachment.slot.name);
            String attachmentName = sourceAttachment.name;
            // A slot can hold an attachment and a skin placeholder of the same name: each is matched with its own kind.
            AttachmentModel existing = sourceAttachment.isSkinPlaceholder() ? target.findSkinPlaceholder(targetSlot, attachmentName)
                    : target.findPlainAttachment(targetSlot, attachmentName);
            if (existing != null) {
                if (ignoreExisting || sourceAttachment.isSkinPlaceholder()) {
                    if (ignoreExisting) ImportDataDialog.useExistingParentMesh(meshCopies, sourceAttachment, existing);
                    continue;
                }
                targetSlot.skeleton.deleteAttachment(existing, true, false);
            }
            if (EditorGlobals.isLinkedMeshAttachment(sourceAttachment)) continue;
            AttachmentModel newAttachment;
            if (sourceAttachment.isSkinPlaceholder()) {
                SkinPlaceholderModel placeholder = new SkinPlaceholderModel();
                placeholder.name = attachmentName;
                placeholder.slot = targetSlot;
                target.attachments.add(placeholder);
                EditorGlobals.refreshItemName(placeholder);
                newAttachment = placeholder;
            } else {
                newAttachment = AttachmentModel.copyAttachment(sourceAttachment, source);
                newAttachment.moveToBone(targetSlot.bone);
                AttachmentModel targetCopy = AttachmentModel.copyAttachment(sourceAttachment, target);
                newAttachment.transferToSkeleton(target, targetSlot);
                newAttachment.skin = targetCopy.skin;
                newAttachment.skinPlaceholder = targetCopy.skinPlaceholder;
                if (newAttachment instanceof MeshAttachmentModel) {
                    meshCopies.put((MeshAttachmentModel)sourceAttachment, (MeshAttachmentModel)newAttachment);
                }
                EditorGlobals.refreshItemName(newAttachment);
            }
            if (!sourceAttachment.isSlotActiveAttachment()) continue;
            UndoManager.record(newAttachment.slot);
            newAttachment.slot.activeAttachment = newAttachment;
        }
        for (SkinModel sourceSkin : source.skins) {
            SkinModel targetSkin = (SkinModel)target.skinsRoot.findItemByPath(sourceSkin.getFullPath());
            UndoManager.record(targetSkin.attachments);
            for (AttachmentModel skinAttachment : source.attachments) {
                if (skinAttachment.skin != sourceSkin) continue;
                SlotModel targetSlot = target.findSlot(skinAttachment.slot.name);
                AttachmentModel existing = targetSkin.findPlaceholderAttachment(targetSlot, skinAttachment.skinPlaceholder.name);
                if (existing != null) {
                    if (ignoreExisting) {
                        ImportDataDialog.useExistingParentMesh(meshCopies, skinAttachment, existing);
                        continue;
                    }
                    targetSlot.skeleton.deleteAttachment(existing, true, false);
                }
                if (EditorGlobals.isLinkedMeshAttachment(skinAttachment)) continue;
                AttachmentModel copied = AttachmentModel.copyAttachment(skinAttachment, source);
                copied.moveToBone(targetSlot.bone);
                AttachmentModel targetCopy = AttachmentModel.copyAttachment(skinAttachment, target);
                copied.transferToSkeleton(target, targetSlot);
                copied.skin = targetCopy.skin;
                copied.skinPlaceholder = targetCopy.skinPlaceholder;
                if (copied instanceof MeshAttachmentModel && ((MeshAttachmentModel)copied).isUnlinkedMesh()) {
                    meshCopies.put((MeshAttachmentModel)skinAttachment, (MeshAttachmentModel)copied);
                }
                targetSkin.attachments.add(copied);
                EditorGlobals.refreshItemName(copied);
                if (!skinAttachment.skinPlaceholder.isSlotActiveAttachment()) continue;
                UndoManager.record(copied.slot);
                copied.slot.activeAttachment = copied.skinPlaceholder;
            }
        }
        for (AttachmentModel sourceItem : source.attachments) {
            if (!(sourceItem instanceof MeshAttachmentModel)) continue;
            MeshAttachmentModel mesh = (MeshAttachmentModel)sourceItem;
            if (!mesh.isLinkedMesh()) continue;
            SlotModel slotModel = target.findSlot(mesh.slot.name);
            // Both checks come before the copy: transferToSkeleton adds the copy to the target.
            // An existing attachment of the same name is kept ("Ignore"); with "Replace" the loops above deleted it.
            AttachmentModel existing;
            if (mesh.hasSkinPlaceholder()) {
                SkinModel targetSkin = (SkinModel)target.skinsRoot.findItemByPath(mesh.skin.getFullPath());
                existing = targetSkin.findPlaceholderAttachment(slotModel, mesh.skinPlaceholder.name);
            } else {
                existing = target.findPlainAttachment(slotModel, mesh.name);
            }
            if (existing != null) continue;
            MeshAttachmentModel parentMesh = meshCopies.get(EditorGlobals.getSourceAttachment(mesh));
            if (parentMesh == null) {
                // The attachment kept in the target in place of the parent is not a mesh the linked mesh can use.
                warnings.append("Linked mesh skipped, parent mesh not found: " + EditorGlobals.describeAttachment(mesh) + "\n");
                continue;
            }
            MeshAttachmentModel linkedMesh = (MeshAttachmentModel)AttachmentModel.copyAttachment(mesh, source);
            linkedMesh.moveToBone(slotModel.bone);
            MeshAttachmentModel targetCopy = (MeshAttachmentModel)AttachmentModel.copyAttachment(mesh, target);
            linkedMesh.transferToSkeleton(target, slotModel);
            linkedMesh.setParentMesh(parentMesh);
            linkedMesh.skin = targetCopy.skin;
            linkedMesh.skinPlaceholder = targetCopy.skinPlaceholder;
            EditorGlobals.refreshItemName(linkedMesh);
            if (mesh.hasSkinPlaceholder()) {
                linkedMesh.skin.attachments.add(linkedMesh);
                if (!mesh.skinPlaceholder.isSlotActiveAttachment()) continue;
                UndoManager.record(linkedMesh.slot);
                linkedMesh.slot.activeAttachment = linkedMesh.skinPlaceholder;
                continue;
            }
            if (!mesh.isSlotActiveAttachment()) continue;
            UndoManager.record(linkedMesh.slot);
            linkedMesh.slot.activeAttachment = linkedMesh;
        }
        EditorGlobals.tree.rebuildSkeletonTree(target);
    }

    static final class ImportDataExistingSkeletonChangeListener extends ChangeListener {
        private Table attachmentsTable;
        private ImportDataDialog importDataDialog;

        ImportDataExistingSkeletonChangeListener(ImportDataDialog dialog, Table table) {
            this.importDataDialog = dialog;
            this.attachmentsTable = table;
        }

        @Override
        public void changed(ChangeEvent changeEvent, Actor actor) {
            EditorGlobals.animateExpand(this.attachmentsTable, 6.0f, this.importDataDialog.existingSkeletonRadio.isChecked());
        }
    }
}
