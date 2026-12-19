package org.rigflow.editor.lib.slf4j;

import org.rigflow.editor.lib.poly2tri.Logger;
import java.io.Serializable;

abstract class NamedLoggerBase implements Logger, Serializable {
    private String loggerName;

    public String getName() {
        return this.loggerName;
    }
}

