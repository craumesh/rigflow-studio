package com.ownProject.rigflow.editor.images;

import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.ownProject.rigflow.editor.ui.filebrowser.FileBrowserItem;
import com.ownProject.rigflow.editor.ui.widget.LabeledDrawable;

public final class FileLoadFailedOverlayDrawable extends LabeledDrawable {
    private FileBrowserItem fileItem;

    public FileLoadFailedOverlayDrawable(Drawable gdxDrawable, FileBrowserItem item) {
        super(gdxDrawable);
        this.fileItem = item;
    }

    @Override
    public String getOverlayIconName() {
        return this.fileItem.loadFailed ? "icon-overlay-failed" : null;
    }
}

