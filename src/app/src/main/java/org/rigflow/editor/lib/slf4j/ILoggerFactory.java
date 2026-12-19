package org.rigflow.editor.lib.slf4j;
import org.rigflow.editor.lib.poly2tri.Logger;

public interface ILoggerFactory {
    Logger getLogger(String name);
}

