package com.ownProject.rigflow.editor.panes;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.Button;
import com.badlogic.gdx.scenes.scene2d.ui.ButtonGroup;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.ui.pane.EditorPane;
import com.ownProject.rigflow.editor.ui.pane.EditorView;
import com.ownProject.rigflow.editor.ui.pane.PaneTabButton;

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
            Actor actor = EditorView.findByName(tabName).actor;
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
}

