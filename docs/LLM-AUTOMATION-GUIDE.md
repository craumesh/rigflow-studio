# RigFlow Studio `v1.0.0` LLM & MCP Automation Guide / 자동화 가이드

RigFlow Studio includes a built-in headless automation engine with **43 structured agent tools**, a **JSON-RPC 2.0 MCP server** (stdio and loopback-only HTTP/1.1), a **declarative workflow recipe runner**, a **pure Java2D rich preview renderer**, **native animated WebP (`webp_anim`, VP8X/ANIM/ANMF/VP8L)** export, **cross-engine runtime exporters** (`unity`, `godot`, `web`), and a **pluggable AI inference SPI**.

RigFlow Studio는 GUI 창이나 OpenGL 컨텍스트 없이도 LLM이 2D/2.5D 리깅 전체 공정을 자동 실행하고 PNG 미리보기로 결과를 검증할 수 있도록 **43개 에이전트 도구**, **JSON-RPC 2.0 MCP 서버**, **워크플로 레시피 러너**, **Java2D 미리보기 렌더러**, **애니메이션 WebP(`webp_anim`)**, **Unity/Godot/Web 런타임 내보내기**, **AI 추론 SPI**를 내장합니다.

---

## 1. CLI Modes / CLI 실행 모드

| Flag | Description |
| --- | --- |
| `--mcp` | Run the MCP JSON-RPC 2.0 server over `stdin`/`stdout`. |
| `--mcp-http <port>` | Start the loopback-only (`127.0.0.1`) HTTP/1.1 MCP endpoint (`/health`, `/mcp`). Disabled unless explicitly launched. |
| `--run-tool <name> --tool-args '<json>'` | Execute a single tool once in headless mode and print its JSON result. |
| `--run-workflow <recipe>` | Execute a built-in recipe (`psd_to_vtuber_inp`, `psd_to_game_glb`, `audio_to_lipsync_puppet`) or a JSON recipe file path. |
| `--export-tool-schemas <dir>` | Export MCP, OpenAI, Gemini, and MCP client config JSON schema bundles to `<dir>`. |

Additional CLI flags: `--import-psd`, `--import-svg`, `--export-gltf`, `--export-inochi`, `--save-bundle`, `--load-bundle`.

On Linux/macOS, `./build.sh dist-unix` outputs both `RigFlow.sh` (GUI when matching OS natives exist under `libs/lwjgl-linux` or `libs/lwjgl-macos`) and `RigFlow-headless.sh` (`-Djava.awt.headless=true` for immediate headless CLI and MCP execution).

```bash
# Export schemas for MCP / OpenAI / Gemini clients
java -XX:+UseCompactObjectHeaders -jar rigflow-launcher.jar --export-tool-schemas ./schemas

# Run a single tool
java -XX:+UseCompactObjectHeaders -jar rigflow-launcher.jar \
  --run-tool project.create --tool-args '{"name":"VtuberHero","fps":60}'

# Run a built-in workflow recipe
java -XX:+UseCompactObjectHeaders -jar rigflow-launcher.jar \
  --run-workflow psd_to_vtuber_inp

# Headless execution on Linux/macOS bundle
./RigFlow-headless.sh --mcp
```

---

## 2. MCP Client Configuration / MCP 클라이언트 설정

### Stdio (`mcpServers`)

```json
{
  "mcpServers": {
    "rigflow-studio": {
      "command": "java",
      "args": [
        "-XX:+UseCompactObjectHeaders",
        "-jar",
        "/path/to/rigflow-launcher.jar",
        "--mcp"
      ]
    }
  }
}
```

### Loopback HTTP (`127.0.0.1` only)

```bash
java -XX:+UseCompactObjectHeaders -jar /path/to/rigflow-launcher.jar --mcp-http 8765
```

- Health check: `GET http://127.0.0.1:8765/health`
- JSON-RPC 2.0 endpoint: `POST http://127.0.0.1:8765/mcp`
- The server that the editor window starts (*Start MCP*) runs each built-in tool on the editor's main thread: calls and edits take turns, and the window waits for a long call such as an animated WebP export.

