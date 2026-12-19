package com.ownProject.rigflow.editor.viewport;

import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.Sort;
import com.ownProject.rigflow.editor.files.DropTargetFileComparator;
import java.util.Comparator;

public final class DroppedImageLayout {
    static final Comparator<DroppedImageLayoutItem> comparator = new DropTargetFileComparator();
    static final Sort sort = new Sort();
    final Array<DroppedImageLayoutItem> items = new Array<>();
}

