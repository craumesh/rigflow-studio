package org.rigflow.editor.model;

import org.rigflow.editor.images.ImageFileItem;

public interface RenamableItem extends NamedItem {
    String getImagePath();

    String getResolvedImagePath();

    void setImagePath(String path);

    void setImageFileItem(ImageFileItem imageFileItem);
}

