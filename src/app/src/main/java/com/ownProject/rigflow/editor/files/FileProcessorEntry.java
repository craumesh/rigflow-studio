package com.ownProject.rigflow.editor.files;

import java.io.File;

public final class FileProcessorEntry {
    public File inputFile;
    public File outputDir;
    public File outputFile;
    public int depth;

    public String toString() {
        return this.inputFile.toString();
    }
}

