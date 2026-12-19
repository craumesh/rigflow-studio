package com.ownProject.rigflow.editor.lib.slf4j;
import com.ownProject.rigflow.editor.lib.poly2tri.Logger;

public interface ILoggerFactory {
    Logger getLogger(String name);
}

