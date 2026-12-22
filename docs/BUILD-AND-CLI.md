# RigFlow Studio `v1.0.0` Build, Packaging & CLI Reference

`build.sh` is a pure-JDK (`javac` + `jar` + `jdeps` + `jlink`) build and verification script with no Gradle/Maven dependency.

---

## 1. JDK Detection & Environment Variables

`build.sh` detects JDK 25 automatically from `JAVA_HOME` or `PATH`. Override explicitly if multiple JDKs are installed:

```bash
export JAVAC="/path/to/jdk-25/bin/javac"
export JAR="/path/to/jdk-25/bin/jar"
```

| Environment Variable | Purpose |
| --- | --- |
| `JAVAC`, `JAR` | Explicit JDK 25 `javac` / `jar` binaries (`java`, `jdeps`, `jlink` are resolved next to `JAVAC`) |
| `JAVA_RELEASE` | `--release` target (default: `25`) |
| `RIGFLOW_BUILD_AOT` | Set to `1` during `dist` / `dist-unix` to generate optional `rigflow.aot` |
| `TEST_JAVA` | Override JVM used to run tests |
| `TEST_FILTER` | Comma-separated substring filter for `test`, `test-only`, `gui-test`, `smoke` |
| `GUI_LANGUAGE`, `GUI_COUNTRY` | Locale used for GUI tests (default: `en` / `US`) |
| `RIGFLOW_CAPTURE_GOLDENS` | Output folder to recapture golden fixture files instead of comparing |
| `RIGFLOW_PERF_OUT` | Output file to enable manual `PerfBaselineGuiTest` measurements |

---

## 2. Build Targets (`./build.sh <target>`)

| Target | Output / Behavior |
| --- | --- |
| `all` (default) | Builds `build/libs/rigflow-launcher.jar`, `build/libs/rigflow.jar`, and copies `fonts/` |
| `app` | Builds `build/libs/rigflow.jar` (bundles `libs/` classes, multi-release entries, and natives) |
| `launcher` | Builds `build/libs/rigflow-launcher.jar` |
| `runtime-sdk` | Builds embeddable `build/libs/rigflow-runtime.jar` (`RigFlowRuntimeFacade` + runtime/exporters) |
| `dist` | Runs `jdeps` module verification, builds Windows `jlink` bundle at `build/dist/RigFlow` (`RigFlow.bat`, `RigFlow-console.bat`) |
| `dist-unix` | Builds Linux/macOS `jlink` bundle at `build/dist/RigFlow-unix` (`RigFlow.sh`, `RigFlow-headless.sh`) |
| `train-aot` | Generates optional JDK 25 AOT cache at `build/libs/rigflow.aot` |
| `test` | Builds `app` and executes unit tests via `TestRunner` |
| `test-only` | Executes unit tests without rebuilding `app` |
| `gui-test` | Executes `*GuiTest` classes against hidden OpenGL windows |
| `smoke` | Builds launcher + app and runs `*SmokeTest` classes via `java -jar` child processes |
| `dist-smoke` | Builds `dist` and runs `*SmokeTest` classes against the packaged runtime |
| `regress` | Parallel regression harness comparing results against `src/app/src/test/resources/regression/baseline.txt` |

---

## 3. Regression Harness (`./build.sh regress`)

`Regress` is compiled standalone against the JDK alone to validate CLI options before building.

```bash
./build.sh regress                                     # Full suite (unit, gui, smoke, dist)
./build.sh regress --kind unit,smoke,dist --no-screen  # Headless CI suite
./build.sh regress --kind gui --no-screen --jobs 2     # Parallel GUI suite without native windows
./build.sh regress --class .ProjectRoundTripTest       # Exact simple-name match
./build.sh regress --units-from build/regression/<id>  # Replay exact units from a previous run
```

| Selector | Description |
| --- | --- |
| `--kind unit,gui,smoke,dist` | Test categories to run (default: all four) |
| `--class A,B` | Substring match on full class name (prefix `.` matches start of simple class name) |
| `--no-screen` | Excludes tests listed in `src/app/src/test/resources/regression/screen-tests.txt` |
| `--units-from <dir\|file>` | Replays units from an earlier `units.txt` (cannot combine with other selectors) |
| `--jobs N` | Number of parallel GUI JVMs (default: `6`) |
| `--no-build` | Skips launcher/app/dist build before running tests |

Results are written to `build/regression/<run-id>/` (`summary.txt`, `summary.json`, `units.txt`, per-unit logs) and `build/regression/latest.json`. Only the 5 most recent runs are retained.

Exit codes: `0` = no new failures or skips, `1` = new failure/skip detected, `2` = usage error.

---

## 4. Headless CLI Reference

Invoke via `java -XX:+UseCompactObjectHeaders -jar rigflow-launcher.jar <flags>`, `RigFlow-console.bat`, or `RigFlow-headless.sh`:

| Flag | Description |
| --- | --- |
| `--help` / `--version` | Show CLI usage or version string |
| `--input <project>` / `--output <path>` / `--export <settings.json>` | Export skeleton data, PNG frames, video, or packed atlas |
| `--import-psd <file>` | Import PSD/KRA layered artwork headlessly |
| `--import-svg <file>` | Import SVG vector geometry headlessly |
| `--export-gltf <file>` | Export `.gltf` / `.glb` |
| `--export-inochi <file>` | Export Inochi2D `.inp` / `.inx` |
| `--save-bundle <dir>` / `--load-bundle <dir>` | Save or load `.rigflow-proj` split JSON bundle |
| `--mcp` | Run stdio MCP JSON-RPC 2.0 server |
| `--mcp-http <port>` | Run loopback-only (`127.0.0.1`) HTTP MCP server |
| `--run-tool <name> --tool-args '<json>'` | Invoke one of the 43 agent tools directly |
| `--run-workflow <recipe>` | Run a built-in recipe or JSON workflow file |
| `--export-tool-schemas <dir>` | Export MCP, OpenAI, and Gemini tool schemas |

---

## 5. Continuous Integration

`.github/workflows/windows-regress.yml` runs on `push` and `pull_request` to `main` (and manual `workflow_dispatch`) on `windows-latest` with Temurin JDK 25 and Mesa3D software OpenGL (`llvmpipe`):

1. Builds `launcher`, `app`, and `dist` (`./build.sh dist`) with `jdeps` module verification.
2. Probes OpenGL context creation on both JDK 25 and the packaged `jlink` runtime.
3. Runs headless `unit,smoke,dist` regression tests.
4. Runs screen smoke tests (`LauncherSmokeTest`, `CliImageExportSmokeTest`, `DistSmokeTest`).
5. Runs parallel GUI tests and `NativeFileDialogGuiTest`, uploading `build/regression/` and `build/logs/` artifacts.
