package com.ownProject.rigflow.editor.images;

import com.ownProject.rigflow.editor.files.FileProcessor;
import com.ownProject.rigflow.editor.files.FileProcessorEntry;

final class ImageDeleteFileProcessor extends FileProcessor {

    @Override
    public void processFile(FileProcessorEntry entry) throws Exception {
        entry.inputFile.delete();
    }
}

