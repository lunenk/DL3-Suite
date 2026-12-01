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

## 순정 AP + AA-beta1 (내장 Wi-Fi, Claude, 2026-11-29)

- `payload/`에 `hmgapi.dl3-stock-ap-aa.zip`(DL3 Stock AP + AA 1.1.0-beta.1, NEMESIS 1.0.99.1)을 더 담습니다. CarPlay 1.0.2와 같은 hooks·레시피에 `"wifi": {"hotspot": true, "projection": true}`와 `system.features ["hmgapi.wifi"]`를 넣고 dl3ap0 규칙과 동글 설정을 뺀 서명 모드입니다(`tools/stock_ap_component.py`, 같은 키). rc10의 설치 검사는 칩이 꺼진 차에 `hotspot`만 셉니다.
- 내장 Wi-Fi 판단은 `Setup.builtInWifi()`가 HMG-API SystemCheck와 같은 파일로 합니다: `/sys/bus/sdio/devices`에 장치가 있거나 `/data/hmgapi/public/wifi-chip`이 있으면 seen, Broadcom 드라이버(`/system/wifi/bcmdhd.ko`, `fw_bcmdhd.bin`, `com.hkmc.software.wifi.module.xml`)만 있으면 unpowered, 둘 다 아니면 없음.
- `Plan.stock()`: 동글 패키지(LAN AP·CarPlay)가 있거나 저장한 선택(`setup` 설정의 `wifi_path`: `dongle`·`nochip`)이 있으면 동글 경로, 아니면 Stock AP + AA가 있거나 내장 Wi-Fi가 seen·unpowered일 때 내장 경로.
- 내장 경로: Stock AP + AA, 드라이브 홈, 연결 허용(`dl3-stock-ap-aa`), 다시 시작, 마지막에 ‘내장 Wi-Fi 확인’. 다시 시작 뒤 180초가 지나도 칩이 안 보이고 핫스팟 기능 파일이 있으면 ‘무선랜카드로 설치’(`nochip` 저장) → 동글 경로 첫 단계에서 Stock AP + AA를 제거(preuninstall이 engine remove + apply로 핫스팟 기능을 되돌림)하고 기존 순서대로 설치합니다. 연결 허용은 두 모드 중 이 경로의 것만 남깁니다(beta1만. beta2는 CarPlay + AA 하나라 연결 허용을 그대로 둡니다).
- 검사: `tests/stock_ap_engine.sh`(rc10 SDK 엔진으로 칩 없음·꺼짐·켜짐 차량에 설치·적용·제거, CI에서 실행), `PlanCheck`의 `stockAp()`.

## beta2: 패키지 분리 (Claude, 2026-11-29)

사용자 결정으로 beta1의 Stock AP + AA를 둘로 나눴습니다. 위 beta1 절의 패키지 이름은 beta1 기준입니다.
- `hmgapi.dl3-stock-ap`(DL3 Stock AP, NEMESIS 1.0.99.2): 코드 없는 HMG-API 모드. `mod.json`의 `wifi {hotspot, projection}`과 `hmgapi.wifi` 기능만 있고, LAN AP와 다른 핫스팟 패키지를 거부합니다.
- `hmgapi.k5-dl3-usb-carplay`(DL3 Wireless CarPlay + AA, NEMESIS 1.0.99.2 = 1.1.0-beta.2): 1.0.2의 코드 그대로. 1.0.2가 이미 실행 중에 AP를 고르고(DL3 USB 핫스팟, 없으면 HMG-API `Wifi.projectionAp`) 두 AP의 방화벽 규칙을 갖고 있어 설명·버전·의존성만 바꿨습니다. LAN AP 의존성을 빼고 beta1의 `hmgapi.dl3-stock-ap-aa`를 충돌로 넣었습니다. 같은 id·서명이라 1.0.1·1.0.2를 그 자리에서 업데이트합니다.
- 부품: `releases/dl3-components-1.1.0-beta.2/`(`tools/stock_ap_component.py`, CarPlay 1.0.1 키). LAN AP는 `releases/dl3-components-1.0.2/` 그대로.
- 내장 경로: Stock AP, CarPlay + AA, 드라이브 홈, 연결 허용(`k5-dl3-usb-carplay`), 다시 시작, 내장 Wi-Fi 확인. 칩이 없으면 Stock AP만 지우고 LAN AP를 넣습니다(CarPlay + AA·방화벽 유지).
- 첫 화면: 새 설치는 ‘순정 Wi-Fi 모듈 있음’/‘AX900mini 있음’(`wifi_path` `stock`/`dongle`), 위에 `Module Version`(SDIO vendor:device, 없으면 NONE).
- beta1 차량: `Setup.read()`가 `wifi_path=stock`을 저장하고, 첫 단계로 `hmgapi.dl3-stock-ap-aa`를 지운 뒤 나눠 설치합니다(다시 시작은 마지막 한 번).

