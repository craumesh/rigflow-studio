# RigFlow Studio `v1.0.0`

**RigFlow Studio**는 2D/2.5D 스켈레탈 캐릭터·VTuber 퍼펫 제작, 실시간 트래킹/스테이지 연출, 멀티 엔진 런타임 내보내기, 그리고 **42개 구조화 도구 기반 LLM/MCP 헤드리스 자동화**를 하나로 통합한 오픈 소스 데스크톱 애니메이션 스튜디오 (**GPL-3.0 / Runtime Apache-2.0**)입니다.

Modern 2D/2.5D skeletal and VTuber animation studio built on **Java 25**, **libGDX 1.14.2**, and **LWJGL 3.4.3** (FFM memory backend & Compact Object Headers), featuring an Obsidian Studio workspace, smart mesh & spring physics, real-time NLA/lip-sync/stage tools, cross-engine runtime exporters (Unity / Godot 4 / Web), and a built-in JSON-RPC 2.0 MCP server.

---

## Key Capabilities / 주요 기능

| 영역 | 주요 기능 |
| --- | --- |
| **Obsidian Studio UI** | 통합 40px 헤더, `Setup` / `Animate` / `Puppet` / `Live` 모드 전환, 적응형 툴 레일, 도킹 워크스페이스, `Ctrl+K` 커맨드 팔레트, 벡터 아이콘·스킨 시스템, 다국어 UI (13개 언어) |
| **Import & Assets** | 다층 **PSD / Krita KRA** 임포트(그룹 본·슬롯·클리핑 마스크 보존), **SVG** 벡터 메시 변환, 폴더 감시 및 유실 에셋 자동 재연결, MaxRects / 폴리곤 **텍스처 패커 & 언패커** |
| **Rigging & Constraints** | 본 계층, **5종 오토 리그 템플릿** (`HUMANOID_GAME_2D`, `VTUBER_BUST_25D`, `VTUBER_FULL_BODY`, `CHIBI_SPRITE`, `QUADRUPED`), 2본/다본 **FABRIK IK**, 트랜스폼/패스 제약, **Driven Keys**, 포즈 라이브러리·미러링, 리그 검증/자동 수정 |
| **Mesh, Deform & Physics** | 알파 윤곽 자동 추적 **스마트 메시**(Delaunay), 캡슐 거리/BBW **자동 가중치**, `M×N` **Warp Deformer**(Bilinear/Bicubic), **스컬프트 브러시**(`GRAB`/`INFLATE`/`PINCH`/`SMOOTH`), **VertexGlue** 심 봉합, 6종 프리셋 **2D 스프링 물리** 및 애니메이션 베이크, **SoA 4-Bone LBS + Warp** 배치 평가 커널 |
| **VTuber / 2.5D Puppet** | 16종 표준 VTuber 파라미터 초기화, 1D/2D 키폼 바인딩 및 코너 합성, 표정 프리셋, MediaPipe/ARKit JSON 트래킹 수신 브리지 |
| **Motion Studio** | 도프시트, 베지어 그래프 에디터, **NLA 시퀀서**(트랙/클립), 절차적 **커브 모디파이어**(`SINE_WAVE`, `NOISE`, `SPRING_OVERSHOOT`, `CYCLE`), RDP 커브 단순화, 16-bit PCM WAV / Rhubarb JSON·TSV **오디오 립싱크** |
| **Live Studio & Stage** | 실시간 **상태 머신**(트리거·전이), 2D 스테이지 카메라 리그, 포스트 프로세스 패스, 방송 출력 모드(`NORMAL`, `TRANSPARENT_ALPHA`, `CHROMA_GREEN`, `CHROMA_MAGENTA`) |
| **Export & Runtimes** | `.rigflow` 원자적 저장(사이드카 자동 관리), `.rigflow-proj` 분할 JSON 번들, **glTF/GLB**, **Inochi2D (`.inp`/`.inx`)**, **애니메이션 WebP (RFC 9649 VP8X/ANIM/ANMF/VP8L)**, PNG/JPEG/PSD/시퀀스/GIF/APNG/AVI/MOV, **Unity C# / Godot 4 GDScript / Web TypeScript+Canvas2D** 런타임 스타터 패키지, 임베디드 `rigflow-runtime.jar` SDK |
| **AI, Plugins & MCP** | **42개 에이전트 도구**, JSON-RPC 2.0 **MCP 서버**(stdio 및 루프백 전용 HTTP/1.1), 선언형 워크플로 레시피 러너, 순수 Java2D 헤드리스 미리보기 렌더러, `RigFlowPlugin` SPI & `AiInferenceProvider` SPI |

---

## Requirements / 실행·빌드 환경

- **JDK 25** (64비트) — `JAVA_HOME` 또는 `PATH`에 설치되어 있으면 `build.sh`가 자동으로 감지합니다. (필요 시 `JAVAC`, `JAR` 환경변수로 지정)
- **Bash** — Linux/macOS 기본 셸, Windows에서는 Git Bash
- **데스크톱 GUI**: Windows x64 LWJGL 네이티브 기본 포함 (`libs/lwjgl`). Linux/macOS GUI 실행 시 OS별 LWJGL 네이티브를 `libs/lwjgl-linux` 또는 `libs/lwjgl-macos`에 배치할 수 있으며, **헤드리스 CLI·MCP·단위 테스트는 모든 OS에서 바로 실행**됩니다.

---

## Quick Start / 빠른 시작

