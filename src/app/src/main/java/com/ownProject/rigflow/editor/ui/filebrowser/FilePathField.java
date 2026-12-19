package com.ownProject.rigflow.editor.ui.filebrowser;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.scenes.scene2d.ui.ImageButton;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.export.ui.FilePathFieldChangeListener;
import com.ownProject.rigflow.editor.export.ui.FilePathFieldFocusListener;
import com.ownProject.rigflow.editor.format.RfbFormat;
import com.ownProject.rigflow.editor.ui.widget.EditorTextField;
import java.io.File;

public class FilePathField extends Table {
    private final boolean isFolder;
    public String extension;
    private final Array<String> knownExtensions = new Array<>();
    public final Array<String> extraExtensions = new Array<>();
    public final EditorTextField textField = new EditorTextField("", "roundLeft");
    public final ImageButton favoriteCheckedButton = EditorGlobals.createImageButton("favorite-checked", "center");
    public final ImageButton browseButton = EditorGlobals.createImageButton("browse", "right");

    public FilePathField(boolean isFolder, String extension) {
        this.isFolder = isFolder;
        this.extension = extension;
        this.add(this.textField).padRight(-1.0f).growX();
        this.add(this.favoriteCheckedButton).padRight(-1.0f).size(EditorGlobals.iconButtonWidth, EditorGlobals.buttonHeight);
        this.add(this.browseButton).size(EditorGlobals.iconButtonWidth, EditorGlobals.buttonHeight);
        this.addListener(new FilePathFieldChangeListener(this, isFolder));
        this.textField.addListener(new FilePathFieldFocusListener(this));
    }

    public final String normalizePath(String path) {
        if (path.length() == 0) {
            return path;
        }
        path = path.trim();
        if (!this.isFolder) {
            this.knownExtensions.clear();
            this.knownExtensions.add(".json");
            this.knownExtensions.add(".json.txt");
            this.knownExtensions.add(RfbFormat.EXTENSION);
            this.knownExtensions.add(".skel");
            this.knownExtensions.add(".skel.bytes");
            this.knownExtensions.add(".gif");
            this.knownExtensions.add(".png");
            this.knownExtensions.add(".psd");
            this.knownExtensions.add(".jpg");
            this.knownExtensions.add(".jpeg");
            this.knownExtensions.add(".avi");
            this.knownExtensions.add(".mov");
            this.knownExtensions.removeValue(this.extension, false);
            for (String knownExtension : this.knownExtensions) {
                if (!path.endsWith(knownExtension)) continue;
                path = path.substring(0, path.length() - knownExtension.length());
            }
            for (String extraExtension : this.extraExtensions) {
                if (!path.endsWith(extraExtension)) continue;
                path = path.substring(0, path.length() - extraExtension.length());
            }
        }
        if (!EditorGlobals.editor.headlessFlag && !EditorGlobals.isAbsolutePath(path) && EditorGlobals.editor.project.filePath != null) {
            path = new FileHandle(new File(EditorGlobals.editor.project.filePath).getAbsolutePath()).parent().child(path).file().getAbsolutePath();
        }
        FileHandle file = new FileHandle(path);
        boolean isDirectory = file.isDirectory();
        if (!(this.isFolder || !isDirectory && file.exists())) {
            if (path.endsWith("\\") || path.endsWith("/") || isDirectory) {
                String separator = path.contains("\\") ? "\\" : "/";
                if (path.endsWith("\\") || path.endsWith("/")) {
                    path = path.substring(0, path.length() - 1);
                }
                String fileName = this.getDefaultFileName();
                if (fileName == null) {
                    fileName = file.name();
                }
                path = path + separator + fileName;
            }
            if (this.extension != null && !path.endsWith(this.extension)) {
                if (path.endsWith(".")) {
                    path = path.substring(0, path.length() - 1);
                }
                path += this.extension;
            }
        }
        path = path.trim();
        for (String suffix : this.extraExtensions) {
            if (!path.endsWith(suffix)) continue;
            path = path.substring(0, path.length() - suffix.length());
        }
        return path;
    }

    public String getDefaultFileName() {
        return null;
    }

    public final void setPath(String path) {
        this.textField.setText(path);
    }

    public final String getPath() {
        String path = this.textField.getText();
        if (this.extension != null && !path.endsWith(this.extension) && !path.isEmpty()) {
            String ext = this.extension;
            if (path.endsWith(".")) {
                ext.substring(1);
            }
            path += this.extension;
        }
        return path;
    }
}

