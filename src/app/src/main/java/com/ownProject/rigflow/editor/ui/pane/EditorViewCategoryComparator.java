package com.ownProject.rigflow.editor.ui.pane;

import com.ownProject.rigflow.editor.app.EditorGlobals;
import java.util.Comparator;

public final class EditorViewCategoryComparator implements Comparator {

    public int compare(Object first, Object second) {
        EditorView secondView = (EditorView)second;
        EditorView editorView = (EditorView)first;
        int categoryCompare = editorView.hotkeyCategory.compareTo(secondView.hotkeyCategory);
        return categoryCompare != 0 ? categoryCompare : EditorGlobals.localizeName(editorView.itemName).compareTo(EditorGlobals.localizeName(secondView.itemName));
    }
}

