package com.ownProject.rigflow.editor.export.ui;

import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.export.ExportImage;
import com.ownProject.rigflow.editor.export.ImageExportOperation;
import com.ownProject.rigflow.editor.model.AnimationModel;
import com.ownProject.rigflow.editor.model.EditorModelBase;
import com.ownProject.rigflow.editor.model.SkinModel;
import com.ownProject.rigflow.editor.playback.AnimationPlaybackController;
import com.ownProject.rigflow.editor.ui.filebrowser.FilePathField;
import com.ownProject.rigflow.editor.utils.UnstableOrderedSet;

final class ExportImageFilePathField extends FilePathField {
    private ExportImagePanel exportImagePanel;

    public ExportImageFilePathField(ExportImagePanel exportImagePanel, boolean isFolder, String extension) {
        super(isFolder, extension);
        this.exportImagePanel = exportImagePanel;
    }

    @Override
    public String getDefaultFileName() {
        try {
            ImageExportOperation imageExportOperation = new ImageExportOperation((ExportImage)this.exportImagePanel.buildExportSettings(), false, 0);
            if (imageExportOperation.controllers.isEmpty()) {
                return null;
            }
            if (imageExportOperation.exportedSkeletons.size != 1) {
                return null;
            }
            UnstableOrderedSet<Object> uniqueSkins = new UnstableOrderedSet<>(64);
            UnstableOrderedSet<Object> uniqueAnimations = new UnstableOrderedSet<>(64);
            Object noneMarker = new Object();
            for (AnimationPlaybackController controller : imageExportOperation.controllers) {
                for (EditorModelBase skin : controller.skins) {
                    uniqueSkins.add(skin == null ? noneMarker : skin);
                }
                for (EditorModelBase animation : controller.animations) {
                    uniqueAnimations.add(animation == null ? noneMarker : animation);
                }
            }
            String fileName = imageExportOperation.exportedSkeletons.first().name;
            if (uniqueSkins.size == 1 && uniqueSkins.first() != noneMarker) {
                fileName = fileName + "-" + ((SkinModel)uniqueSkins.first()).getFullPath().replace('/', '-');
            }
            if (uniqueAnimations.size == 1 && uniqueAnimations.first() != noneMarker) {
                fileName = fileName + "-" + ((AnimationModel)uniqueAnimations.first()).getFullPath().replace('/', '-');
            }
            return fileName;
        }
        catch (Throwable e) {
            EditorGlobals.logDebug("Unable to determine a file name:", e);
            return null;
        }
    }
}

