package com.ownProject.rigflow.editor.tree;

import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.audio.ui.AudioFileItem;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.ui.filebrowser.FileBrowserItem;
import java.util.Locale;

public class SkeletonAudioTreeNode extends AssetFolderTreeNode {
    public SkeletonAudioTreeNode(SkeletonModel skeleton) {
        super(skeleton, "icon-audio", EditorGlobals.localize("Audio"), false, true);
    }

    @Override
    protected final String getFolderPath() {
        return this.skeletonModel.audioPath;
    }

    @Override
    protected final FileBrowserItem createFileItem() {
        return new AudioFileItem(this);
    }

    @Override
    protected final boolean isLimited() {
        return this.skeletonModel.project.autoKey;
    }

    @Override
    public final boolean acceptsFile(String fileName) {
        String lowerName = fileName.toLowerCase(Locale.ROOT);
        return lowerName.endsWith(".wav") || lowerName.endsWith(".mp3") || lowerName.endsWith(".ogg");
    }
}

