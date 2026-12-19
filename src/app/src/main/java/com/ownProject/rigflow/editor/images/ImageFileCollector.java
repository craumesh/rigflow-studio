package com.ownProject.rigflow.editor.images;

import com.ownProject.rigflow.editor.files.FileProcessor;
import com.ownProject.rigflow.editor.files.FileProcessorEntry;
import java.io.File;
import java.util.ArrayList;

final class ImageFileCollector extends FileProcessor {
    private ArrayList<File> files;

    ImageFileCollector(ArrayList<File> fileList) {
        this.files = fileList;
    }

    @Override
    public void processFile(FileProcessorEntry entry) throws Exception {
        this.files.add(entry.inputFile);
    }
}