## beta3: Android Auto TBT (Claude, 2026-11-30)

- `hmgapi.k5-dl3-usb-carplay` 1.1.0-beta.3(NEMESIS 1.0.99.3): Android Auto 길안내의 고속도로 진입·진출을 순정 번호(160~165)로 보내고, tbt_standard의 갈림 근거리를 순정 13·22.5°로 보냅니다(jmk-autoplay-hud 0.1.34 `Turns.aaFar`·`aaNear`, AGPL-3.0 규칙 이식). tbt_fit·항상 근거리는 설정 이름에 [카플레이 전용]을 붙였습니다. 소스는 lunenk/DL3HEV-Nemesis-CarPlay-TBT `claude/project-thread-ubsy45`, hooks.jar는 그 브랜치 CI 빌드입니다.
- 부품: `releases/dl3-components-1.1.0-beta.3/`(`tools/carplay_beta3_component.py`가 beta2 부품에서 hooks.jar·문구·버전만 바꿔 다시 서명). Stock AP는 beta2 그대로.
- 설치 앱 1.0.99.3(코드 13): beta2 CarPlay + AA(1.0.99.2)가 있으면 업데이트 단계를 넣습니다(`Plan.beta2Carplay`). Stock AP·드라이브 홈은 beta2 버전 그대로입니다.

## beta4: 계기판 속도를 CarPlay에 (Claude, 2026-11-30)

- `hmgapi.k5-dl3-usb-carplay` 1.1.0-beta.4(NEMESIS 1.0.99.4): 시험 설정 `pascd_display_speed`(기본 꺼짐, [카플레이 전용]). 켜면 DiPO가 CarPlay에 보내는 PASCD 문장의 속도(MICOM 차속)를 계기판 표시 속도(BCMService `getSpeed_KMHUnit`)로 바꿉니다. 켤 때마다 한 부팅만 동작합니다(사용자 안전 규칙). 소스는 lunenk/DL3HEV-Nemesis-CarPlay-TBT `claude/project-thread-48ydph`(`dipo/PascdSpeed.java`·`PascdWrap.java`·`PascdSentence.java`·`OneBoot.java`, 호스트 검사 `tools/pascd`), hooks.jar는 그 브랜치 CI 빌드입니다.
- 부품: `releases/dl3-components-1.1.0-beta.4/`(`tools/carplay_beta4_component.py`가 beta3 부품에서 hooks.jar·설정 하나·문구·버전만 바꿔 다시 서명). Stock AP는 beta2 그대로.
- 설치 앱 1.0.99.4(코드 14): beta2·beta3 CarPlay + AA(1.0.99.2, 1.0.99.3)가 있으면 업데이트 단계를 넣습니다(`Plan.betaCarplay`). USB는 통합 설치 1.0.99.3(코드 13)도 업데이트합니다.

## beta6: 드라이브 홈 1.1.0-beta.3, LAN AP 1.1.0-beta.1 (Claude, 2026-12-01)