> **Security / 보안**: `AgentSession` enforces workspace sandboxing and rejects path traversal (`..`). Loopback HTTP MCP stays stopped by default in the desktop UI. All executions are recorded in the runtime session Audit Log.

---

## 3. Complete Tool Reference (43 Tools) / 전체 43개 도구 목록

### Project, Session & Visual Verification (7)
| Tool | Read-only | Purpose |
| --- | :---: | --- |
| `project.create` | No | Create a new empty RigFlow Studio project and default skeleton. |
| `project.open` | No | Open a `.rigflow` project file or `.rigflow-proj` split JSON bundle. |
| `project.save` | Yes | Save the active project. A `path` that ends in `.rigflow`, or `format` `rigflow`, makes a project file with its sidecar; any other name makes a `.rigflow-proj` bundle. Without `path` the file is `project.rigflow` in the workspace (`project.rigflow-proj` with `format` `bundle`), and an earlier one is replaced. When the project has no warps, parameters, or other sidecar data, a sidecar file that is there is renamed to `.sidecar.json.bak`, replacing an earlier one. A bundle does not keep attachments (pictures and meshes); `warnings` says how many are left out. |
| `project.inspect` | Yes | Inspect active project state, skeletons, bones, slots, animations, and sidecars. |
| `project.undo` | No | Undo the last sidecar/session mutation. |
| `project.redo` | No | Redo a previously undone sidecar/session mutation. |
| `render.preview_snapshot` | Yes | Render a headless Java2D PNG snapshot (`imagesDir`, `showWarpGrid`, `showWeights`, `backgroundMode`: `NORMAL`/`TRANSPARENT_ALPHA`/`CHROMA_GREEN`/`CHROMA_MAGENTA`). |

### Import & Asset Pipeline (4)
| Tool | Read-only | Purpose |
| --- | :---: | --- |
| `import.psd_or_kra` | No | Import layered PSD or Krita KRA artwork into PNG assets, grouped bones, slots, and clipping masks. |
| `import.svg` | No | Parse an SVG vector file into triangulated mesh attachments. |
| `import.image_attachment` | No | Attach a PNG/image path as a region attachment on a slot. What the slot has stays, and the new picture goes in its place; a second attachment with the same name gets a number (`attachment` in the result). `imagePath` is relative to the workspace or to the images folder of the skeleton. The editor finds only pictures in the images folder; `warnings` names one that is not there. |
| `assets.relink_missing` | No | Scan a directory and automatically relink moved or renamed image attachments. |

### Mesh, Auto-Rig, Weights, Deformers & Physics (13)
| Tool | Read-only | Purpose |
| --- | :---: | --- |
| `mesh.generate_smart_mesh` | No | Convert a PNG/slot image into a Delaunay-triangulated smart mesh using alpha boundary tracing. The mesh is added to the slot like the picture of `import.image_attachment` and gets the size of the picture it replaces. |
| `rig.apply_template` | No | Apply a parametric rig template (`HUMANOID_GAME_2D`, `VTUBER_BUST_25D`, `VTUBER_FULL_BODY`, `CHIBI_SPRITE`, `QUADRUPED`) with KO/EN slot auto-binding. Slots attach to bones with the art kept in place; `VTUBER_BUST_25D` fits its bones to the face art when there is any, instead of using `height`. |
| `bone.upsert` | No | Create or update a bone transform and parent link. |
| `bone.delete` | No | Delete a named non-root bone from the active skeleton. |
| `slot.upsert` | No | Create or update a slot binding and visibility. |
| `ik.create_fabrik` | No | Create a 3+ bone FABRIK IK constraint targeting a bone chain. |
| `weights.auto_bind` | No | Bind automatic top-4 normalized bone weights to a slot mesh via capsule distance heat diffusion. |
| `weights.edit` | No | Prune mesh vertex influences to `maxBonesPerVertex` (default 4) or mirror weights across X. |
| `deform.create_warp` | No | Create an `M x N` Free-Form Warp Deformer lattice over target slots. |
| `deform.sculpt_and_glue` | No | Apply a `SculptBrushEngine` stroke (`GRAB`/`INFLATE`/`PINCH`/`SMOOTH`, `dx`/`dy`, `falloff`, `symmetryX`) and optional `glueTargetSlot` VertexGlue seam stitching. |
| `driven_key.upsert` | No | Register a curve-driven key rule mapping a source bone/parameter to a target bone property. |
| `physics.add_spring_chain` | No | Attach a 2D spring physics preset (`HAIR_SILKY`, `HAIR_BOUNCY`, `RIBBON_CAPE`, `SOFT_JIGGLE`, `TAIL_HEAVY`, `EARS_SPRINGY`) to bones. |
| `physics.bake_to_animation` | No | Bake active spring physics simulation into simplified animation keyframes. |

