package org.rigflow.editor.images;

import org.rigflow.editor.files.FileProcessor;
import org.rigflow.editor.files.FileProcessorEntry;

final class ImageDeleteFileProcessor extends FileProcessor {

    @Override
    public void processFile(FileProcessorEntry entry) throws Exception {
        entry.inputFile.delete();
    }
}