```bash
# 1. 런처와 에디터 빌드
./build.sh all

# 2. 데스크톱 에디터 실행
java -jar build/libs/rigflow-launcher.jar
# (Windows 배포 폴더에서 콘솔 창 없이 실행하려면 RigFlow.bat 사용)

# 3. 임베디드 런타임 SDK 빌드 (build/libs/rigflow-runtime.jar)
./build.sh runtime-sdk

# 4. 배포 번들 생성
./build.sh dist        # Windows jlink 번들 (build/dist/RigFlow)
./build.sh dist-unix   # Linux/macOS jlink 번들 (build/dist/RigFlow-unix, RigFlow-headless.sh 포함)
```

### Headless CLI & MCP Quickstart

```bash
# MCP / OpenAI / Gemini용 도구 스키마 일괄 내보내기
java -XX:+UseCompactObjectHeaders -jar build/libs/rigflow-launcher.jar --export-tool-schemas ./schemas

# 단일 도구 즉시 실행
java -XX:+UseCompactObjectHeaders -jar build/libs/rigflow-launcher.jar \
  --run-tool project.create --tool-args '{"name":"Hero","fps":60}'

# 내장 워크플로 레시피 실행 (PSD -> Inochi2D / glTF GLB / 립싱크 퍼펫)
java -XX:+UseCompactObjectHeaders -jar build/libs/rigflow-launcher.jar \
  --run-workflow psd_to_vtuber_inp

# MCP 서버 실행 (stdio)
java -XX:+UseCompactObjectHeaders -jar build/libs/rigflow-launcher.jar --mcp
```

자세한 42개 도구 목록과 MCP 클라이언트 설정은 [docs/LLM-AUTOMATION-GUIDE.md](docs/LLM-AUTOMATION-GUIDE.md)를 참고하세요.

---

## Repository Layout / 저장소 구조

| 경로 | 설명 |
| --- | --- |
| `src/app/src/main` | 에디터 본체, Deform/Physics/Puppet/NLA/Live/Agent/Plugin 엔진, `com.ownProject.rigflow.runtime` |
| `src/app/src/test` | 단위 테스트, GUI 테스트, 스모크/통합 테스트, `TestRunner`/`Regress` 하네스 및 픽스처 |
| `src/launcher` | 멀티릴리스/FFM 부트스트랩 런처 (`rigflow-launcher.jar`) |
| `tools/ui-skin` | Obsidian Studio 벡터 아이콘·크롬 스킨 아틀라스 생성기 |
| `libs/` | 외부 라이브러리 (libGDX 1.14.2, LWJGL 3.4.3) |
| `fonts/` | Noto Sans 다국어 폰트 (OFL, 한·중·일·영 지원) |
| `docs/` | 사용자 매뉴얼, LLM/MCP 가이드, 아키텍처, 빌드·CLI 레퍼런스 |
| `build.sh` | 순수 JDK 빌드·패키징·테스트 스크립트 |

---

## Testing / 테스트

```bash
./build.sh test                              # 앱 빌드 후 단위 테스트 실행
./build.sh test-only                         # 빌드 없이 단위 테스트만 실행
./build.sh gui-test                          # GUI 테스트 (숨김 창 OpenGL)
./build.sh smoke                             # 런처 jar 스모크 테스트
./build.sh regress --kind unit,smoke,dist --no-screen   # 병렬 회귀 검증
```

---

## Documentation / 문서 목록

- [사용자 매뉴얼 (`docs/USER-MANUAL.md`)](docs/USER-MANUAL.md) — 워크스페이스, 임포트, 리깅, 메시/물리, VTuber 퍼펫, 모션/라이브 스튜디오, 내보내기 안내
- [LLM & MCP 자동화 가이드 (`docs/LLM-AUTOMATION-GUIDE.md`)](docs/LLM-AUTOMATION-GUIDE.md) — 42개 에이전트 도구, MCP 서버, 워크플로 레시피, 크로스 엔진 런타임 출력
- [아키텍처 가이드 (`docs/ARCHITECTURE.md`)](docs/ARCHITECTURE.md) — 모듈 구조, 이벤트 버스, SoA 커널, 사이드카/번들 저장, Plugin & AI SPI, JDK 25 설계
- [빌드 및 CLI 레퍼런스 (`docs/BUILD-AND-CLI.md`)](docs/BUILD-AND-CLI.md) — `build.sh` 전체 타깃, 배포 패키징, 헤드리스 CLI 플래그, 회귀 테스트 시스템

---

## License & Third-Party Notices / 라이선스

| 대상 | 라이선스 | 전문 |
| --- | --- | --- |
| **RigFlow Studio** (에디터, 런처, CLI, MCP 서버, 빌드·스킨 도구) | **GNU General Public License v3.0 (GPL-3.0)** | [`LICENSE`](LICENSE) |
| **RigFlow Runtime & Cross-Engine Starter Players** (`src/app/src/main/java/com/ownProject/rigflow/runtime/`, `rigflow-runtime.jar`, 내보낸 Unity / Godot 4 / Web 스타터 플레이어) | **Apache License 2.0 (Apache-2.0)** | [`src/app/src/main/java/com/ownProject/rigflow/runtime/LICENSE`](src/app/src/main/java/com/ownProject/rigflow/runtime/LICENSE) |

- 에디터와 도구는 **GPL-3.0**으로 제공되므로 수정·재배포 시 동일 라이선스로 소스를 공개해야 합니다.
- **런타임 패키지 및 크로스 엔진 스타터 플레이어**는 **Apache-2.0**으로 분리되어 있어, 상용·비상용 게임과 애플리케이션에 카피레프트(GPL) 의무 없이 자유롭게 임베드하고 내보낸 에셋을 실행할 수 있습니다.
- 포함된 서드파티 라이브러리·폰트·임베디드 모듈 목록은 [`THIRD-PARTY-NOTICES.md`](THIRD-PARTY-NOTICES.md)를 참고하세요.
