package org.rigflow.editor.panes;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.Button;
import com.badlogic.gdx.scenes.scene2d.ui.ButtonGroup;
import com.badlogic.gdx.utils.Array;
import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.ui.pane.EditorPane;
import org.rigflow.editor.ui.pane.EditorView;
import org.rigflow.editor.ui.pane.PaneTabButton;
import org.rigflow.editor.ui.pane.ViewRegistry;
import org.rigflow.editor.ui.pane.WorkspaceViewDescriptor;

public class PaneSave {
    int selected;
    boolean minimized;
    boolean closed;
    Array<String> contents = new Array<>();
    float sizeX;
    float sizeY;
    float percent;
    float percentY;

    public PaneSave() {
    }

    public PaneSave(EditorPane editorPane) {
        this.minimized = editorPane.minimized;
        this.sizeX = editorPane.minimizedWidth;
        this.sizeY = editorPane.minimizedHeight;
        this.percent = editorPane.minimizedSplitAmount;
        this.closed = editorPane.locked;
        int tabCount = editorPane.tabs.size;
        for (int j = 0; j < tabCount; ++j) {
            PaneTabButton paneTabButton = editorPane.tabs.get(j);
            if (paneTabButton.isChecked()) {
                this.selected = editorPane.tabs.indexOf(paneTabButton, true);
            }
            this.contents.add(paneTabButton.content.getName());
        }
    }

    public final void applyToPane(EditorPane editorPane) {
        editorPane.minimized = this.minimized;
        editorPane.minimizedWidth = this.sizeX;
        editorPane.minimizedHeight = this.sizeY;
        editorPane.minimizedSplitAmount = this.percent;
        editorPane.locked = this.closed;
        editorPane.tabs.clear();
        ButtonGroup<Button> buttonGroup = editorPane.tabGroup;
        buttonGroup.getButtons().clear();
        buttonGroup.getAllChecked().clear();
        int tabCount = this.contents.size;
        for (int j = 0; j < tabCount; ++j) {
            String tabName = this.contents.get(j);
            WorkspaceViewDescriptor dynamicView = ViewRegistry.findDynamicView(tabName);
            Actor actor = dynamicView != null ? ViewRegistry.dynamicActor(dynamicView) : EditorView.findByName(tabName).actor;
            if (actor == null) {
                throw new RuntimeException("Tab not found: " + tabName);
            }
            editorPane.addTab(new PaneTabButton(tabName, actor));
        }
        if (this.selected < editorPane.tabs.size) {
            editorPane.showTab(editorPane.tabs.get(this.selected));
        }
    }

    public final PaneSave pruneEmpty() {
        return this.contents.notEmpty() ? this : null;
    }

    /** Takes out the tabs of views that do not exist, such as those of a plugin that is not loaded (yet). */
    final void removeMissingViews() {
        for (int j = this.contents.size - 1; j >= 0; --j) {
            if (ViewRegistry.exists(this.contents.get(j))) continue;
            EditorGlobals.logWarning("View not found, its tab is closed: " + this.contents.removeIndex(j));
            if (this.selected > j || this.selected == this.contents.size && j > 0) this.selected--;
        }
    }
}

