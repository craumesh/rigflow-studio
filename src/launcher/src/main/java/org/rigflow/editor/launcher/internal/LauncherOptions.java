package org.rigflow.editor.launcher.internal;

import org.rigflow.editor.launcher.Launcher;
import java.io.File;
import org.rigflow.editor.launcher.internal.LauncherPlatform;

public final class LauncherOptions {
    public boolean commandLineMode;
    public boolean mcpStdioMode;
    public boolean printVersion;
    private boolean cleanProject;
    public boolean testMode;
    private boolean ignoreUnknownArguments;
    String lookAndFeel;
    public String projectPath;
    private String inputPath;
    private String outputPath;
    String[] arguments;

    public LauncherOptions(String[] arguments) {
        this.arguments = arguments;
        Object unusedItem = null;
        int argumentCount = arguments.length;
        for (int argumentIndex = 0; argumentIndex < argumentCount; ++argumentIndex) {
            boolean handled;
            int separatorIndex;
            String argument = arguments[argumentIndex].trim();
            if (argument.length() == 0 || argument.startsWith("-psn")) continue;
            String argumentText = argument;
            if (argument.length() > 2 && argument.charAt(0) == '-' && argument.charAt(1) != '-') {
                separatorIndex = argument.length();
                for (int characterIndex = 1; characterIndex < separatorIndex; ++characterIndex) {
                    if (this.processFlag("-" + argument.charAt(characterIndex))) continue;
                    this.handleUnknownArgument("Unrecognized command line parameter \"" + argument.charAt(characterIndex) + "\": " + argument);
                }
                continue;
            }
            if (this.processFlag(argument)) continue;
            String value = "";
            separatorIndex = argument.indexOf(61);
            if (separatorIndex != -1) {
                value = argument.substring(separatorIndex + 1).trim();
                if (value.length() > 0 && !(argument = argument.substring(0, separatorIndex).trim()).startsWith("--")) {
                    argument = "--" + argument;
                }
            } else if (argumentIndex < argumentCount - 1) {
                value = arguments[argumentIndex + 1].trim();
                if (value.startsWith("-")) {
                    value = "";
                } else {
                    ++argumentIndex;
                }
            }
            String optionValue = value;
            String optionName = argument;
            LauncherOptions options = this;
            if (!optionName.equals("-r") && !optionName.equals("--import")) {
                handled = false;
            } else {
                if (options.inputPath == null) {
                    options.fail("Missing input project for project import.", true);
                }
                if (!new File(options.inputPath).exists()) {
                    options.fail("Project import input project does not exist:\n" + LauncherPlatform.canonicalPath(options.inputPath), false);
                }
                if (!(new File(options.inputPath).isDirectory() || options.inputPath.endsWith(".rigflow") || options.inputPath.endsWith(".json") || options.inputPath.endsWith(".rfb") || options.inputPath.endsWith(".skel"))) {
                    options.fail("Input path must be a .rigflow, .json, .rfb, or .skel file or a folder for project import:\n" + LauncherPlatform.canonicalPath(options.inputPath), false);
                }
                if (options.outputPath == null) {
                    options.fail("Missing output project for project import.", true);
                }
                if (!options.outputPath.endsWith(".rigflow")) {
                    options.fail("Output path must be a .rigflow file for project import:\n" + LauncherPlatform.canonicalPath(options.outputPath), false);
                }
                options.commandLineMode = true;
                options.clearPendingPaths();
                handled = true;
            }
            if (handled) continue;
            optionName = argument;
            options = this;
            if (!(optionName.equals("-s") || optionName.equals("--scale") || optionName.equals("-i") || optionName.equals("--input") || optionName.equals("-o") || optionName.equals("--output") || optionName.equals("-e") || optionName.equals("--export") || optionName.equals("--laf") || optionName.equals("-j") || optionName.equals("--project") || optionName.equals("-p") || optionName.equals("--pack") || optionName.equals("-c") || optionName.equals("--unpack") || optionName.equals("-n") || optionName.equals("--name") || optionName.equals("--mcp-http") || optionName.equals("--run-tool") || optionName.equals("--tool-args") || optionName.equals("--run-workflow") || optionName.equals("--export-tool-schemas") || optionName.equals("--import-psd") || optionName.equals("--import-svg") || optionName.equals("--export-gltf") || optionName.equals("--export-inochi") || optionName.equals("--save-bundle") || optionName.equals("--load-bundle"))) {
                this.handleUnknownArgument("Unrecognized command line parameter: " + argumentText);
            }
            if (value.length() == 0) {
                this.handleUnknownArgument("Missing value for command line parameter: " + argumentText);
            }
            optionValue = value;
            optionName = argument;
            options = this;
            if (optionName.equals("-s") || optionName.equals("--scale")) {
                try {
                    Float.parseFloat(optionValue);
                }
                catch (Throwable throwable) {
                    options.fail("Invalid import scale: " + optionValue, false);
                }
                continue;
            }
            if (optionName.equals("-i") || optionName.equals("--input")) {
                options.validatePendingPaths();
                if (!new File(optionValue).exists()) {
                    options.fail("Input path does not exist:\n" + LauncherPlatform.canonicalPath(optionValue), false);
                }
                options.inputPath = optionValue;
                continue;
            }
            if (optionName.equals("-o") || optionName.equals("--output")) {
                options.outputPath = optionValue;
                continue;
            }
            if (optionName.equals("-e") || optionName.equals("--export")) {
                if (!new File(optionValue).exists()) {
                    options.fail("Export settings JSON file does not exist:\n" + LauncherPlatform.canonicalPath(optionValue), false);
                }
                if (options.inputPath != null && (!options.inputPath.endsWith(".rigflow") && !options.inputPath.endsWith(".json") && !options.inputPath.endsWith(".rfb") && !options.inputPath.endsWith(".skel") || new File(options.inputPath).isDirectory())) {
                    options.fail("Input path must be a .rigflow, .json, .rfb, or .skel file for export:\n" + LauncherPlatform.canonicalPath(options.inputPath), false);
                }
                options.cleanProject = false;
                options.commandLineMode = true;
                options.clearPendingPaths();
                continue;
            }
            if (optionName.equals("--laf")) {
                options.lookAndFeel = optionValue;
                continue;
            }
            if (optionName.equals("-p") || optionName.equals("--pack")) {
                if (options.inputPath == null) {
                    options.fail("Missing input path for packing.", true);
                }
                if (!new File(options.inputPath).isDirectory()) {
                    options.fail("Input path for packing must be directory:\n" + LauncherPlatform.canonicalPath(options.inputPath), false);
                }
                if (options.outputPath == null) {
                    options.fail("Missing output path for packing.", true);
                }
                if (new File(options.outputPath).exists() && !new File(options.outputPath).isDirectory()) {
                    options.fail("Output path for packing must be directory:\n" + LauncherPlatform.canonicalPath(options.outputPath), false);
                }
                if (optionValue.endsWith(".json")) {
                    if (!new File(optionValue).exists()) {
                        options.fail("Pack settings JSON file does not exist:\n" + LauncherPlatform.canonicalPath(optionValue), false);
                    }
                } else if (optionValue.matches(".*[/?<>\\:*|\"].*")) {
                    options.fail("Invalid texture atlas name: " + optionValue, false);
                }
                options.commandLineMode = true;
                options.clearPendingPaths();
                continue;
            }
            if (optionName.equals("-c") || optionName.equals("--unpack")) {
                if (options.inputPath == null) {
                    options.fail("Missing input path for unpacking.", true);
                }
                if (!new File(options.inputPath).isDirectory()) {
                    options.fail("Input path for unpacking must be directory:\n" + LauncherPlatform.canonicalPath(options.inputPath), false);
                }
                if (options.outputPath == null) {
                    options.fail("Missing output path for unpacking.", true);
                }
                if (new File(options.outputPath).exists() && !new File(options.outputPath).isDirectory()) {
                    options.fail("Output path for unpacking must be directory:\n" + LauncherPlatform.canonicalPath(options.outputPath), false);
                }
                if (!new File(optionValue).exists()) {
                    options.fail("Unpack atlas file does not exist:\n" + LauncherPlatform.canonicalPath(optionValue), false);
                }
                options.commandLineMode = true;
                options.clearPendingPaths();
                continue;
            }
            if (optionName.equals("--import-psd") || optionName.equals("--import-svg") || optionName.equals("--export-gltf") || optionName.equals("--export-inochi") || optionName.equals("--save-bundle") || optionName.equals("--load-bundle") || optionName.equals("--run-tool") || optionName.equals("--run-workflow")) {
                options.commandLineMode = true;
                options.clearPendingPaths();
                continue;
            }
            if (optionName.equals("--mcp-http") || optionName.equals("--tool-args") || optionName.equals("--export-tool-schemas")) {
                options.commandLineMode = true;
                continue;
            }
        }
        this.validatePendingPaths();
    }

