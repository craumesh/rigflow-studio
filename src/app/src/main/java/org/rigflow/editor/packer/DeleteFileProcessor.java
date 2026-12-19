package org.rigflow.editor.packer;

import org.rigflow.editor.files.FileProcessor;
import org.rigflow.editor.files.FileProcessorEntry;

final class DeleteFileProcessor extends FileProcessor {
    @Override
    public void processFile(FileProcessorEntry entry) throws Exception {
        entry.inputFile.delete();
    }
}

