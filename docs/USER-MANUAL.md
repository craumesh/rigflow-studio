# RigFlow Studio `v1.0.0` 사용자 매뉴얼

이 문서는 **RigFlow Studio v1.0.0**의 설치·실행부터 에셋 임포트, 리깅, 스마트 메시/디포머/물리, VTuber 2.5D 퍼펫, 모션 스튜디오, 라이브 스튜디오, 멀티 엔진 내보내기까지 전체 작업 흐름을 안내합니다.

---

## 1. 시작하기 및 워크스페이스

### 1.1 실행 방법
- **Windows 배포판**: `RigFlow.bat` (콘솔 없음) 또는 CLI 작업용 `RigFlow-console.bat`
- **Linux/macOS 배포판**: `RigFlow.sh` (GUI 네이티브 배치 시) 또는 `RigFlow-headless.sh` (CLI/MCP 전용)
- **개발 빌드**: `./build.sh all` 후 `java -jar build/libs/rigflow-launcher.jar`

### 1.2 Obsidian Studio 화면 구성
- **통합 상단 헤더 (40px)**: 파일/편집 메뉴, 중앙 모드 스위처(`Setup` | `Animate` | `Puppet` | `Live`), 빠른 저장/실행 취소/커맨드 팔레트(`Ctrl+K`) 진입점
- **좌측 툴 레일 (46px)**: 선택, 이동, 회전, 스케일, 전단(Shear), 본 생성, 가중치, 메시/워프 편집 등 핵심 도구
- **중앙 뷰포트**: 벡터 기즈모, 고스팅(어니언 스킨), 워프 격자, 가중치 히트맵, 스테이지 카메라 프레임 표시
- **좌/우 도킹 패널**: 트리(Tree), 인스펙터(Inspector), 포즈 라이브러리, 모션 스튜디오, 라이브 스튜디오, 에이전트 스튜디오(실행 감사 로그 포함)를 자유롭게 도킹·분리 가능
- **하단 타임라인 영역**: 도프시트, 베지어 그래프 에디터, NLA 시퀀서, 오디오 파형 및 키프레임 커브 제어
- **커맨드 팔레트 (`Ctrl+K`)**: 메뉴·패널·동적 뷰·플러그인 명령을 퍼지 검색으로 즉시 실행

### 1.3 단축키·언어·설정
- 13개 언어 지원(한국어, 영어, 일본어, 중국어 간체/번체, 독일어, 스페인어, 프랑스어, 이탈리아어, 포르투갈어, 러시아어, 터키어, 크로아티아어)
- 기본·Maya 스타일 단축키 프리셋과 AZERTY/Dvorak/QWERTZ 등 비-QWERTY 키보드 레이아웃 매핑 지원
- 사용자 데이터(`prefs.json`, `recent.json`, `views.json`, `hotkeys.txt`)는 원자적 쓰기로 보호되며, 파일 손상 시 `backup/` 폴더에 자동 백업 후 복구됩니다.

---

## 2. 에셋 임포트 및 텍스처 패킹

### 2.1 다층 PSD / Krita KRA 임포트
- 레이어 계층 구조, 그룹, 블렌드 모드, 불투명도, 클리핑 마스크, 한국어/영문 레이어 이름을 그대로 읽어 PNG 에셋, 본 그룹, 슬롯, 첨부물을 자동 생성합니다.
- GUI 또는 CLI(`--import-psd`) / MCP(`import.psd_or_kra`)로 실행할 수 있습니다.

### 2.2 SVG 벡터 및 이미지 임포트
- SVG 벡터 패스를 삼각화된 메시 첨부물로 변환하여 해상도 독립적인 파츠를 구성합니다.
- 이동·이름 변경된 이미지 폴더는 `assets.relink_missing` 또는 폴더 감시 기능을 통해 자동 재연결합니다.

