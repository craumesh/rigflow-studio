package com.ownProject.rigflow.editor.files;

import com.ownProject.rigflow.editor.viewport.DroppedImageLayoutItem;
import java.util.Comparator;

public final class DropTargetFileComparator implements Comparator {
    public int compare(Object first, Object second) {
        DroppedImageLayoutItem secondItem = (DroppedImageLayoutItem)second;
        DroppedImageLayoutItem droppedImageLayoutItem = (DroppedImageLayoutItem)first;
        float f = droppedImageLayoutItem.height - secondItem.height;
        return f == 0.0f ? 0 : (f < 0.0f ? -1 : 1);
    }
}