### VTuber / 2.5D Puppet & Tracking (5)
| Tool | Read-only | Purpose |
| --- | :---: | --- |
| `puppet.init_vtuber_params` | No | Initialize the 16 standard VTuber/2.5D puppet parameters. |
| `puppet.bind_keyforms` | No | Create a 1D parameter binding with min/mid/max keyform poses and synthesize corners if 2D. |
| `puppet.build_head_turn` | No | Turn front-view head art into a 2.5D head: one warp deformer per part, with 5x5 keyforms on `ParamAngleX/Y` and a tilt of the head bone on `ParamAngleZ`. Mesh weights tie the top of the neck to the head bone; a neck with weights of its own keeps them. Parts are found by slot/folder names (KO/EN) and position; guesses are listed in `warnings`. Args: `maxVisualDeg` (default 30, 1-45), `depth` (default 1, 0-1.5), `perspective` (default 0.12, 0-0.5), `roles` (slot name to `face`/`nose`/`mouth`/`eye`/`brow`/`ear`/`hair_front`/`hair_side`/`hair_back`/`neck`/`ornament`/`none`). Returns `headBone`, `headBoneCreated`, `slotsMoved`, `meshesMade`, `parts`. Setup mode only; calling it again rebuilds the rig. The head turn is not yet included in JSON, binary, Inochi2D or glTF exports: they show the front view. `project.undo` takes back the warps and keyforms, not the bones and meshes made for them. |
| `puppet.set_params_and_expression` | No | Set puppet parameter value(s) and optionally evaluate onto the active skeleton. |
| `tracking.simulate_input` | No | Inject a simulated MediaPipe/ARKit JSON tracking frame into `LiveStudioPanel.receiver()`. |

### Animation, NLA, Lip-Sync, State Machine & Stage (9)
| Tool | Read-only | Purpose |
| --- | :---: | --- |
| `animation.upsert` | No | Create or retrieve a named animation on the active skeleton. |
| `animation.set_keyframes` | No | Write rotate or translate keyframes onto an animation timeline. |
| `animation.simplify_curves` | No | Simplify real project animation timelines (`animation`) or caller-provided `times`/`values` arrays via RDP `epsilon`. |
| `pose.save_or_apply` | No | Save, blend-apply (`action:"apply"`, `blend`, `relative`), or mirror-apply (`action:"mirror_apply"`, `mirrorX`) bone poses via `PoseLibraryManager`. |
| `nla.configure_sequence` | No | Add an NLA track and clip into `MotionStudioPanel.sequencer()`. |
| `curve.add_modifier` | No | Attach a procedural curve modifier (`SINE_WAVE`, `NOISE`, `SPRING_OVERSHOOT`, `CYCLE`). |
| `lipsync.import_or_analyze` | No | Analyze a 16-bit PCM WAV file (`wavPath`, visemes + beat detection) or import Rhubarb JSON/TSV (`cuesText`) and sync playhead to puppet mouth. |
| `state_machine.configure` | No | Configure `LiveStudioPanel` animation state machine from JSON or ensure default states. |
| `stage.configure_camera_and_output` | No | Configure 2D stage camera rig and broadcast output mode (`NORMAL`/`TRANSPARENT_ALPHA`/`CHROMA_GREEN`/`CHROMA_MAGENTA`). |