### 2.3 텍스처 패커 & 언패커
- **MaxRects** 및 **폴리곤 패킹**으로 아틀라스 생성, 공백 제거, 프리멀티플라이드 알파, 회전 패킹, 스케일 배율 설정을 지원합니다.
- 기존 아틀라스를 원본 개별 PNG로 되돌리는 **언패커** 기능도 내장되어 있습니다.

---

## 3. 리깅, 제약 조건, 포즈 및 검증

### 3.1 본 계층과 슬롯/첨부물
- 본(Bone): 위치·회전·스케일·전단(Shear)·상속 모드(`normal`, `onlyTranslation`, `noScale` 등) 제어
- 슬롯(Slot)과 첨부물(Attachment): 리전(이미지), 메시, 링크드 메시, 경로(Path), 바운딩 박스, 클리핑, 포인트 지원
- 스킨(Skin): 동일 골격에 여러 의상·외형 세트를 바인딩하고 런타임에 조합

### 3.2 오토 리그 템플릿 (5종)
파츠 이름을 한·영 키워드로 자동 매칭하여 본 구조, 슬롯 바인딩, 기본 물리를 한 번에 생성합니다.
- `HUMANOID_GAME_2D` — 2D 게임 캐릭터 표준 인간형 리그
- `VTUBER_BUST_25D` — 상반신 VTuber/방송용 2.5D 퍼펫 리그
- `VTUBER_FULL_BODY` — 전신 VTuber 리그
- `CHIBI_SPRITE` — SD/치비 캐릭터 리그
- `QUADRUPED` — 4족 보행 캐릭터 리그

### 3.3 제약 조건과 Driven Keys
- **FABRIK IK**: 2본 해석적 IK 및 3본 이상 다본 FABRIK IK 체인 지원
- **트랜스폼 제약 & 패스 제약**: 회전/이동/스케일/전단 믹스와 곡선 경로 추적
- **Driven Keys**: 소스 본·파라미터의 값을 커브 매핑하여 대상 본 속성을 자동 구동

### 3.4 포즈 라이브러리 & 리그 검증
- 현재 포즈를 저장하고 다른 프레임이나 캐릭터에 블렌드 적용(`blend`) 및 X축 미러 적용(`mirror_apply`) 가능
- `rig.validate_and_autofix`는 비정상 가중치, 누락 부모, 잘못된 제약 참조 등을 탐지하고 안전한 자동 수정을 적용합니다.

---

## 4. 스마트 메시, 디포머, 스컬프트 및 2D 스프링 물리

### 4.1 스마트 메시 & 자동 가중치
- 이미지 알파 윤곽을 추적하고 Delaunay 삼각화로 최적 메시 토폴로지를 생성합니다.
- 캡슐 거리 기반 열 확산 및 **Bounded Biharmonic Weights (BBW)** 로 최대 4본 정규화 가중치를 자동 배정합니다.
- 정점별 영향 본 개수 제한(prune) 및 X축 좌우 미러링을 지원합니다.

### 4.2 Warp Deformer, 스컬프트 브러시, VertexGlue
- `M×N` 자유 변형 격자(**Warp Deformer**)로 Bilinear/Bicubic 보간을 수행하며 얼굴 각도·호흡·실루엣 변형에 활용합니다.
- **스컬프트 브러시**: `GRAB`, `INFLATE`, `PINCH`, `SMOOTH` 브러시, 감쇠(falloff), X 대칭 지원
- **VertexGlue**: 서로 인접한 두 슬롯 메시의 경계 정점을 봉합하여 변형 시 틈새를 방지합니다.

### 4.3 2D 스프링 물리 & 애니메이션 베이크
- 6종 프리셋 제공: `HAIR_SILKY`, `HAIR_BOUNCY`, `RIBBON_CAPE`, `SOFT_JIGGLE`, `TAIL_HEAVY`, `EARS_SPRINGY`
- 실시간 시뮬레이션 결과를 키프레임 애니메이션으로 베이크하고 RDP 커브 단순화로 정리할 수 있습니다.
- 내부적으로 **SoA 4-Bone LBS + Warp 배치 커널**을 사용해 대규모 정점을 고속으로 평가합니다.

