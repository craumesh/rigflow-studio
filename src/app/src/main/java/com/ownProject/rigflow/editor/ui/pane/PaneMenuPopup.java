package com.ownProject.rigflow.editor.ui.pane;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.ui.settings.IconButtonPopupMenu;

public final class PaneMenuPopup extends IconButtonPopupMenu {
    private EditorPane pane;

    public PaneMenuPopup(EditorPane editorPane) {
        super(editorPane.paneMenuButton);
        this.pane = editorPane;
        this.addItem(EditorGlobals.localize("Minimize"), EditorGlobals.localize("Right click"), "paneMenu", new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                editorPane.fireMinimize();
                fadeOutAndHide();
            }
        });
        this.addSeparator();
        this.addItem(EditorGlobals.localize("Close"), EditorGlobals.localize("Double click"), "paneMenu", new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                editorPane.fireClose();
                fadeOutAndHide();
            }
        });
        this.pack();
    }
}

