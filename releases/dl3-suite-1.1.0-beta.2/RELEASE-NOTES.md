# DL3 Suite 1.1.0-beta.2 (Stock AP · CarPlay + AA, 시험판)

Claude(Anthropic)가 2026-11-29에 만든 시험판입니다. beta1을 대신합니다. **실차 확인 전**입니다.

| 파일 | SHA-256 |
| --- | --- |
| `DL3-Setup-StockAP-AA-beta2-USB.zip` (통합 설치 USB) | `175385fa5a58f817a23aa75f88a4de4e63037d6a07ab0f80576684cfee11833f` |
| `DL3-DriveHome-1.0.99.2-USB.zip` (드라이브 홈 단독 USB, [DL3-DriveHome v1.1.0-beta.2](https://github.com/lunenk/DL3-DriveHome/releases/tag/v1.1.0-beta.2)) | `7b4ff4c89ab8061c98c9c8e1d750dbc38a657588eb545cf3de82059aee3fbaaf` |

## beta1에서 바뀐 것

- **패키지 분리:** beta1의 DL3 Stock AP + AA 하나를 둘로 나눴습니다. 내장 Wi-Fi를 켜는 **DL3 Stock AP**(코드 없는 HMG-API 모드)와, 무선랜카드·내장 Wi-Fi 어느 쪽이든 같이 쓰는 **DL3 Wireless CarPlay + AA**입니다. 실차 버그 제보를 받을 때 AP 문제와 CarPlay·AA 문제를 나눠 볼 수 있습니다.
  - CarPlay + AA는 CarPlay 1.0.2와 같은 코드입니다(같은 서명 키, 같은 패키지 id). 1.0.2가 이미 실행 중에 AP를 고르고(무선랜카드 AP, 없으면 HMG-API의 프로젝션 AP) 두 AP의 방화벽 규칙을 갖고 있어서, 설명·버전과 LAN AP 의존성만 바꿨습니다. 1.0.1·1.0.2 사용자는 앱에서 그대로 업데이트됩니다.
  - 칩이 없어 무선랜카드로 바꿀 때 Stock AP만 지우고 LAN AP를 넣습니다. CarPlay + AA, 드라이브 홈, 연결 허용은 그대로입니다.
  - beta1 차량은 앱 첫 단계가 ‘이전 시험판 제거’이고, 이어서 Stock AP와 CarPlay + AA를 설치합니다. 다시 시작은 마지막에 한 번입니다.
- **버튼 문구:** ‘매니저’ 버튼을 ‘NEMESIS 매니저로 돌아가기’로 바꿨습니다.
- **처음 화면에서 설치 방법 선택:** 새로 설치하면 ‘순정 Wi-Fi 모듈 있음’과 ‘AX900mini 있음’ 중 하나를 고릅니다. 버튼 위에 앱이 읽은 Wi-Fi 모듈 정보(엔지니어링 모드의 Module Version처럼 표시. 앱이 SDIO에서 칩을 확인하고, 없으면 NONE)가 나옵니다. 모듈이 보이면 ‘Wi-Fi 모듈을 찾았습니다.’, 드라이버만 있으면 ‘차량의 Wi-Fi 모듈이 NONE 입니다. 시도는 가능하지만 실패할 수 있습니다.’가 나오고, 드라이버가 없으면 ‘AX900mini 있음’만 나옵니다. 엔지니어링 모드의 Wi-Fi 모듈 값과 같은 출처인지는 아직 확인하지 못했습니다.
- **실패 원인 안내:** 내장 Wi-Fi를 켜지 못하면(다시 시작 3분 뒤에도 모듈 none, 또는 HMG-API의 설치 거부) 원인을 보여 주고 AX900mini를 구매한 뒤 ‘무선랜카드로 설치’를 누르라고 안내합니다.
- **기존 무선랜카드 사용자 판단을 넓힘:** 지금의 LAN AP·CarPlay뿐 아니라 예전 시험판의 USB 핫스팟(usbwifi.hotspot, k5dl3.usbap.sync)이나 예전 k5-dl3 CarPlay·TBT가 있는 차량도 내장 Wi-Fi 검사 없이 무선랜카드 경로로 갑니다.
- **다른 핫스팟 패키지와 함께 설치되지 않음:** DL3 Stock AP 1.1.0-beta.2는 다른 핫스팟 패키지(jmk-wifi, korea.projection, stock.hotspot 등)가 있으면 설치를 거부합니다(NEMESIS 의존성과 HMG-API 충돌 목록, 같은 키로 재서명). 앱은 지울 항목의 이름을 보여 줍니다.
- **HMG-API 훅 확인 안내:** 시작 화면, 다시 시작 안내, 설치 완료 화면에 “HMG-API 앱을 열어 위쪽에 ‘Hooks on’이 보이는지 확인”을 넣었습니다. 설치 앱이 훅 상태를 직접 읽을 수는 없습니다.
- **‘내장 Wi-Fi 확인’ 표시:** 설치하기 전부터 완료로 보이던 것을, 설치가 끝난 뒤에 체크되게 바꿨습니다.
- **드라이브 홈 1.1.0-beta.2:** ‘Wi-Fi 표시’를 고르기 전에는, 내장 칩이 보여도 무선랜카드 AP 서비스가 상태를 알려 오면 ‘동글 AP’로 시작합니다.
- **USB 안내문:** 내장 Wi-Fi 설치 순서와 설치가 막힐 때의 대처를 번호 매긴 절로 정리했습니다.
- 통합 설치 1.0.99.1(beta1, 코드 11)이 있는 차량도 USB가 1.0.99.2(코드 12)로 업데이트합니다.

## 들어 있는 것

| 패키지 | 버전 | 비고 |
| --- | --- | --- |
| DL3 통합 설치 | 1.1.0-beta.2 (NEMESIS 1.0.99.2, 앱 코드 12) | 내장 Wi-Fi 확인, 없으면 무선랜카드 설치로 전환 |
| DL3 Stock AP (`hmgapi.dl3-stock-ap`) | 1.1.0-beta.2 (NEMESIS 1.0.99.2) | 내장 Wi-Fi용. 코드 없음(HMG-API에 내장 Wi-Fi만 요청), CarPlay와 같은 서명 키 |
| DL3 Wireless LAN AP | 1.0.1 | 무선랜카드용, 변경 없음 |
| DL3 Wireless CarPlay + AA (`hmgapi.k5-dl3-usb-carplay`) | 1.1.0-beta.2 (NEMESIS 1.0.99.2) | 두 방식 공통. CarPlay 1.0.2와 같은 코드, 같은 서명 키, LAN AP 의존성 없음 |
| 드라이브 홈 | 1.1.0-beta.2 (NEMESIS 1.0.99.2, 앱 코드 17) | ‘Wi-Fi 표시’ 선택, 쉬운 상태 문구 |

필요한 것: HMG-API 1.1.0 이상(1.1.0-rc.10 가능), NEMESIS 1.17.1 이상. 대상: 국내형 K5 DL3 계열 260902.

## 설치 흐름

1. **어느 쪽으로 설치할지 정하기:** 새로 설치하면 처음 화면에서 사용자가 고릅니다.
   - LAN AP나 예전 시험판 핫스팟이 있으면 무선랜카드 경로, beta1의 Stock AP + AA나 Stock AP가 있으면 내장 Wi-Fi 경로로 묻지 않고 갑니다.
   - ‘순정 Wi-Fi 모듈 있음’은 내장 Wi-Fi 칩이 보이거나 Broadcom 드라이버가 있을 때만 나옵니다.
2. **내장 Wi-Fi 경로:** DL3 Stock AP, DL3 Wireless CarPlay + AA, 드라이브 홈, 연결 허용 → 다시 시작(1회) → 3분쯤 뒤 앱에서 ‘내장 Wi-Fi 확인’. 칩은 HMG-API가 핫스팟 기능을 켠 뒤 다시 시작해야 나타나서, 켜는 재시작과 CarPlay·AA가 올라오는 재시작을 한 번으로 묶었습니다.
3. **칩이 없을 때:** 펌웨어에 따라 드라이버만 있고 칩은 없을 수 있습니다. 3분이 지나도 칩이 안 보이면 앱이 원인을 보여 줍니다. AX900mini를 구매한 뒤 ‘무선랜카드로 설치’를 누릅니다. Stock AP를 지우고(HMG-API가 핫스팟 기능을 되돌림) 중간 재시작 없이 LAN AP를 넣은 뒤, 마지막에 한 번 다시 시작합니다. CarPlay + AA는 그대로 씁니다.
4. **처음부터 무선랜카드로:** 처음 화면에서 ‘AX900mini 있음’을 누릅니다. 무선랜카드용 패키지를 넣기 전에는 ‘내장 Wi-Fi로 설치’로 되돌릴 수 있습니다.
5. **기존 사용자:** 무선랜카드용 패키지가 이미 있는 차량(통합 설치 1.0.1~1.0.3 사용자)은 같은 순서이고, CarPlay가 CarPlay + AA 1.1.0-beta.2로, 드라이브 홈이 1.1.0-beta.2로 업데이트됩니다.

## Android Auto에서 되는 것과 안 되는 것

| 기능 | Android Auto | 이유 |
| --- | --- | --- |
| 무선 연결(내장 Wi-Fi) | 될 것으로 예상, 실차 미확인 | 업스트림 Wireless CarPlay + AA 2.2.0의 순정 Wi-Fi 경로 그대로. 업스트림도 K5 국내형은 실차 미확인 |
| 계기판·HUD 회전 안내(TBT) | 안 될 가능성이 큼 | AA 계기판 안내는 `libautoreceiver_infobank.so`가 알려진 3종일 때만 켜짐. DL3 국내형은 해시를 모름 → 꺼지고 순정 내비가 계기판을 씀 |
| tbt_fit, 항상 근거리(dl3_always_near) | CarPlay만 | CarPlay TBT 경로에만 있는 설정 |
| 재생 정보(now_playing), 별점 팝업 건너뛰기, Bridge, 오디오(AAC) | CarPlay만 | CarPlay 쪽 후킹 |
| AA 방화벽(aa_firewall) | 기본 꺼짐 | 업스트림 기준 아이오닉 6에서만 필요. AA가 연결되지 않으면 HMG-API 설정에서 켜 볼 것 |
| 무선랜카드(동글) 경로의 AA | 시험한 적 없음 | 같은 패키지라 AA 코드도 들어 있지만, 지금까지 실차 확인은 CarPlay만 |

## 검사한 것 (실차 아님)

- HMG-API rc10 SDK 엔진(호스트 모드)으로 가짜 DL3HEV22에 Stock AP·CarPlay + AA 설치·적용·제거: 드라이버 없음은 Stock AP를 거부하고 CarPlay + AA는 무선랜카드 AP 규칙으로 설치, 칩 꺼짐·켜짐은 둘 다 설치되고 핫스팟 기능 파일·프로젝션 AP 요청·내장 AP 방화벽 규칙이 생기며, Stock AP를 지우면 핫스팟 기능만 사라지고 CarPlay + AA는 남음(37개 통과).
- 프로젝션 AP는 어느 모드가 요청했든 HMG-API가 켜고 CarPlay가 붙을 수 있음을 HMG-API rc10 코드에서 확인(실차 아님).
- 설치 앱 단계 판단 478개(beta1 차량 이전 포함), USB 스크립트(beta1 → beta2 업데이트 포함)·패키지 설명 검사 통과.
- 드라이브 홈: JVM 검사와 웹 미리보기 검사 통과.

## 실차에서 확인할 것

- 내장 Wi-Fi 차량: 칩 판단, 다시 시작 후 핫스팟 켜짐, 무선 CarPlay와 Android Auto 연결, 드라이브 홈 ‘순정 AP’ 표시
- 드라이버만 있고 칩이 없는 차량: 핫스팟 기능을 켠 채 다시 시작해도 부팅·순정 기능에 문제가 없는지, ‘무선랜카드로 설치’ 전환 후 LAN AP·CarPlay 정상 동작
- 통합 설치 1.0.3·1.0.99.1 → 1.0.99.2 USB 업데이트, beta1 Stock AP + AA → Stock AP + CarPlay + AA 이전
- 나눈 뒤에도 CarPlay + AA가 Stock AP의 프로젝션 AP에 붙는지
