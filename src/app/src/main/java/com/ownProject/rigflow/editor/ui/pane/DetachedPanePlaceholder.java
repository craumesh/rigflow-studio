package com.ownProject.rigflow.editor.ui.pane;

public final class DetachedPanePlaceholder extends EditorPane {
    private final EditorPane editorPane;
    private final float paneMinWidth;
    private final float paneMinHeight;

    public DetachedPanePlaceholder(EditorPane editorPane) {
        this.editorPane = editorPane;
        this.paneMinWidth = editorPane.getMinPaneWidth();
        this.paneMinHeight = editorPane.getMinPaneHeight();
    }

    @Override
    public void layout() {
    }

    @Override
     float getMinPaneWidth() {
        return this.paneMinWidth;
    }

    @Override
     float getMinPaneHeight() {
        return this.paneMinHeight;
    }

    @Override
    public String toString() {
        return "\"" + this.editorPane + "\"";
    }
}

