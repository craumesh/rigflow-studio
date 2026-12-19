package com.ownProject.rigflow.editor.welcome;

import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.files.RecentPathType;
import com.ownProject.rigflow.editor.ui.filebrowser.FileBrowser;
import com.ownProject.rigflow.editor.ui.filebrowser.RecentProjectsFileBrowser;
import com.ownProject.rigflow.editor.ui.theme.UiStyleNames;

/** The welcome screen's Recent section: recently opened project files and folders with a filter field. */
public final class WelcomeRecentProjectsPanel extends Table {
    final FileBrowser fileBrowser;

    public WelcomeRecentProjectsPanel() {
        this.fileBrowser = new RecentProjectsFileBrowser(EditorGlobals.localize("Choose .rigflow File"), "Rigflow Project", new String[]{"rigflow"}, RecentPathType.projectFile, null, false, true, null, true, false);
        this.fileBrowser.background(EditorGlobals.skin.getDrawable(UiStyleNames.BG_CARD)).pad(12.0f, 16.0f, 12.0f, 16.0f);
        this.top().left();
        this.add(WelcomeScreen.sectionLabel(EditorGlobals.localize("Recent"))).left().padBottom(8.0f).row();
        this.add(this.fileBrowser).grow();
    }
}
