package com.ownProject.rigflow.editor.app.cli;

/**
 * Extended headless CLI command descriptor supporting headless automation workflows:
 * layered PSD/KRA import, SVG import, glTF/GLB export, Inochi2D export, split project bundles,
 * direct tool invocation, workflow recipes, MCP stdio/HTTP servers, and schema export.
 */
public final class ExtendedCliCommand {
    public enum Kind {
        IMPORT_PSD,
        IMPORT_SVG,
        EXPORT_GLTF,
        EXPORT_INOCHI,
        SAVE_BUNDLE,
        LOAD_BUNDLE,
        MCP_STDIO,
        MCP_HTTP,
        RUN_TOOL,
        RUN_WORKFLOW,
        EXPORT_TOOL_SCHEMAS
    }

    public final Kind kind;
    public final String targetPath;
    public final String inputPath;
    public final String extraArg;

    public ExtendedCliCommand(Kind kind, String inputPath, String targetPath, String extraArg) {
        this.kind = kind;
        this.inputPath = inputPath;
        this.targetPath = targetPath;
        this.extraArg = extraArg;
    }
}
