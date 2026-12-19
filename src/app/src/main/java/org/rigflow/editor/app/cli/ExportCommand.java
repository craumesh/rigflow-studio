package org.rigflow.editor.app.cli;

import org.rigflow.editor.export.ExportSettings;

public final class ExportCommand {
    public String inputPath;
    public String outputPath;
    public String settingsPath;
    public ExportSettings exportSettings;
    public boolean isClean;
}

