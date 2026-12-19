package org.rigflow.editor.app.cli;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.Array;
import org.rigflow.editor.Prefs;
import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.export.ExportBinary;
import org.rigflow.editor.export.ExportJson;
import org.rigflow.editor.export.ExportSettings;

public final class EditorCommandLine {
    public final String[] args;
    public String projectFile;
    public boolean versionOnly;
    public boolean showKeys;
    public boolean showTableLines;
    public boolean hasCleanCommands;
    private boolean hasInfoCommands;
    public boolean hasExportCommands;
    public boolean hasImportCommands;
    public boolean hasPackCommands;
    public boolean hasUnpackCommands;
    public boolean hasExtendedCommands;
    public boolean headless;
    public boolean disableAudio;
    public boolean extraClean;
    public boolean runTests;
    public final Array<ExportCommand> exportCommands = new Array<>();
    public final Array<ImportCommand> importCommands = new Array<>();
    public final Array<PackCommand> packCommands = new Array<>();
    public final Array<UnpackCommand> unpackCommands = new Array<>();
    public final Array<CleanCommand> cleanCommands = new Array<>();
    public final Array<ProjectInfoCommand> infoCommands = new Array<>();
    public final Array<ExtendedCliCommand> extendedCommands = new Array<>();
    private String inputPath;
    private String outputPath;
    private String packName;
    private String toolArgsJson;
    private ExtendedCliCommand pendingToolArgsTarget;
    private final Array<String> projectPaths = new Array<>();
    private boolean cleanInput;
    private float scale = 1.0f;