    private boolean processFlag(String argument) {
        if (argument.equals("-h") || argument.equals("--help") || argument.equals("help") || argument.equals("/?")) {
            this.printHelp(true);
            Runtime.getRuntime().halt(0);
        } else if (argument.equals("-v") || argument.equals("--version")) {
            this.printVersion = true;
        } else if (argument.equals("--test")) {
            this.testMode = true;
        } else if (!(argument.equals("--check") || argument.equals("--disable-audio") || argument.equals("-k") || argument.equals("--keys") || argument.equals("--extra-clean"))) {
            if (argument.equals("--ignore-unknown-args")) {
                this.ignoreUnknownArguments = true;
            } else if (!argument.equals("--table-lines")) {
                if (argument.equals("-m") || argument.equals("--clean")) {
                    if (this.inputPath == null) {
                        this.fail("Missing input project for clean up.", true);
                    }
                    this.cleanProject = true;
                } else if (argument.equals("--mcp")) {
                    this.mcpStdioMode = true;
                    this.commandLineMode = true;
                } else if (argument.endsWith(".rigflow")) {
                    this.validatePendingPaths();
                    if (!new File(argument).exists()) {
                        this.fail("Project not found:\n" + LauncherPlatform.canonicalPath(argument), false);
                    }
                    this.projectPath = argument;
                } else {
                    return false;
                }
            }
        }
        return true;
    }

