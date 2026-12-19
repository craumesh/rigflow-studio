package com.ownProject.rigflow.editor.images;

import com.badlogic.gdx.assets.AssetDescriptor;
import com.badlogic.gdx.assets.AssetErrorListener;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.ui.EditorUi;

public final class ImageLoadErrorHandler implements AssetErrorListener {
    private EditorUi editorUi;

    public ImageLoadErrorHandler(EditorUi ui) {
        this.editorUi = ui;
    }

    @Override
    public void error(AssetDescriptor descriptor, Throwable throwable) {
        boolean shouldPrintStack = true;
        if (descriptor.params instanceof ImageFileLoadParameters) {
            ImageFileItem imageFileItem = ((ImageFileLoadParameters)descriptor.params).imageFileItem;
            imageFileItem.unload();
            imageFileItem.loadFailed = true;
            if (EditorGlobals.hasCause(throwable, OutOfMemoryError.class)) {
                this.editorUi.showStickyToast(EditorGlobals.localize("Some image files could not be loaded (out of memory)."));
                EditorGlobals.logError("Unable to load image, out of memory: " + imageFileItem);
                shouldPrintStack = false;
            }
        }
        if (shouldPrintStack) {
            throwable.printStackTrace(System.out);
        }
        this.editorUi.failedAssets.put(descriptor.fileName, descriptor);
    }
}