    public EditorCommandLine(String[] arguments) {
        this.args = arguments;
        int argCount = arguments.length;
        for (int j = 0; j < argCount; ++j) {
            String arg = arguments[j].trim();
            if (arg.length() > 2 && arg.charAt(0) == '-' && arg.charAt(1) != '-') {
                int length = arg.length();
                for (int k = 1; k < length; ++k) {
                    this.parseFlag("-" + arg.charAt(k));
                }
                continue;
            }
            if (this.parseFlag(arg)) continue;
            int pos = arg.indexOf('=');
            String value;
            if (pos != -1) {
                value = arg.substring(pos + 1).trim();
                arg = arg.substring(0, pos).trim();
            } else if (j == argCount - 1) {
                value = "";
            } else {
                value = arguments[j + 1].trim();
                if (value.startsWith("-")) {
                    value = "";
                } else {
                    ++j;
                }
            }
            if (arg.equals("-r") || arg.equals("--import")) {
                ImportCommand importCommand = new ImportCommand();
                importCommand.inputPath = this.inputPath;
                importCommand.outputPath = this.outputPath;
                importCommand.scale = this.scale;
                importCommand.skeletonName = value;
                this.importCommands.add(importCommand);
                this.hasImportCommands = true;
                this.resetOptions();
                continue;
            }
            if (arg.equals("-s") || arg.equals("--scale")) {
                try {
                    this.scale = Float.parseFloat(value);
                }
                catch (Throwable ignored) {
                    // not a number: keep the default scale
                }
                continue;
            }
            if (arg.equals("-i") || arg.equals("--input")) {
                this.addInputCommand();
                this.inputPath = value;
                continue;
            }
            if (arg.equals("-o") || arg.equals("--output")) {
                this.outputPath = value;
                continue;
            }
            if (arg.equals("-j") || arg.equals("--project")) {
                this.projectPaths.add(value);
                continue;
            }
            if (arg.equals("-n") || arg.equals("--name")) {
                this.packName = value;
                continue;
            }
            if (arg.equals("-e") || arg.equals("--export")) {
                ExportCommand editorCommandLineExportHelper = new ExportCommand();
                editorCommandLineExportHelper.inputPath = this.inputPath;
                editorCommandLineExportHelper.outputPath = this.outputPath;
                editorCommandLineExportHelper.settingsPath = value;
                editorCommandLineExportHelper.isClean = this.cleanInput;
                this.exportCommands.add(editorCommandLineExportHelper);
                this.hasExportCommands = true;
                this.resetOptions();
                continue;
            }
            if (arg.equals("-p") || arg.equals("--pack")) {
                PackCommand packCommand = new PackCommand();
                packCommand.inputPath = this.inputPath;
                packCommand.outputPath = this.outputPath;
                packCommand.projectPaths.addAll(this.projectPaths);
                if (value.endsWith(".pack.json")) {
                    if (this.packName == null) {
                        this.packName = new FileHandle(value.substring(0, value.length() - 10)).name();
                    }
                    packCommand.settingsPath = value;
                } else if (value.endsWith(".json")) {
                    if (this.packName == null) {
                        this.packName = new FileHandle(value).nameWithoutExtension();
                    }
                    packCommand.settingsPath = value;
                } else {
                    if (this.packName == null) {
                        this.packName = value;
                    }
                    packCommand.settingsPath = null;
                }
                packCommand.packName = this.packName;
                this.packCommands.add(packCommand);
                this.hasPackCommands = true;
                this.resetOptions();
                continue;
            }
            if (arg.equals("--import-psd")) {
                this.extendedCommands.add(new ExtendedCliCommand(ExtendedCliCommand.Kind.IMPORT_PSD, value, this.outputPath, null));
                this.hasExtendedCommands = true;
                this.pendingToolArgsTarget = null;
                this.resetOptions();
                continue;
            }
            if (arg.equals("--import-svg")) {
                this.extendedCommands.add(new ExtendedCliCommand(ExtendedCliCommand.Kind.IMPORT_SVG, value, this.outputPath, null));
                this.hasExtendedCommands = true;
                this.pendingToolArgsTarget = null;
                this.resetOptions();
                continue;
            }
            if (arg.equals("--export-gltf")) {
                this.extendedCommands.add(new ExtendedCliCommand(ExtendedCliCommand.Kind.EXPORT_GLTF, this.inputPath, value, null));
                this.hasExtendedCommands = true;
                this.pendingToolArgsTarget = null;
                this.resetOptions();
                continue;
            }
            if (arg.equals("--export-inochi")) {
                this.extendedCommands.add(new ExtendedCliCommand(ExtendedCliCommand.Kind.EXPORT_INOCHI, this.inputPath, value, null));
                this.hasExtendedCommands = true;
                this.pendingToolArgsTarget = null;
                this.resetOptions();
                continue;
            }
            if (arg.equals("--save-bundle")) {
                this.extendedCommands.add(new ExtendedCliCommand(ExtendedCliCommand.Kind.SAVE_BUNDLE, this.inputPath, value, null));
                this.hasExtendedCommands = true;
                this.pendingToolArgsTarget = null;
                this.resetOptions();
                continue;
            }
            if (arg.equals("--load-bundle")) {
                this.extendedCommands.add(new ExtendedCliCommand(ExtendedCliCommand.Kind.LOAD_BUNDLE, value, this.outputPath, null));
                this.hasExtendedCommands = true;
                this.pendingToolArgsTarget = null;
                this.resetOptions();
                continue;
            }
            if (arg.equals("--mcp-http")) {
                this.extendedCommands.add(new ExtendedCliCommand(ExtendedCliCommand.Kind.MCP_HTTP, null, value, null));
                this.hasExtendedCommands = true;
                this.pendingToolArgsTarget = null;
                continue;
            }
            if (arg.equals("--tool-args")) {
                if (this.pendingToolArgsTarget != null && this.extendedCommands.size > 0
                        && this.extendedCommands.peek() == this.pendingToolArgsTarget
                        && this.pendingToolArgsTarget.extraArg == null) {
                    ExtendedCliCommand prev = this.extendedCommands.pop();
                    this.extendedCommands.add(new ExtendedCliCommand(prev.kind, prev.inputPath, prev.targetPath, value));
                    this.pendingToolArgsTarget = null;
                } else {
                    this.toolArgsJson = value;
                }
                continue;
            }
            if (arg.equals("--run-tool")) {
                ExtendedCliCommand cmd = new ExtendedCliCommand(ExtendedCliCommand.Kind.RUN_TOOL, this.inputPath, value, this.toolArgsJson);
                this.extendedCommands.add(cmd);
                this.hasExtendedCommands = true;
                this.pendingToolArgsTarget = (this.toolArgsJson == null) ? cmd : null;
                this.toolArgsJson = null;
                this.resetOptions();
                continue;
            }
            if (arg.equals("--run-workflow")) {
                ExtendedCliCommand cmd = new ExtendedCliCommand(ExtendedCliCommand.Kind.RUN_WORKFLOW, this.inputPath, value, this.toolArgsJson);
                this.extendedCommands.add(cmd);
                this.hasExtendedCommands = true;
                this.pendingToolArgsTarget = (this.toolArgsJson == null) ? cmd : null;
                this.toolArgsJson = null;
                this.resetOptions();
                continue;
            }
            if (arg.equals("--export-tool-schemas")) {
                this.extendedCommands.add(new ExtendedCliCommand(ExtendedCliCommand.Kind.EXPORT_TOOL_SCHEMAS, null, value, null));
                this.hasExtendedCommands = true;
                this.pendingToolArgsTarget = null;
                continue;
            }
            if (!arg.equals("-c") && !arg.equals("--unpack")) continue;
            UnpackCommand unpackCommand = new UnpackCommand();
            unpackCommand.inputPath = this.inputPath;
            unpackCommand.outputPath = this.outputPath;
            unpackCommand.atlasPath = value;
            this.unpackCommands.add(unpackCommand);
            this.hasUnpackCommands = true;
            this.resetOptions();
        }
        this.addInputCommand();
        this.headless = !this.extraClean && (this.hasCleanCommands || this.hasExportCommands || this.hasImportCommands || this.hasPackCommands || this.hasUnpackCommands || this.hasInfoCommands || this.hasExtendedCommands) && this.projectFile == null && !this.versionOnly;
        for (ExportCommand exportCommand : this.exportCommands) {
            FileHandle fileHandle = new FileHandle(exportCommand.settingsPath);
            if (!fileHandle.exists()) {
                EditorGlobals.fatalError("Export settings file not found:\n" + fileHandle.path());
            }
            try {
                ExportSettings exportSettings;
                synchronized (Prefs.lock) {
                    exportSettings = ExportSettings.fromObject(Prefs.json.fromJson((Class)null, fileHandle));
                }
                if (!(exportSettings instanceof ExportSettings)) {
                    EditorGlobals.fatalError("JSON file is not an export settings file:\n" + fileHandle.file().getAbsolutePath());
                }
                exportCommand.exportSettings = exportSettings;
                if (exportCommand.exportSettings == null) {
                    throw new RuntimeException("Invalid export settings file.");
                }
                if (exportCommand.inputPath != null) {
                    exportCommand.exportSettings.project = exportCommand.inputPath;
                }
                if (exportCommand.outputPath != null) {
                    exportCommand.exportSettings.output = exportCommand.outputPath;
                }
                if (exportCommand.exportSettings.output == null || exportCommand.exportSettings.output.trim().isEmpty()) {
                    EditorGlobals.fatalError("Missing output path.");
                }
                if (exportCommand.exportSettings.project == null || exportCommand.exportSettings.project.trim().isEmpty()) {
                    EditorGlobals.fatalError("Missing export project path.");
                }
                if (exportCommand.exportSettings instanceof ExportJson) {
                    if (((ExportJson)exportCommand.exportSettings).packAtlas == null) continue;
                    this.headless = false;
                    continue;
                }
                if (exportCommand.exportSettings instanceof ExportBinary) {
                    if (((ExportBinary)exportCommand.exportSettings).packAtlas == null) continue;
                    this.headless = false;
                    continue;
                }
                this.headless = false;
            }
            catch (Throwable e) {
                EditorGlobals.fatalError("Error reading export settings file:\n" + fileHandle.path(), e);
            }
        }
        if (this.headless) {
            EditorGlobals.logDebug("*** Headless ***");
        }
    }

