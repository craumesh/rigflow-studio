package com.ownProject.rigflow.editor.ui.filebrowser;

import com.badlogic.gdx.files.FileHandle;
import com.ownProject.rigflow.editor.files.RecentPathType;
import com.ownProject.rigflow.editor.ui.dialog.NativeFileDialogOverlay;
import com.ownProject.rigflow.editor.utils.RecentPath;
import com.ownProject.rigflow.editor.utils.RecentPaths;
import net.tomahawk.XFileDialog;

final class AddFavoriteFolderNativeDialog extends NativeFileDialogOverlay {
    private String initialPath;
    final FileBrowser browser;

    AddFavoriteFolderNativeDialog(FileBrowser fileBrowser, String title, String filterDescription, String[] filterExtensions, String startPath) {
        super(title, filterDescription, filterExtensions);
        this.browser = fileBrowser;
        this.initialPath = startPath;
    }

    @Override
    protected void showFileDialog(XFileDialog xFileDialog) {
        xFileDialog.setInitialPath(this.initialPath == null ? "" : this.initialPath);
        xFileDialog.showLater(true, false, new FileChosenCallback() {
            @Override
            public void onFileChosen(FileHandle fileHandle) {
                FileHandle file = fileHandle;
                if (file == null || !file.exists()) {
                    return;
                }
                if (!file.isDirectory()) {
                    file = file.parent();
                }
                String absolutePath = file.file().getAbsolutePath();
                RecentPath recentPath = RecentPaths.addRecentPath(RecentPathType.dirs, true, absolutePath, browser.moveToTop);
                if (recentPath != null) {
                    RecentPaths.setFavorite(recentPath.path, true);
                }
                browser.rebuildEntries();
            }
        });
    }
}