---

## 5. VTuber / 2.5D 퍼펫 스튜디오

- **16종 표준 파라미터**: `ParamAngleX/Y/Z`, `ParamEyeLOpen/ROpen`, `ParamMouthOpenY/Form`, `ParamBodyAngleX` 등 일괄 초기화
- **1D/2D 키폼 바인딩**: 최소·중립·최대 키폼 포즈를 정의하고 2D 파라미터 교차 코너를 자동 합성
- **표정 프리셋 & 실시간 미리보기**: 파라미터 슬라이더와 표정 세트를 즉시 블렌딩해 확인
- **Head Turn (2.5D 머리 회전)**: Setup 모드에서 Puppet Studio 패널의 `Head Turn` 단추를 누르면 정면으로 그린 머리 그림을 부위별 워프 디포머로 나눠 `ParamAngleX/Y/Z`에 자동 바인딩
  - 범위: `Range: 30 deg` / `Range: 45 deg` 단추로 전환. 45는 좌우 45°, 위아래 35°까지이고 대각은 합쳐서 45°까지
  - 커맨드 팔레트(`Ctrl+K`): `Puppet: Build Head Turn (30 degrees)`, `Puppet: Build Wide Head Turn (45 degrees)`
  - 확인: Head X/Y 조이스틱이나 Head Angle X/Y/Z 슬라이더로 돌려 보기. 기울기(Z)는 본의 회전이라 Animate 모드에서만 보임. `Ctrl+Z`로 되돌리기. 짐작한 부위는 로그에 기록
  - PSD 준비: 얼굴 레이어 이름에 `얼굴`, `face`, `head` 중 하나가 필요. 다른 부위는 레이어나 폴더 이름(`눈`, `입`, `앞머리`, `뒷머리`, `목`, `eye`, `mouth`, `hair_front`, `hair_back`, `neck` 등)으로 인식하고, 좌우는 이름이 아니라 그림의 위치로 결정
  - 목 그림: 턱 뒤로 얼굴 높이의 1/6 이상 올려 그려야 고개를 크게 돌렸을 때 목의 윗단이 턱 밖으로 보이지 않음. 목의 윗단은 메시 가중치로 머리 본에 묶여 기울기를 따라가며, 목에 직접 넣은 가중치가 있으면 그대로 두고 로그에 알림
  - 이름으로 알 수 없는 그림은 바로 밑에 깔린 부위와 함께 움직이고, 머리 밖에 있으면 움직이지 않음
  - 큰 장식: 머리띠·눌러쓴 모자·헤드폰은 앞머리와, 귀걸이는 귀와 함께 움직임. 헤드폰의 컵은 띠와 한 장이라 고개를 돌리면 귀에서 조금 벗어남
  - 한계: 변형은 편집기 화면과 헤드리스 미리보기에 적용됨. 이미지·영상 내보내기에는 지금 슬라이더 값의 좌우·위아래 회전만 들어가고 기울기(Z)는 들어가지 않음. JSON·Binary·Inochi2D·glTF 내보내기에는 아직 포함되지 않음(정면 모습으로 나감). Live2D `.moc3` 내보내기는 지원하지 않음
  - 편집기 안에서 AI 에이전트 도구가 다른 프로젝트를 다루면 화면의 머리 회전이 사라질 수 있음. `Head Turn`을 다시 누르거나 프로젝트를 다시 열면 돌아옴

---

## 6. 모션 스튜디오 (애니메이션, NLA, 립싱크)

