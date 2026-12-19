package com.ownProject.rigflow.editor.files;

import java.io.File;
import java.util.Comparator;

public final class FilePathLengthComparator implements Comparator<File> {

    @Override
    public int compare(File first, File second) {
        return first.toString().length() - second.toString().length();
    }
}

