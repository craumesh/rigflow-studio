package com.ownProject.rigflow.editor.lib.slf4j;
import com.ownProject.rigflow.editor.lib.poly2tri.Logger;

public abstract class MarkerIgnoringBase extends NamedLoggerBase implements Logger {
    public String toString() {
        return this.getClass().getName() + "(" + this.getName() + ")";
    }
}

