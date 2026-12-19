package com.ownProject.rigflow.editor.ui.filebrowser;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.CharArray;
import java.awt.FileDialog;
import java.awt.Frame;
import java.io.File;

public final class AwtFileDialogBackend implements FileDialogBackend {
    private FileDialog fileDialog = new FileDialog((Frame)null);

    @Override
    public void setPath(String path) {
        if (path == null) {
            path = "";
        }
        File file = new File(path);
        if (file.isDirectory()) {
            this.fileDialog.setDirectory(path);
        } else {
            this.fileDialog.setDirectory(file.getParent());
            this.fileDialog.setFile(file.getName());
        }
    }

    @Override
    public void setTitle(String title) {
        this.fileDialog.setTitle(title);
    }

    @Override
    public FileHandle showDialog(int dialogMode, boolean directoriesOnly) {
        System.setProperty("apple.awt.fileDialogForDirectories", directoriesOnly ? "true" : "false");
        this.fileDialog.setMode(dialogMode);
        this.fileDialog.setVisible(true);
        String fileName = this.fileDialog.getFile();
        String directory = this.fileDialog.getDirectory();
        if (fileName == null || directory == null) {
            return null;
        }
        return new FileHandle(new File(directory, fileName).getAbsolutePath());
    }

    @Override
    public void setFilter(String description, String[] extensions) {
        CharArray pattern = new CharArray();
        for (String extension : extensions) {
            String part;
            CharSequence builder;
            if (pattern.size > 0) {
                part = ";";
                builder = pattern;
                ((CharArray)builder).append(part);
            }
            part = extension;
            builder = pattern;
            ((CharArray)builder).append(part);
        }
        this.fileDialog.setFile(pattern.toString());
    }

    @Override
    public void clearFilters() {
        this.fileDialog.setFile("");
    }
}

