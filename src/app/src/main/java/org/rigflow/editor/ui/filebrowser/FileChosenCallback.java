package org.rigflow.editor.ui.filebrowser;
import com.badlogic.gdx.files.FileHandle;

public interface FileChosenCallback {
    void onFileChosen(FileHandle file);
}