    private void validatePendingPaths() {
        if (this.inputPath != null && this.outputPath != null) {
            this.fail("Input and output specified without export, import, or pack.", true);
        }
        if (this.inputPath != null && this.outputPath == null) {
            this.commandLineMode = true;
            if (this.cleanProject) {
                if (!this.inputPath.endsWith(".rigflow")) {
                    this.fail("Input path must be a .rigflow file for clean up:\n" + LauncherPlatform.canonicalPath(this.inputPath), false);
                }
                this.cleanProject = false;
            }
        }
    }

    private void clearPendingPaths() {
        this.inputPath = null;
        this.outputPath = null;
        if (this.cleanProject) {
            this.fail("Clean up may only be used alone or with export.", true);
        }
        this.cleanProject = false;
    }

    private void handleUnknownArgument(String message) {
        if (this.ignoreUnknownArguments) {
            System.out.println("WARNING: " + message);
        } else {
            this.fail(message, true);
        }
    }

    private void fail(String message, boolean showUsage) {
        boolean containsQuotedBackslash = false;
        int argumentCount = this.arguments.length;
        for (int argumentIndex = 0; argumentIndex < argumentCount; ++argumentIndex) {
            if (this.arguments[argumentIndex].indexOf(34) == -1) continue;
            containsQuotedBackslash = true;
            break;
        }
        if (showUsage && !containsQuotedBackslash) {
            this.printHelp(false);
        }
        System.out.println();
        if (containsQuotedBackslash) {
            System.out.println("WARNING: A folder path ending with backslash can unintentionally escape");
            System.out.println("surrounding quotes.");
        }
        System.out.println("ERROR: " + message);
        Runtime.getRuntime().halt(1);
    }

