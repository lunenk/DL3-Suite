# DL3 Suite 1.1.0-beta.3 (Stock AP · CarPlay + AA, 시험판)

Claude(Anthropic)가 2026-11-30에 만든 시험판입니다. beta2 위에 업데이트합니다. **실차 확인 전**입니다.

| 파일 | SHA-256 |
| --- | --- |
| `DL3-Setup-StockAP-AA-beta3-USB.zip` (통합 설치 USB) | `157be21f29b2ac788499c40fe9a2d379e51065a100301ac1852f24a2882778a1` |

## beta2에서 바뀐 것

- **Android Auto 계기판 고속도로 그림:** AA 길안내의 고속도로 진입·진출 그림을 국내 순정 번호로 보냅니다. 진입 오른쪽·왼쪽·방향 없음 161·162·160, 진출 164·165·163입니다. 업스트림은 미국 번호 173·174·172와 81·82·86을 보냈고, 국내 계기판에서 81·82는 고가·지면 분기 그림입니다. 계기판의 다음 회전 목록에도 같은 번호를 씁니다.
- **Android Auto 갈림 근거리(설정 tbt_standard를 켰을 때):** 갈림을 Y자(25)가 아니라 순정처럼 회전 지점 13, 22.5°/337.5°, 다른 길 표시(오른쪽 3, 왼쪽 16386)로 보냅니다. CarPlay 쪽 갈림과 같은 값입니다(니로 순정 주행 기록 근거).
  - 위 두 가지는 jmk-autoplay-hud 0.1.34의 `Turns.aaFar`·`aaNear`(JMK-labs, AGPL-3.0) 규칙을 옮긴 것입니다.
- **설정 문구:** ‘TBT 순정 내비 방식 표시’(tbt_fit)와 ‘TBT 항상 근거리 화면’에 **[카플레이 전용]**을 붙였습니다. Android Auto에는 이 두 설정이 구현되어 있지 않습니다. Android Auto의 근거리 큰 그림은 tbt_standard(기본 꺼짐)로 켜며, CarPlay와 달리 tbt_fit과 관계없이 동작합니다.
- 통합 설치 1.0.99.2(beta2, 코드 12)가 있는 차량은 USB가 1.0.99.3(코드 13)으로 업데이트하고, 앱이 CarPlay + AA 1.1.0-beta.2를 1.1.0-beta.3으로 업데이트합니다(같은 서명).

## 들어 있는 것

| 패키지 | 버전 | 비고 |
| --- | --- | --- |
| DL3 통합 설치 | 1.1.0-beta.3 (NEMESIS 1.0.99.3, 앱 코드 13) | beta2 CarPlay + AA 업데이트 단계 추가 |
| DL3 Stock AP (`hmgapi.dl3-stock-ap`) | 1.1.0-beta.2 (NEMESIS 1.0.99.2) | 변경 없음 |
| DL3 Wireless LAN AP | 1.0.1 | 변경 없음 |
| DL3 Wireless CarPlay + AA (`hmgapi.k5-dl3-usb-carplay`) | 1.1.0-beta.3 (NEMESIS 1.0.99.3) | Android Auto TBT만 바뀜. CarPlay 코드는 같음 |
| 드라이브 홈 | 1.1.0-beta.2 (NEMESIS 1.0.99.2, 앱 코드 17) | 변경 없음 |

필요한 것: HMG-API 1.1.0 이상(1.1.0-rc.10 가능), NEMESIS 1.17.1 이상. 대상: 국내형 K5 DL3 계열 260902.

## Android Auto 계기판 안내가 켜지는 조건

AA 계기판 안내는 차량의 `libautoreceiver_infobank.so`가 모드가 아는 판일 때만 켜집니다. 모드는 48ee793a 등 3종을 압니다. JMK의 공개 자료(jmk-autoplay-hud `patches/dl3hev/stock`, `bycode/krb`)에는 DL3HEV22·DL3·DL322 260902의 이 라이브러리가 48ee793a로 적혀 있습니다. 그래서 beta2 노트의 "안 될 가능성이 큼"과 달리 DL3 국내형에서도 켜질 것으로 봅니다. 차에서 확인한 것은 아닙니다.

## 검사한 것 (실차 아님)

- CarPlay + AA 소스: lunenk/DL3HEV-Nemesis-CarPlay-TBT `claude/project-thread-ubsy45`(`AaTurns.java`). CI가 HMG-API rc10 SDK로 hooks.jar `75d5d156…`을 빌드했고, 같은 CI가 beta2 소스를 다시 빌드해 beta2 hooks.jar `960a8534…`와 같은 바이트가 나오는 것을 확인했습니다. 따라서 beta2와 다른 점은 AaTurns 변경뿐입니다.
- AA 호스트 검사 95개, CarPlay(cpturnsfit 등) 호스트 검사, rc10 엔진 패키지 설치 검사를 통과했습니다.
- 설치 앱 단계 판단 483개(beta2 → beta3 업데이트 포함), USB 스크립트·패키지 설명 검사.

## 실차에서 확인할 것

- Android Auto 길안내 중 고속도로 진입·진출 때 계기판·HUD 그림
- tbt_standard를 켰을 때 AA 갈림 근거리 그림
- beta2 → beta3 USB·앱 업데이트
