# Third-Party Notices

RigFlow Studio (`GPL-3.0` for the editor/launcher/CLI/tools; `Apache-2.0` for `com.ownProject.rigflow.runtime` and exported starter players) includes or depends on the following third-party libraries and assets.

## Bundled JAR Libraries (`libs/`)

| Component | Location | License |
| --- | --- | --- |
| **libGDX 1.14.2** (`gdx`, `gdx-backend-lwjgl3`, `gdx-jnigen-loader`, desktop natives) | `libs/gdx/` | Apache License 2.0 |
| **FreeType / gdx-freetype 1.14.2** | `libs/gdx/gdx-freetype*` | FreeType License (FTL) / GPL-2.0 |
| **LWJGL 3.4.3** (core, OpenGL, GLFW, NFD, OpenAL) | `libs/lwjgl/` | BSD 3-Clause (GLFW: zlib/libpng; Native File Dialog: zlib; OpenAL Soft dynamic library: LGPL-2.0+) |

## Bundled Fonts (`fonts/`)

| Component | Location | License |
| --- | --- | --- |
| **Noto Sans** | `fonts/NotoSans-Regular.ttf` | SIL Open Font License 1.1 (`fonts/LICENSE-noto-sans.txt`) |
| **Noto Sans CJK** (KR / JP / SC / TC) | `fonts/NotoSans{KR,JP,SC,TC}-Regular.otf` | SIL Open Font License 1.1 (`fonts/LICENSE-noto-cjk.txt`) |

## Embedded Source Modules (`src/app/src/main/java/`)

| Component | Package | License |
| --- | --- | --- |
| **ASM** | `com.ownProject.rigflow.editor.lib.asm` | BSD 3-Clause |
| **Kryo** | `com.ownProject.rigflow.editor.lib.kryo` | BSD 3-Clause |
| **ReflectASM** | `com.esotericsoftware.reflectasm` | BSD 3-Clause |
| **Poly2Tri** | `com.ownProject.rigflow.editor.lib.poly2tri` | BSD 3-Clause |
| **Clipper** | `com.ownProject.rigflow.editor.lib.clipper` | Boost Software License 1.0 |
| **SLF4J** | `com.ownProject.rigflow.editor.lib.slf4j` | MIT License |
| **LAME / Jump3r** | `com.ownProject.rigflow.editor.lib.lame` | LGPL-2.0 / LGPL-2.1 (compatible with GPL-3.0) |
| **JLayer** | `com.ownProject.rigflow.editor.lib.mp3` | LGPL-2.1 (compatible with GPL-3.0) |
| **JOrbis** | `com.ownProject.rigflow.editor.lib.vorbis` | LGPL-2.1 (compatible with GPL-3.0) |
| **Monte Media Library** | `com.ownProject.rigflow.editor.lib.media` | Respective upstream open-source license (compatible with GPL-3.0) |
| **XFileDialog** | `net.tomahawk` | Respective upstream open-source license |

## Runtime SDK Isolation Note

The embeddable runtime package (`src/app/src/main/java/com/ownProject/rigflow/runtime/`), the generated `rigflow-runtime.jar` SDK packages, and the exported cross-engine starter players (Unity C#, Godot 4 GDScript, Web TypeScript/Canvas2D) have **zero dependencies** on the LGPL audio/media modules listed above (`lame`, `mp3`, `vorbis`, `media`, or `net.tomahawk`). They are licensed under the Apache License 2.0 (`src/app/src/main/java/com/ownProject/rigflow/runtime/LICENSE`).

> Note: This summary is provided for informational attribution. Consult each upstream project's official license text for full legal terms and conditions.
