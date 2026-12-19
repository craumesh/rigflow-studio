package org.rigflow.editor.lib.slf4j;
import org.rigflow.editor.lib.poly2tri.Logger;

public class NopLoggerFactory implements ILoggerFactory {
    public final Logger getLogger(String name) {
        return NopLogger.NOP_LOGGER;
    }
}