    private boolean parseFlag(String arg) {
        if (arg.equals("-v") || arg.equals("--version")) {
            this.versionOnly = true;
        } else {
            if (arg.equals("-m") || arg.equals("--clean")) {
                this.cleanInput = true;
            } else if (arg.equals("-k") || arg.equals("--keys")) {
                this.showKeys = true;
            } else if (arg.equals("--disable-audio")) {
                this.disableAudio = true;
            } else if (arg.equals("--table-lines")) {
                this.showTableLines = true;
            } else if (!arg.equals("--check") && !arg.equals("--building")) {
                if (arg.equals("--extra-clean")) {
                    this.extraClean = true;
                } else if (arg.equals("--test")) {
                    this.runTests = true;
                } else if (arg.equals("--mcp")) {
                    this.extendedCommands.add(new ExtendedCliCommand(ExtendedCliCommand.Kind.MCP_STDIO, null, null, null));
                    this.hasExtendedCommands = true;
                } else if (arg.endsWith(".rigflow")) {
                    this.addInputCommand();
                    this.projectFile = arg;
                } else {
                    return false;
                }
            }
        }
        return true;
    }

    private void addInputCommand() {
        if (this.inputPath == null) {
            return;
        }
        if (this.cleanInput) {
            CleanCommand cleanCommand = new CleanCommand();
            cleanCommand.inputPath = this.inputPath;
            this.cleanCommands.add(cleanCommand);
            this.hasCleanCommands = true;
        } else {
            ProjectInfoCommand infoCommand = new ProjectInfoCommand();
            infoCommand.inputPath = this.inputPath;
            this.infoCommands.add(infoCommand);
            this.hasInfoCommands = true;
        }
        this.resetOptions();
    }

    private void resetOptions() {
        this.inputPath = null;
        this.outputPath = null;
        this.projectPaths.clear();
        this.packName = null;
        this.cleanInput = false;
        this.scale = 1.0f;
    }
}

