package org.rigflow.editor.panes;

import com.badlogic.gdx.utils.Array;
import org.rigflow.editor.panes.PaneSave;
import org.rigflow.editor.ui.pane.EditorPane;
import org.rigflow.editor.ui.pane.EditorSplitPane;

public class SplitSave {
    boolean horizontal;
    float percent;
    Array contents = new Array();

    public SplitSave() {
    }

    public SplitSave(EditorSplitPane editorSplitPane) {
        this.percent = editorSplitPane.splitAmount;
        this.horizontal = editorSplitPane.vertical;
        if (editorSplitPane.firstWidget instanceof EditorSplitPane) {
            this.contents.add(new SplitSave((EditorSplitPane)editorSplitPane.firstWidget));
        } else if (editorSplitPane.firstWidget instanceof EditorPane) {
            this.contents.add(new PaneSave((EditorPane)editorSplitPane.firstWidget));
        }
        if (editorSplitPane.secondWidget instanceof EditorSplitPane) {
            this.contents.add(new SplitSave((EditorSplitPane)editorSplitPane.secondWidget));
        } else if (editorSplitPane.secondWidget instanceof EditorPane) {
            this.contents.add(new PaneSave((EditorPane)editorSplitPane.secondWidget));
        }
    }

    public final void applyToSplit(EditorSplitPane editorSplitPane) {
        editorSplitPane.splitAmount = this.percent;
        editorSplitPane.vertical = this.horizontal;
        editorSplitPane.setSecondSplit((EditorSplitPane)null);
        editorSplitPane.setFirstSplit((EditorSplitPane)null);
        Object entry = this.contents.first();
        if (entry instanceof SplitSave) {
            EditorSplitPane widget = new EditorSplitPane();
            ((SplitSave)entry).applyToSplit(widget);
            editorSplitPane.setFirstSplit(widget);
        } else if (entry instanceof PaneSave) {
            EditorPane editorPane = new EditorPane();
            ((PaneSave)entry).applyToPane(editorPane);
            editorSplitPane.setFirstPane(editorPane);
        }
        if (this.contents.size > 1) {
            Object secondContent = this.contents.get(1);
            if (secondContent instanceof SplitSave) {
                EditorSplitPane childSplit = new EditorSplitPane();
                ((SplitSave)secondContent).applyToSplit(childSplit);
                editorSplitPane.setSecondSplit(childSplit);
            } else if (secondContent instanceof PaneSave) {
                EditorPane editorPane = new EditorPane();
                ((PaneSave)secondContent).applyToPane(editorPane);
                editorSplitPane.setSecondPane(editorPane);
            }
        }
    }

    /** Takes out the tabs of views that do not exist. Call {@link #pruneEmpty()} next. */
    public final void removeMissingViews() {
        for (Object entry : this.contents) {
            if (entry instanceof SplitSave split) split.removeMissingViews();
            else if (entry instanceof PaneSave pane) pane.removeMissingViews();
        }
    }

    public final Object pruneEmpty() {
        if (this.contents.isEmpty()) {
            return null;
        }
        Object first = this.contents.first();
        if (first instanceof SplitSave) {
            first = ((SplitSave)first).pruneEmpty();
        } else if (first instanceof PaneSave) {
            first = ((PaneSave)first).pruneEmpty();
        }
        Object second = null;
        if (this.contents.size > 1) {
            second = this.contents.get(1);
            if (second instanceof SplitSave) {
                second = ((SplitSave)second).pruneEmpty();
            } else if (second instanceof PaneSave) {
                second = ((PaneSave)second).pruneEmpty();
            }
        }
        this.contents.clear();
        if (first != null) {
            this.contents.add(first);
        }
        if (second != null) {
            this.contents.add(second);
        }
        if (this.contents.size == 1) {
            return this.contents.first();
        }
        if (this.contents.isEmpty()) {
            return null;
        }
        return this;
    }
}

