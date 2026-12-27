# RigFlow Studio `v1.0.0` Architecture Guide

This document describes the architecture, runtime module boundaries, and extension points of **RigFlow Studio v1.0.0**.

---

## 1. High-Level Artifacts

| Artifact | Entry / Facade | Purpose |
| --- | --- | --- |
| `rigflow-launcher.jar` | `Launcher.main` | Bootstrap launcher configuring native access, LWJGL FFM memory backend, splash window, and CLI dispatch |
| `rigflow.jar` | `Editor` (multi-release JAR) | Full desktop studio, headless CLI, 43-tool MCP server, bundled libraries, and platform natives |
| `rigflow-runtime.jar` | `RigFlowRuntimeFacade` | Lightweight embeddable runtime and cross-engine exporter SDK (`./build.sh runtime-sdk`) |

### Allowed JDK Modules (`DIST_MODULES`)
All shipped code stays strictly within these JDK 25 modules (enforced by `jdeps` during `./build.sh dist` and contract tests):

```text
java.base,java.desktop,java.prefs,java.logging,jdk.unsupported,jdk.localedata,jdk.accessibility
```

APIs outside this set (`java.net.http`, `jdk.httpserver`, `javax.xml`, `java.sql`) are intentionally excluded — loopback MCP HTTP runs over raw `java.net.ServerSocket`, and XML/JSON parsing uses self-contained readers.

---

## 2. Core Subsystems

```text
src/app/src/main/java/org/rigflow/
├── editor/
│   ├── agent/          # AgentSession, AgentToolRegistry (43 tools), McpJsonRpcServer,
│   │                   # Loopback HTTP server, WorkflowRecipeRunner, HeadlessRigPreviewRenderer
│   ├── app/cli/        # EditorCommandLine, ExtendedCliCommand, CliBatchRunner
│   ├── autorig/        # AutoRigTemplateEngine (5 templates), DrivenKey rules
│   ├── compositing/    # Masking & layered blending
│   ├── deform/         # WarpDeformer, WarpAnchors (anchor bones, also for older files),
│   │                   # SculptBrushEngine, VertexGlue, SoaDeformBatch
│   ├── export/         # glTF/GLB, Inochi2D, APNG/GIF/PNG/AVI/MOV exporters
│   ├── importer/       # PSD/KRA layered reader, SVG vector parser, skeleton JSON/RFB
│   ├── live/           # LiveStudioPanel, tracking receiver, state machine, stage camera,
│   │                   # AiInferenceProvider & AiInferenceRegistry
│   ├── model/          # Skeleton, bone, slot, skin, attachment, animation models,
│   │                   # BoneWorldMatrix (world matrices of bones)
│   ├── nla/            # MotionStudioPanel, NLA sequencer, curve modifiers, lip-sync
│   ├── physics/        # 2D spring physics chains & FABRIK IK solver
│   ├── pipeline/       # ModernMediaExportBridge (WebP VP8X/ANIM/ANMF/VP8L, tight atlas)
│   ├── plugin/         # RigFlowPlugin SPI & plugin lifecycle manager
│   ├── pose/           # PoseLibraryManager (save, blend, X-mirror)
│   ├── project/io/     # ProjectIO (atomic save), ProjectSidecarStore, SplitBundleIO
│   ├── puppet/         # PuppetRigManager (16 VTuber params, 1D/2D keyforms),
│   │                   # HeadTurnRigBuilder (2.5D head turn from front-view art),
│   │                   # PosedSlot (posed vertices), PoseSnapshot (keeps and restores a pose)
│   ├── ui/             # Obsidian Studio theme, UiMetrics, CommandRegistry, StudioEventBus,
│   │                   # ViewRegistry, docking workspace, dialogs
│   └── viewport/       # StagePostProcessPass, WarpCanvasOverlay, vector gizmos
└── runtime/            # RigFlowRuntimeFacade & CrossEngineRuntimeExporter (Unity/Godot/Web)
```

---

## 3. Key Technical Decisions

### 3.1 Decoupled Model, Event Bus & Registries
- `StudioEventBus` carries immutable Java 25 event records between models, docking panels, timeline views, and live controls.
- `CommandRegistry` unifies built-in menu actions, workspace views, dynamic plugin views, and `Ctrl+K` command palette entries.
- `ViewRegistry` supports dynamic registration and clean unloading of custom dockable panels.

### 3.2 SoA Deformation Kernel (`SoaDeformBatch`)
- Separates interleaved vertex buffers into contiguous Structure-of-Arrays lanes (`restX[]`, `restY[]`, `b0..b3[]`, `w0..w3[]`) for cache-friendly 4-bone Linear Blend Skinning (LBS) and Bilinear/Bicubic `WarpDeformer` batch evaluation.
- Matches scalar reference paths within `< 1e-4` error tolerance.
- `PosedSlot` computes the vertices of a slot in the current pose in one place (bones and weights, then mesh keyforms, then warps) for the headless preview and the GIF, WebP, and Inochi2D exports. `PoseSnapshot` puts the pose being edited back afterwards.

### 3.3 Persistence & Ownership Safety
- **Atomic Saves**: `ProjectIO.saveProject` writes to a temporary file and atomically replaces the target file to prevent truncation on failure.
- **Scoped Sidecars**: `ProjectSidecarStore` tracks sidecar ownership per `Project` instance so saving an unrelated project never leaks another project's deformer, physics, puppet, NLA, or stage state.
- **Split Bundles (`.rigflow-proj`)**: Stores project state in diff-friendly JSON files for version control and automated pipelines.
- **User Data Protection**: `prefs.json`, `recent.json`, `views.json`, and `hotkeys.txt` back up unreadable originals into `backup/` before falling back to defaults.

### 3.4 Plugin & AI Inference SPI
- `RigFlowPlugin` registers custom commands, views, agent tools, and lifecycle hooks with clean rollback/unload isolation so faulty plugins cannot crash healthy extensions.
- While the editor window is up, built-in agent tools run on the main thread, one after another with the user's edits. The tools of plugins run on the thread of the request; they reach the project open in the editor through `EditorGlobals.runOnMainThreadAndWait`. Warps and bindings exist once for all projects, and the editor may take them back while such a tool runs: to change those of its session, a tool calls `ProjectSidecarStore.claimFor(session.project())` and makes the change inside one `runOnMainThreadAndWait`.
- `AiInferenceProvider` / `AiInferenceRegistry` order providers by priority and ship a built-in zero-dependency heuristic lip-sync provider (`builtin.heuristic_lipsync`).

### 3.5 JDK 25 Runtime Features
- **LWJGL FFM Memory Backend**: Configured via `-Dorg.lwjgl.system.memoryBackend=ffm` and `Enable-Native-Access: ALL-UNNAMED` in `rigflow-launcher.jar` manifest (zero `sun.misc.Unsafe` warnings).
- **Compact Object Headers**: Enabled via `-XX:+UseCompactObjectHeaders` in launch scripts and test JVMs.
- **Optional AOT Cache**: `./build.sh train-aot` or `RIGFLOW_BUILD_AOT=1 ./build.sh dist` produces `rigflow.aot` used automatically by launch scripts when present.
- **UTF-8 Everywhere**: Relies on JDK 25's UTF-8 default charset while preserving platform-charset fallback for legacy hotkey files.
