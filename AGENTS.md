# 에이전트 작업 규칙 (Claude, ChatGPT/Codex 공통)

- 응답과 문서는 한국어로 씁니다. 사용자는 시스템 엔지니어입니다.
- **서명키:** 비공개 저장소 lunenk/DL3-signing-keys에 있습니다. 키를 새로 만들지 않습니다.
  - 설치 앱 `kr.dl3.setup`: `android/dl3-setup-debug.keystore`, 인증서 SHA-256 `44dae18472a5bb2332ca36cd0e87687effe6798cda959688299b1d4b7aea5d6f`
  - 드라이브 홈: `android/drive-home-release.keystore`, `2851e9bb4e82b5aea7aec30a0c0078efa55d2c67ae88f28e708630cc6c55f018`
  - CarPlay 1.0.1 모드: `hmgapi-mod/carplay-1.0.1.key.pem`, SPKI SHA-256 `ab81ed4a…` (2026-11-28 사용자 요청으로 새 키로 다시 서명. 예전 키 `7d47c8fb…`는 쓰지 않음). 1.0.1은 비공개 저장소의 `dl3-rc10/build_components.py --key`로, 1.0.2(업스트림 2.2.0 기준)는 이 저장소의 `dl3-setup/tools/carplay_component.py --key`(1.0.1을 같은 키로 다시 만들어 대조한 뒤 버전과 설명 문구만 바꿔 서명)로 만듭니다.
  - 로컬 빌드: `DEBUG_KEYSTORE=~/dl3-signing-keys/android/dl3-setup-debug.keystore bash dl3-setup/android/build.sh`
  - CI: Actions secret `DL3_SETUP_KEYSTORE_B64`(keystore의 base64)가 있으면 서명합니다. 없으면 소스만 컴파일하고, 커밋된 서명 APK를 검사해 USB를 만듭니다(커밋은 안 함). 키 없이 서명을 바꿀 때는 로컬에서 jarsigner로 v1 서명합니다(API 19).
  - 키를 이 공개 저장소, 로그, 이슈, PR에 절대 올리지 않습니다.
- **HMG-API와 NEMESIS는 설치·제거 대상이 아닙니다.** HMG-API 제거 후 부팅이 멈춘 사례가 있습니다.
- **버전:** 단계 판단은 `dl3-setup/android/src/kr/dl3/setup/Plan.java`, 버전 대조는 `dl3-setup/build_setup.py`가 합니다.
  드라이브 홈 새 버전은 DL3-DriveHome에서 만든 NEMESIS ZIP을 `releases/drive-home-<버전>/`에 넣고 `HOME`/`HOME_SHA`, `Plan.HOME_VER`, 검사를 함께 고칩니다.
- **드라이브 홈 버전 (사용자 지시, 2026-11-28):** 통합 패키지를 업데이트할 때는 **그 시점 DL3-DriveHome의 최신 릴리스**를 넣습니다. 1.0.2·1.0.3에는 드라이브 홈 1.0.4가 들어 있습니다. 새 드라이브 홈을 넣을 때는 이전 버전을 `Plan.legacyHome`에 더해 ‘지원하지 않는 버전’이 되지 않게 합니다. `Plan`은 NEMESIS 패키지 버전으로 비교합니다(드라이브 홈 1.0.3 패키지의 앱 versionName은 1.0.2).
- **업스트림 기준 (사용자 지시, 2026-11-29):** 문서에는 HMG-API **1.1.0 이상**, 업스트림 Wireless CarPlay + Android Auto **2.2.0**으로 씁니다. 둘 다 rc10·rc.9와 코드가 같으므로 rc10도 받습니다: `Plan.HMGAPI_VER`는 `1.0.99.10`(=1.1.0-rc.10), `pre.sh`는 rc.10 이상, CarPlay 모드 `hmgapi`는 `>=1.1.0-rc.10`, NEMESIS `depends`는 `hmgapi@>=1.0.99.10`. 1.1.0의 NEMESIS 패키지 버전은 `1.1.0`, `installed.txt`는 `version 1.1.0`입니다. 이 묶음이 업스트림에서 바꾼 것은 TBT 설정과 직접 만든 AP 서비스입니다.
- **설치 앱 버전과 구성품 버전은 따로입니다.** `build_setup.py`의 `SETUP_VERSION`(설치 앱·dl3.setup, 1.0.3, 코드 10), `HOTSPOT_VERSION`(LAN AP, 1.0.1), `CARPLAY_VERSION`(CarPlay, 1.0.2). 구성품은 `releases/dl3-components-1.0.2/`. USB의 `start-setup.sh`는 정식 1.0.1(코드 6·7)과 1.0.2(코드 8)가 등록된 차량을 NEMESIS 대기열로 업데이트합니다. 1.0.3 코드 9는 릴리스 당일 내리고 코드 10으로 다시 냈습니다(사용자 지시, 2026-11-29). 순정 AP + AA-beta1(1.0.99.1, 코드 11, 시험판)이 1.0.3/10을 이 허용 목록에 더했습니다. 시험판 빌드는 `releases/dl3-components-stock-ap-aa-beta1/`·`releases/dl3-suite-stock-ap-aa-beta1/`에 있고 main에 머지하기 전에 정식 버전으로 바꿔야 합니다. `Plan.currentSignerCarplay`는 같은 서명의 CarPlay 1.0.1을 그 자리에서 업데이트합니다.
- **서명 (secret 없을 때):** `[commit-apk]` push에서 CI가 임시 키로 빌드한 `dl3-setup/android/out/DL3Setup-ci-unsigned.apk`를 커밋합니다. `python3 ~/dl3-signing-keys/tools/resign_apk.py dl3-setup <그 APK> dl3-setup/android/out/DL3Setup.apk`로 서명하고 `build_setup.py`로 USB를 만들어 `releases/dl3-suite-<버전>/`에 넣습니다.
- **CI:** push 커밋 메시지에 `[commit-apk]`가 있으면 APK와 USB를, `[commit-screens]`가 있으면 에뮬레이터 캡처를 커밋합니다.
- 정식 빌드만 올립니다. 시험판은 비공개 저장소 lunenk/DL3HEV-Nemesis-CarPlay-TBT에서 다룹니다.
- 커밋과 PR에는 어느 에이전트가 작업했는지 적습니다. main 머지는 사용자가 합니다. 실차 확인 전 결과를 확정된 것처럼 쓰지 않습니다.
- **릴리스:** Actions → GitHub release → Run workflow에 버전을 넣습니다. 제목은 영어(`DL3 Suite <버전>`), 본문은 `releases/dl3-suite-<버전>/RELEASE-NOTES.md`입니다. 이미 있는 릴리스는 제목과 본문만 갱신합니다. 같은 버전을 다시 낼 때는 `replace`에 `yes`를 넣으면 기존 릴리스와 태그를 지우고 새로 만듭니다.