### Validation, Automation, Plugins & Multi-Format Export (5)
| Tool | Read-only | Purpose |
| --- | :---: | --- |
| `rig.validate_and_autofix` | No | Validate active skeleton and optionally apply safe auto-fixes. |
| `export.asset` | Yes | Export to `glb`, `gltf`, `inochi2d_inp`, `inochi2d_inx`, `rigflow_bundle`, `webp_vp8l`, `webp_anim` (multi-frame RFC 9649 animated WebP), or `tight_atlas_plan`. |
| `workflow.run_recipe` | No | Execute a built-in workflow template (`psd_to_vtuber_inp`, `psd_to_game_glb`, `audio_to_lipsync_puppet`) or inline `recipeJson` with variable substitution. |
| `plugin.list` | Yes | List loaded `RigFlowPlugin` extensions and priority-ordered `AiInferenceProvider` entries. |
| `runtime.export_player` | Yes | Export standalone starter runtime player packages for `unity` (C#), `godot` (GDScript), `web` (TypeScript + HTML5 Canvas2D), or `all`. |

---

## 4. Built-in Workflow Recipes / 기본 워크플로 레시피

1. **`psd_to_vtuber_inp`**: `project.create` → `import.psd_or_kra` → `rig.apply_template(VTUBER_BUST_25D)` → `puppet.bind_keyforms(ParamAngleX)` → `rig.validate_and_autofix` → `render.preview_snapshot` → `export.asset(inochi2d_inp)`
2. **`psd_to_game_glb`**: `project.create` → `import.psd_or_kra` → `rig.apply_template(HUMANOID_GAME_2D)` → `mesh.generate_smart_mesh` → `weights.auto_bind` → `export.asset(glb)`
3. **`audio_to_lipsync_puppet`**: `project.create` → `puppet.init_vtuber_params` → `lipsync.import_or_analyze` → `export.asset(inochi2d_inp)`

### Sample Autonomous JSON-RPC Sequence

```json
{"jsonrpc":"2.0","id":1,"method":"initialize","params":{"protocolVersion":"2024-11-05","capabilities":{},"clientInfo":{"name":"llm-agent","version":"1.0"}}}
{"jsonrpc":"2.0","id":2,"method":"tools/list","params":{}}
{"jsonrpc":"2.0","id":3,"method":"tools/call","params":{"name":"project.create","arguments":{"name":"AutoRig","fps":60}}}
{"jsonrpc":"2.0","id":4,"method":"tools/call","params":{"name":"import.psd_or_kra","arguments":{"path":"character.psd","imagesDir":"layers"}}}
{"jsonrpc":"2.0","id":5,"method":"tools/call","params":{"name":"rig.apply_template","arguments":{"template":"VTUBER_BUST_25D","bindSlots":true,"attachPhysics":true}}}
{"jsonrpc":"2.0","id":6,"method":"tools/call","params":{"name":"lipsync.import_or_analyze","arguments":{"wavPath":"voice.wav","playheadSec":0.3}}}
{"jsonrpc":"2.0","id":7,"method":"tools/call","params":{"name":"render.preview_snapshot","arguments":{"outputPath":"preview.png","imagesDir":"layers","showWarpGrid":true}}}
{"jsonrpc":"2.0","id":8,"method":"tools/call","params":{"name":"export.asset","arguments":{"format":"webp_anim","outputPath":"preview.webp","frameCount":6,"durationMs":80}}}
{"jsonrpc":"2.0","id":9,"method":"tools/call","params":{"name":"runtime.export_player","arguments":{"target":"all","outputDir":"runtimes"}}}
```
