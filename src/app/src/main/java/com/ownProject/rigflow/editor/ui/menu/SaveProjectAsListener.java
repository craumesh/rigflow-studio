package com.ownProject.rigflow.editor.ui.menu;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.ownProject.rigflow.editor.app.EditorGlobals;

final class SaveProjectAsListener extends ChangeListener {
    final MainMenu mainMenu;

    SaveProjectAsListener(MainMenu mainMenu) {
        this.mainMenu = mainMenu;
    }

    @Override
    public void changed(ChangeEvent changeEvent, Actor actor) {
        this.mainMenu.hideMenu();
        EditorGlobals.ui.welcomeScreen.hideWelcome(false, null);
        EditorGlobals.editor.cancelMode();
        // The Save As dialog owns the task to run after saving from here on, so a cancel anywhere on the way
        // (the version warning, the dialog, the native dialog) drops it instead of leaving it for a later save.
        Runnable afterSaveTask = this.mainMenu.afterSaveTask;
        this.mainMenu.afterSaveTask = null;
        EditorGlobals.ui.confirmNewerVersionSave(new ShowSaveProjectAsDialogTask(this, afterSaveTask));
    }
}

