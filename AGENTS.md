# 에이전트 작업 규칙 (Claude, ChatGPT/Codex 공통)

- 응답과 문서는 한국어로 씁니다. 사용자는 시스템 엔지니어입니다.
- **서명키:** 비공개 저장소 lunenk/DL3-signing-keys에 있습니다. 키를 새로 만들지 않습니다.
  - 설치 앱 `kr.dl3.setup`: `android/dl3-setup-debug.keystore`, 인증서 SHA-256 `44dae18472a5bb2332ca36cd0e87687effe6798cda959688299b1d4b7aea5d6f`
  - 드라이브 홈: `android/drive-home-release.keystore`, `2851e9bb4e82b5aea7aec30a0c0078efa55d2c67ae88f28e708630cc6c55f018`
  - CarPlay 1.0.1 모드: `hmgapi-mod/carplay-1.0.1.key.pem`, SPKI SHA-256 `ab81ed4a…` (2026-11-28 사용자 요청으로 새 키로 다시 서명. 예전 키 `7d47c8fb…`는 쓰지 않음). 다시 만들 때는 비공개 저장소의 `dl3-rc10/build_components.py --key`.
  - 로컬 빌드: `DEBUG_KEYSTORE=~/dl3-signing-keys/android/dl3-setup-debug.keystore bash dl3-setup/android/build.sh`
  - CI: Actions secret `DL3_SETUP_KEYSTORE_B64`(keystore의 base64)가 있으면 서명합니다. 없으면 소스만 컴파일하고, 커밋된 서명 APK를 검사해 USB를 만듭니다(커밋은 안 함). 키 없이 서명을 바꿀 때는 로컬에서 jarsigner로 v1 서명합니다(API 19).
  - 키를 이 공개 저장소, 로그, 이슈, PR에 절대 올리지 않습니다.
- **HMG-API와 NEMESIS는 설치·제거 대상이 아닙니다.** HMG-API 제거 후 부팅이 멈춘 사례가 있습니다.
- **버전:** 단계 판단은 `dl3-setup/android/src/kr/dl3/setup/Plan.java`, 버전 대조는 `dl3-setup/build_setup.py`가 합니다.
  드라이브 홈 새 버전은 DL3-DriveHome에서 만든 NEMESIS ZIP을 `releases/drive-home-<버전>/`에 넣고 `HOME`/`HOME_SHA`, `Plan.HOME_VER`, 검사를 함께 고칩니다.
- **다음 통합 패키지 업데이트 때 할 일 (사용자 지시, 2026-11-28):** 통합 설치 1.0.1에는 드라이브 홈 1.0.2가 들어 있습니다. DL3-DriveHome은 1.0.3(설치 대상 `os`만 Gen5W 전체 `"any"`로 확대, 앱은 1.0.2와 같음)을 따로 냈고, 이 때문에 통합 설치는 고치지 않았습니다. 다음 통합 패키지를 업데이트할 때는 **그 시점 DL3-DriveHome의 최신 릴리스**를 넣습니다. 1.0.3보다 새 버전이 있으면 그 버전을 넣습니다.
  - 주의: `Plan.legacyHome` 목록에 없는 버전은 ‘지원하지 않는 버전’으로 나옵니다. 지금 1.0.1 설치 앱은 드라이브 홈 1.0.3이 설치된 차량에서 홈 단계를 이렇게 표시하므로, 다음 버전에서 `HOME_VER`를 올리고 1.0.2·1.0.3을 업데이트 대상으로 넣습니다.
  - 드라이브 홈 1.0.3 패키지의 앱 versionName은 1.0.2입니다. `Plan`은 NEMESIS 패키지 버전으로 비교하므로 `HOME_VER`에는 패키지 버전을 씁니다.
- **CI:** push 커밋 메시지에 `[commit-apk]`가 있으면 APK와 USB를, `[commit-screens]`가 있으면 에뮬레이터 캡처를 커밋합니다.
- 정식 빌드만 올립니다. 시험판은 비공개 저장소 lunenk/DL3HEV-Nemesis-CarPlay-TBT에서 다룹니다.
- 커밋과 PR에는 어느 에이전트가 작업했는지 적습니다. main 머지는 사용자가 합니다. 실차 확인 전 결과를 확정된 것처럼 쓰지 않습니다.
- **릴리스:** Actions → GitHub release → Run workflow에 버전을 넣습니다. 제목은 영어(`DL3 Suite <버전>`), 본문은 `releases/dl3-suite-<버전>/RELEASE-NOTES.md`입니다. 이미 있는 릴리스는 제목과 본문만 갱신합니다.