- **도프시트 & 그래프 에디터**: 본·슬롯·색상·투컬러·디폼·드로우오더·이벤트 키프레임과 베지어 이징 곡선 편집
- **NLA 시퀀서**: 여러 애니메이션 클립을 트랙 위에 배치·블렌드·반복 구성
- **커브 모디파이어**: `SINE_WAVE`, `NOISE`, `SPRING_OVERSHOOT`, `CYCLE` 절차적 변조기 추가
- **오디오 및 립싱크**: WAV/MP3/OGG 파형 표시·재생, **16-bit PCM WAV 자동 비젬(viseme)·비트 분석**, **Rhubarb JSON/TSV 큐 임포트** 및 퍼펫 입 파라미터 자동 동기화
- **커브 단순화**: RDP(`epsilon`) 알고리즘으로 과밀 키프레임을 시각적 손실 없이 경량화

---

## 7. 라이브 스튜디오 & 스테이지 연출

- **트래킹 브리지**: MediaPipe / ARKit JSON 프레임을 수신해 퍼펫 파라미터로 매핑 (테스트용 시뮬레이션 입력 포함)
- **상태 머신**: 대기/인사/표정 등 애니메이션 상태와 전이 트리거 정의
- **2D 스테이지 카메라 & 포스트 프로세스**: 줌/팬/셰이크 카메라 리그와 블룸·비네트·색보정 패스
- **방송 출력 모드**: `NORMAL`, `TRANSPARENT_ALPHA`, `CHROMA_GREEN`, `CHROMA_MAGENTA`

---

## 8. 프로젝트 저장, 내보내기 및 크로스 엔진 런타임

### 8.1 프로젝트 포맷
- **`.rigflow`**: 원자적 교체 저장(저장 실패 시 기존 파일 보존) + 디포머/물리/퍼펫/NLA/스테이지 사이드카 자동 연동
- **`.rigflow-proj` 분할 JSON 번들**: Git/협업에 친화적인 디렉터리 기반 JSON 구조

### 8.2 미디어 & 표준 3D/2.5D 포맷
- **스켈레톤 데이터**: JSON, 바이너리(`.rfb`)
- **이미지/영상**: PNG, JPEG, PSD, 이미지 시퀀스, GIF, APNG, AVI, MOV
- **애니메이션 WebP**: RFC 9649 준수 VP8X/ANIM/ANMF/VP8L 다중 프레임 출력(`webp_anim`)
- **glTF 2.0 / GLB**: 범용 게임 엔진 및 뷰어 호환 메시·스켈레톤·애니메이션 출력
- **Inochi2D (`.inp` / `.inx`)**: VTuber 생태계 호환 퍼펫 번들 출력

### 8.3 크로스 엔진 런타임 스타터 & SDK
- **Unity (C#)**: `RigFlowRuntimePlayer.cs`
- **Godot 4 (GDScript)**: `rigflow_runtime_player.gd`
- **Web (TypeScript + HTML5 Canvas2D)**: `rigflow-web-player.ts`, `index.html`
- **JVM 임베디드 SDK**: `./build.sh runtime-sdk` → `build/libs/rigflow-runtime.jar` (`RigFlowRuntimeFacade`)

---

## 9. 플러그인, AI 추론 SPI 및 LLM 자동화

- **`RigFlowPlugin` SPI**: 커스텀 뷰, 커맨드, 에이전트 도구, 라이프사이클 훅을 안전하게 등록·해제
- **`AiInferenceProvider` SPI**: 내장 휴리스틱 립싱크 제공자(`builtin.heuristic_lipsync`) 외에도 외부 ONNX/로컬 모델 추론기를 우선순위 기반으로 등록
- **Agent Studio & MCP**: 에디터 내장 **Audit Log**로 모든 LLM 도구 실행 기록을 추적하며, 작업 공간 샌드박스로 경로 이탈(`..`)을 차단합니다. 상세 내용은 [LLM-AUTOMATION-GUIDE.md](LLM-AUTOMATION-GUIDE.md)를 확인하세요.
