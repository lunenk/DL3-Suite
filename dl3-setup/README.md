# DL3 통합 설치 (dl3-setup)

Claude(Anthropic)가 2026-11-28에 만들었습니다. 소유자(lunenk)가 요청했고, 실차 설치와 `release-1.x` 머지는 소유자가 합니다.

HMG-API 1.1.0 이상(또는 같은 코드의 1.1.0-rc.10)이 설치된 차에서 USB 하나로 DL3 USB 핫스팟 1.5.16, CarPlay + TBT 2.0-beta3, 드라이브 홈 0.10을 차례로 설치하고,
차 화면에서 단계마다 무엇을 누를지 안내합니다. 사용자 설명은 [README-USB.txt](README-USB.txt), 화면 기준은 [DESIGN.md](DESIGN.md)입니다.

## 구조

- USB의 `type=execute` 스크립트는 등록 상태와 기존 통합 설치 버전을 확인합니다. 필요한 경우에만 `packages/dl3.setup.zip`을 표준 설치 대기열에 넣고 완료를 확인합니다.
- `dl3.setup` 패키지: `[app.0] kind=apk`로 설치 앱(`kr.dl3.setup`)을 넣고, `payload/`에 설치할 패키지 세 개를 담습니다. HMG-API는 넣지 않습니다(소유자가 직접 업데이트).
  preinstall(`package/scripts/pre.sh`)은 `/data/hmgapi/installed.txt`의 `version`이 1.1.0-rc.10 미만이거나 없으면
  NEMESIS 안내 창(`DialogActivity`)을 띄우고 실패해 설치를 취소합니다. 설치 완료 후 차량 앱 목록에서 ‘DL3 통합 설치’를 엽니다. 차 안에 복사되므로 이후에는 USB가 필요 없습니다.
- 설치 앱은 `/system/xbin/nemesis`를 부릅니다. 앱 UID에서도 NEMESIS의 권한 채널이 root로 실행합니다
  (NEMESIS 문서 03의 Privileged channel, Manager의 `Cli.java`와 같은 방식).
  - 상태 확인은 `queue list`부터 시작합니다. 대기열이 비면 `packages.db`의 ID와 `apps/` 폴더를 대조하고 등록된 대상의 버전을 `pkg-info <id>`로 읽습니다. 두 목록이 다르면 설치·제거를 중단합니다.
  - 설치: 패키지마다 한 번씩 `nemesis queue add <payload zip>` (핫스팟, CarPlay, 드라이브 홈 순서. 세 패키지 모두 재부팅을 요청하지 않으므로 대기열이 중간에 재부팅하지 않음)
  - 제거: `nemesis queue uninstall <id>`를 CarPlay(핫스팟에 의존), 핫스팟, 드라이브 홈 순서로 한 번씩, 이어서 allow_network에서 모드를 빼고 `engine apply`. HMG-API와 NEMESIS는 제거 대상이 아님(HMG-API 제거 뒤 부팅 멈춤 사례)
  - 네트워크 허용: `hmgapi.json`의 `overrides.allow_network`에 `k5-dl3-usb-carplay`를 추가(나머지는 그대로, 원본은 `.dl3-setup.bak`) 후 `hmgapid engine apply`(Apply changes)까지 앱이 실행
  - 재부팅: `nemesis reboot dl3-setup` (확인 대화상자 뒤)
- 직접 하는 단계: HMG-API 1.1.0 이상 업데이트(앱은 확인만, rc10도 통과), NEMESIS 1.17.1 업데이트(Manager의 Check for updates), 충돌 패키지 제거, 기본 홈 선택.
  NEMESIS가 없는 차에 처음 넣는 과정은 범위 밖입니다.
- 일반 APK 설치는 안 됩니다. 이 헤드유닛은 부팅 뒤 OEM 허용 목록에 없는 서명을 거부하고, NEMESIS의 `kind=apk`만 이를 피합니다(문서 05).
- 단계 판단은 `Plan.java` 하나에 있고(Android 클래스 없음), `build_setup.py`가 이 파일의 버전·충돌 목록을 실제 패키지의 `NEMESIS.data`와 대조합니다.
- 드라이브 홈은 `kr.drive.home` NEMESIS 패키지로 감쌌습니다. NEMESIS는 업데이트할 때 예전 APK를 `pm uninstall` 하므로 업데이트마다 배경화면 선택이 처음으로 돌아갑니다.

## 빌드와 검사

```sh
# 단계 판단 검사 (JVM)
javac -encoding UTF-8 -d /tmp/plan dl3-setup/android/src/kr/dl3/setup/Plan.java dl3-setup/android/checks/PlanCheck.java
java -cp /tmp/plan kr.dl3.setup.PlanCheck
# APK (Android SDK platform 19, build-tools 35.0.0)
PLATFORM_JAR=... BUILD_TOOLS=... bash dl3-setup/android/build.sh
# USB (입력 sha256 고정: 2.0-beta3 USB, 드라이브 홈 APK)
python3 dl3-setup/build_setup.py \
  --setup-apk dl3-setup/android/out/DL3Setup.apk --output DL3-Setup-1.0.4-2.0-beta3.zip
```

CI(`.github/workflows/dl3-setup.yml`)가 위를 모두 하고, Android 4.4 에뮬레이터에서 가짜 nemesis(`tests/fake-nemesis.sh`)로
상태별 화면을 1280×456·800×480으로 찍습니다. 커밋 메시지에 `[commit-apk]`가 있으면 APK와 USB를 브랜치에 커밋합니다.

## 실차 확인이 필요한 것

- 앱 UID에서 `nemesis queue add`·`root -c`가 실제로 root로 도는지(문서상 "Any UID")
- 대기열 설치 중 NEMESIS 알림·재부팅 카운트다운과 이 화면의 진행 표시가 겹치는 모양
- HMG-API rc8인 차에서 USB를 꽂았을 때 안내 창이 뜨고 설치가 취소되는지
- 직접 HMG-API 1.1.0 설치 뒤 NEMESIS 1.17.1 업데이트, 이어서 이 USB 설치
- rc10·1.1.0 차에서 CarPlay 1.0.1 → 1.0.2 업데이트
- `hmgapi.json` 병합 뒤 Apply changes와 재부팅, 무선 CarPlay 연결
