package com.ownProject.rigflow.editor.packer;

import com.ownProject.rigflow.editor.files.FileProcessor;
import com.ownProject.rigflow.editor.files.FileProcessorEntry;

final class DeleteFileProcessor extends FileProcessor {
    @Override
    public void processFile(FileProcessorEntry entry) throws Exception {
        entry.inputFile.delete();
    }
}

