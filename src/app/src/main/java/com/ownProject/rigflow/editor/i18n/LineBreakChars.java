package com.ownProject.rigflow.editor.i18n;

public final class LineBreakChars {
    public static boolean isAsciiOrJoiner(int codePoint) {
        if (codePoint < 127) {
            return true;
        }
        switch (codePoint) {
            case 8212: 
            case 8229: 
            case 8230: 
            case 12339: 
            case 12340: 
            case 12341: 
            case 65285:
                return true;
        }
        return false;
    }
}