    private void printHelp(boolean includeExamples) {
        System.out.println("Rigflow Launcher 1.0.0");
        System.out.println("RigFlow");
        System.out.println();
        System.out.println("Usage:");
        System.out.println("  Editor: Rigflow [-hkv] [<path>]");
        System.out.println("  Export: Rigflow [-i <path>] [-m] [-o <path>] -e <path>");
        System.out.println("  Import: Rigflow -i <path> [-s <scale>] -o <path> -r [<name>]");
        System.out.println("Clean up: Rigflow -i <path> -m");
        System.out.println("    Pack: Rigflow -i <path> [-j <path>]... -o <path> -p <name>");
        System.out.println("          Rigflow -i <path> [-j <path>]... -o <path> [-n <name>] -p <path>");
        System.out.println("    Info: Rigflow -i <path>");
        System.out.println();
        System.out.println("Editor:");
        System.out.println("-h, --help       Print this help message and exit.");
        System.out.println("-k, --keys       Enable hotkey popups by default.");
        System.out.println("-v, --version    Print version information and exit.");
        System.out.println("project.rigflow    Path to a Rigflow project file to open.");
        System.out.println();
        System.out.println("Export JSON, binary, images, or video:");
        System.out.println("-i, --input   Path to a folder, project, or data file. Overrides export JSON.");
        System.out.println("-m, --clean   Animation clean up is performed before export.");
        System.out.println("-o, --output  Path to write export file(s). Overrides export JSON.");
        System.out.println("-e, --export  Path to export settings JSON file.");
        System.out.println();
        System.out.println("Import JSON, binary, or a project's skeletons into another project:");
        System.out.println("-i, --input   Path to a folder, project, or data file to be imported.");
        System.out.println("-o, --output  Path to project file to import into. Created if nonexistent.");
        System.out.println("-s, --scale   Scale the project being imported.");
        System.out.println("-r, --import  Perform a skeleton import. The skeleton name may be omitted.");
        System.out.println();
        System.out.println("Animation clean up:");
        System.out.println("-i, --input   Path to project file or folder.");
        System.out.println("-m, --clean   Animation clean up is performed and the project is saved.");
        System.out.println();
        System.out.println("Texture atlas packing:");
        System.out.println("-i, --input   Path to folder of images to be packed.");
        System.out.println("-o, --output  Path to write texture atlas and PNG files.");
        System.out.println("-j, --project Path to a project to determine which images are used by meshes.");
        System.out.println("-n, --name    Texture atlas name, the prefix for the atlas and PNG files.");
        System.out.println("-p, --pack    Texture atlas name or path to pack settings JSON file.");
        System.out.println();
        System.out.println("Texture atlas unpacking:");
        System.out.println("-i, --input   Path to folder of atlas images.");
        System.out.println("-o, --output  Path to write unpacked image files.");
        System.out.println("-c, --unpack  Path to texture atlas file.");
        System.out.println();
        System.out.println("Project information:");
        System.out.println("-i, --input   Path to project or data file.");
        System.out.println();
        System.out.println("Headless automation & MCP:");
        System.out.println("--mcp                         Run JSON-RPC 2.0 MCP server on stdin/stdout.");
        System.out.println("--mcp-http <port>             Run loopback-only HTTP/1.1 MCP server.");
        System.out.println("--run-tool <name>             Execute a built-in agent tool once.");
        System.out.println("--tool-args <json>            JSON arguments for --run-tool or --run-workflow.");
        System.out.println("--run-workflow <recipe|path>  Run a built-in recipe or JSON workflow file.");
        System.out.println("--export-tool-schemas <dir>   Export MCP, OpenAI, and Gemini tool schemas.");
        System.out.println("--import-psd <path>           Import PSD/KRA layered artwork headlessly.");
        System.out.println("--import-svg <path>           Import SVG vector geometry headlessly.");
        System.out.println("--export-gltf <path>          Export glTF/GLB asset.");
        System.out.println("--export-inochi <path>        Export Inochi2D .inp/.inx asset.");
        System.out.println("--save-bundle <dir>           Save split JSON .rigflow-proj bundle.");
        System.out.println("--load-bundle <dir>           Load split JSON .rigflow-proj bundle.");
        if (includeExamples) {
            System.out.println();
            System.out.println("Examples:");
            System.out.println("Rigflow --export /path/to/export.json");
            System.out.println("Rigflow --export \"/path/with spaces/to/export.json\"");
            System.out.println("Rigflow --input /path/to/project.rigflow --output /path/to/output/");
            System.out.println("      --export /path/to/export.json");
            System.out.println("Rigflow -i /path/to/project.rigflow -o /path/to/output/ -e /path/to/export.json");
            System.out.println("Rigflow -e /path/to/export1.json -e /path/to/export2.json");
            System.out.println("Rigflow -i /path/to/images/ -o /path/to/output/ --pack /path/to/pack.json");
            System.out.println("Rigflow -i /path/to/images/ -o /path/to/output/ -n name -p /path/to/pack.json");
            System.out.println("Rigflow -i /path/to/project1.rigflow -o /path/to/output/ -e /path/to/export1.json");
            System.out.println("      -i /path/to/project2.rigflow -e /path/to/export2.json -i /path/to/images/");
            System.out.println("      -o /path/to/output/ -p /path/to/pack.json");
            System.out.println("Rigflow -i /path/to/skeleton.json -o /path/to/project.rigflow -r skeletonName");
        }
    }
}