- 드라이브 홈 1.1.0-beta.3(NEMESIS 1.0.99.3, 앱 코드 18): 런처 메뉴 ‘시동 안전 안내’(순정 ‘동의함’ 화면 자동 닫기, `local.hkmc.factory82`와 같은 `service call com.hkmc.factory 82`, 기본 끔). DL3-DriveHome의 서명 APK(`2851e9bb…`)를 그대로 `releases/drive-home-1.0.99.3/`에 넣었습니다. `Plan.legacyHome`에 1.0.99.2를 더했습니다.
- DL3 Wireless LAN AP 1.1.0-beta.1(NEMESIS 1.0.99.1): 검증된 동글(2분 유지 부팅 2회)은 다음 부팅부터 `sys.boot_completed`를 기다리지 않고 드라이버·AP를 켜고, 부팅 후 실시간 순정 값과 대조합니다. 빌드는 lunenk/DL3HEV-Nemesis-CarPlay-TBT `dl3-rc10/lan_ap_fast.py`(PR #23), 부품은 `releases/dl3-components-1.1.0-beta.6/`. 설치 앱은 같은 이름의 1.0.1을 그 자리에서 업데이트합니다(`Plan.HOTSPOT_STABLE`, `legacyHotspot`).
- 설치 앱 1.0.99.6(코드 16). USB는 통합 설치 1.0.99.5(코드 15)도 업데이트합니다. CarPlay + AA·Stock AP는 beta5 부품 그대로입니다.

## beta5: 차속 시험 설정 제거, TBT 문구 (Claude, 2026-11-30)

- `hmgapi.k5-dl3-usb-carplay` 1.1.0-beta.5(NEMESIS 1.0.99.5): beta4의 `pascd_display_speed`를 뺐습니다. 실차 시험에서 PASCD 속도는 계기판 값으로 바뀌었지만, CarPlay는 GPS가 없을 때(지하주차장)만 그 값을 보여 주고 바깥 도로에서는 아이폰 GPS 속도를 보여 줬습니다. DiPO 데이터 폴더에 남은 beta4 기록 파일(`app_hmgapi-pascd/one-boot`)은 DiPO가 시작할 때 지웁니다.
- CarPlay TBT 옆길 문구에 같은 뜻의 문구를 더했습니다: 고가차도·고가도로 × 좌측·우측·왼쪽·오른쪽, 지하차도 × 좌측·우측·왼쪽·오른쪽(`CpTurnsFit.DL3_SIDE_PHRASES`). 서로 반대 방향이 함께 있으면 휴대폰 기본 화살표를 그대로 씁니다.
- 소스는 lunenk/DL3HEV-Nemesis-CarPlay-TBT `claude/project-thread-48ydph`, hooks.jar는 그 브랜치 CI 빌드(`21da88f3…`)입니다.
- 부품: `releases/dl3-components-1.1.0-beta.5/`(`tools/carplay_beta5_component.py`가 beta4 부품에서 hooks.jar·문구·버전을 바꾸고 settings.json을 beta3 것으로 되돌려 다시 서명). Stock AP는 beta2 그대로.
- 설치 앱 1.0.99.5(코드 15): beta2~beta4 CarPlay + AA(1.0.99.2~1.0.99.4)가 있으면 업데이트 단계를 넣습니다(`Plan.betaCarplay`). USB는 통합 설치 1.0.99.4(코드 14)도 업데이트합니다.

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

## beta9: CarPlay + AA 1.1.0-beta.7 (Claude, 2026-12-01)

- CarPlay + AA 1.1.0-beta.7(1.0.99.7): 시동 후 CarPlay 자동 복귀(설정 `dl3_resume_carplay`, 기본 켬). 소스 lunenk/DL3HEV-Nemesis-CarPlay-TBT PR #26, 패키지 `tools/carplay_beta7_component.py`(이 저장소 PR #23). 부품은 `releases/dl3-components-1.1.0-beta.9/`(LAN AP·Stock AP는 beta.7 부품 그대로).
- 설치 앱 1.0.99.9(코드 19): CarPlay + AA beta.2~beta.6(HMG-API가 올린 1.0.98.6 포함)을 그 자리에서 beta.7로 업데이트. USB는 설치 앱 1.0.99.8(코드 18)도 업데이트. 드라이브 홈은 beta.8 그대로.
- 실차 미확인.

## beta8: HMG-API가 다시 올린 모드 항목 인식 (Claude, 2026-12-01)

실차 보고: beta7 설치 뒤 다시 시작하면 CarPlay + AA 행이 "설치된 버전 1.0.98.6은 이 설치본으로 변경할 수 없습니다"로 막혔습니다.
원인은 HMG-API 1.1.0의 NEMESIS 동기화(공개 소스 `core/runtime/java/hmgapi/engine/NemesisSync.java`)입니다. 부팅 때와 HMG-API 설치 뒤
`/data/hmgapi/mods`의 모드마다 `package-version`을 모드 버전에서 계산하는데(`-beta.N` → `.98.N`, `-rc.N` → `.99.N`), NEMESIS 목록의 값과 다르면
`nemesis install --update`로 HMG-API 자신의 작은 패키지(`depends="hmgapi@>=1.0"`, "listed here by HMG-API")로 바꿔 올립니다. 우리 패키지는
1.1.0-beta.N을 1.0.99.N으로 적어 왔으므로 1.1.0-beta.6(1.0.99.6)은 재시작 뒤 1.0.98.6이 됩니다. 1.17.1 조건(beta7)과는 관계없고, beta 패키지 모두에 있던 일입니다.

- `Plan.installedVersion`: `hmgapi.`으로 시작하는 항목이 `depends`에 `hmgapi@>=1.0`을 갖고 버전이 1.0.98.N이면 HMG-API의 목록으로 보고 우리 1.0.99.N으로 읽습니다(`syncedVersion`). CarPlay + AA는 이때 `hmgapi@>=1.0.99.10` 조건 대신 앱의 HMG-API 확인을 씁니다.
- 그런 항목 위에 업데이트하면 HMG-API의 `preuninstall.sh`는 아무것도 지우지 않고, 우리 패키지의 `postinstall.sh`가 모드를 업데이트합니다. 다음 부팅에 HMG-API가 다시 1.0.98.N으로 올리지만 앱은 같은 버전으로 봅니다.
- 드라이브 홈 1.1.0-beta.8(1.0.99.8, lunenk/DL3-DriveHome PR #19): beta.7은 HMG-API 버전을 차에 없는 `sed`·`head`로 읽어 우측 분할 화면 옵션을 켤 수 없었습니다.

## beta7: NEMESIS 1.17.1 미만 설치 거부 (Claude, 2026-12-01)

사용자 지시("NEMESIS 1.16에서는 절대 설치되면 안 됨")로 `dl3.setup`과 `payload/`의 네 패키지 모두 `depends` 맨 앞에 `usb-handler@>=1.17.1`을 넣었습니다.
NEMESIS의 `usb-handler` 패키지 버전은 NEMESIS 버전과 같고(공개 소스 `USB_HANDLER_META`), 1.16.7~1.16.9도 `depends` 버전을 비교하므로
1.16은 exit 22(`dep-version`)로 거부합니다. NEMESIS 공식 패키지도 같은 방식(`usb-handler@>=1.17`)을 씁니다. USB(`start-setup.sh`)와 앱(`Plan.first`)의 1.17.1 확인은 그대로입니다.

- CarPlay + AA 1.1.0-beta.6(1.0.99.6), Stock AP 1.1.0-beta.3(1.0.99.3): beta5·beta2의 코드에 조건·버전·문구만 바꿔 같은 키로 서명(`tools/nemesis_min_beta7_component.py`).
- LAN AP 1.1.0-beta.3(1.0.99.3): lunenk/DL3HEV-Nemesis-CarPlay-TBT PR #25(beta.2 우선순위 수정 + 조건). 드라이브 홈 1.1.0-beta.7(1.0.99.7): lunenk/DL3-DriveHome PR #17·#18(우측 분할 화면은 HMG-API판, 시동 안전 안내 더 빨리 닫기).
- `build_setup.py`는 다섯 패키지 어느 하나라도 조건이 없으면 USB를 만들지 않습니다. 앱은 LAN AP beta.1·beta.2, Stock AP beta.2, CarPlay + AA beta5, 드라이브 홈 beta.3~beta.6을 그 자리에서 업데이트합니다.

## 실차 확인이 필요한 것

- 앱 UID에서 `nemesis queue add`·`root -c`가 실제로 root로 도는지(문서상 "Any UID")
- 대기열 설치 중 NEMESIS 알림·재부팅 카운트다운과 이 화면의 진행 표시가 겹치는 모양
- HMG-API rc8인 차에서 USB를 꽂았을 때 안내 창이 뜨고 설치가 취소되는지
- 직접 HMG-API 1.1.0 설치 뒤 NEMESIS 1.17.1 업데이트, 이어서 이 USB 설치
- rc10·1.1.0 차에서 CarPlay 1.0.1 → 1.0.2 업데이트
- `hmgapi.json` 병합 뒤 Apply changes와 재부팅, 무선 CarPlay 연결
- 순정 AP + AA-beta1: 내장 Wi-Fi 차량에서 칩 판단·핫스팟 켜짐·무선 CarPlay와 Android Auto 연결, 내장 Wi-Fi가 없는 차량에서 ‘무선랜카드로 설치’ 전환
