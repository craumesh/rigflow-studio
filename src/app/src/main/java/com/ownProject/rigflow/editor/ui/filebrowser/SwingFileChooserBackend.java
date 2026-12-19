package com.ownProject.rigflow.editor.ui.filebrowser;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.CharArray;
import java.io.File;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import javax.swing.JFileChooser;
import javax.swing.filechooser.FileFilter;

public final class SwingFileChooserBackend implements FileDialogBackend {
    private JFileChooser fileChooser;

    SwingFileChooserBackend() {
    }

    JFileChooser getFileChooser() {
        if (this.fileChooser == null) {
            this.fileChooser = new JFileChooser();
        }
        return this.fileChooser;
    }

    @Override
    public void setPath(String path) {
        if (path == null) {
            path = "";
        }
        File file = new File(path);
        if (file.isDirectory()) {
            this.getFileChooser().setCurrentDirectory(file);
        } else {
            this.getFileChooser().setSelectedFile(file);
        }
    }

    @Override
    public void setTitle(String title) {
        this.getFileChooser().setDialogTitle(title);
    }

    @Override
    public FileHandle showDialog(int dialogMode, boolean directoriesOnly) {
        JFileChooser jFileChooser = this.getFileChooser();
        try {
            jFileChooser.setFileSelectionMode(directoriesOnly ? JFileChooser.DIRECTORIES_ONLY : JFileChooser.FILES_ONLY);
            if (dialogMode == 0) {
                if (jFileChooser.showOpenDialog(null) != JFileChooser.APPROVE_OPTION) {
                    return null;
                }
            } else if (jFileChooser.showSaveDialog(null) != JFileChooser.APPROVE_OPTION) {
                return null;
            }
            File selectedFile = jFileChooser.getSelectedFile();
            if (selectedFile == null) {
                return null;
            }
            return new FileHandle(selectedFile.getAbsolutePath());
        }
        finally {
            this.fileChooser = null;
        }
    }

    @Override
    public void setFilter(String description, String[] extensions) {
        CharArray filterBuilder = new CharArray();
        int count = extensions.length;
        for (int j = 0; j < count; ++j) {
            String extension = extensions[j];
            String part;
            CharArray builder;
            if (filterBuilder.size > 0) {
                part = ";";
                builder = filterBuilder;
                builder.append(part);
            }
            part = extension;
            builder = filterBuilder;
            builder.append(part);
        }
        this.getFileChooser().setFileFilter(new NativeFileExtensionFilter(description, extensions));
    }

    @Override
    public void clearFilters() {
        this.getFileChooser().resetChoosableFileFilters();
    }

    public static final class NativeFileExtensionFilter extends FileFilter {
        private List<String> extensions;
        private String name;
        private String description;

        public NativeFileExtensionFilter(String label, String ... extensionArray) {
            this.extensions = Arrays.asList(extensionArray);
            this.name = label;
            this.description = label + ' ' + '(';
            for (String extension : extensionArray) {
                this.description = this.description + "*." + extension + ';';
            }
            this.description = this.description.substring(0, this.description.length() - 1);
            this.description += ')';
        }

        @Override
        public boolean accept(File file) {
            if (file.isDirectory()) {
                return true;
            }
            if (this.extensions == null) {
                return true;
            }
            if (this.extensions.isEmpty()) {
                return true;
            }
            String text = file.getName().toLowerCase(Locale.ROOT);
            if (text == null) {
                return false;
            }
            for (int j = 0; j < this.extensions.size(); ++j) {
                String extension = this.extensions.get(j);
                if (text.endsWith("." + extension)) {
                    return true;
                }
            }
            return false;
        }

        @Override
        public String getDescription() {
            return this.description;
        }

    }
}
