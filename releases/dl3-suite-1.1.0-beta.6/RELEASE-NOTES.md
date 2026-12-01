# DL3 Suite 1.1.0-beta.6 (Stock AP · CarPlay + AA, 시험판)

Claude(Anthropic)가 2026-12-01에 만든 시험판입니다. beta2~beta5 위에 업데이트합니다. **이번에 바뀐 두 패키지는 실차에서 아직 확인하지 않았습니다.**

| 파일 | SHA-256 |
| --- | --- |
| `DL3-Setup-StockAP-AA-beta6-USB.zip` (통합 설치 USB) | `1f3abff3d5b0603d003dd38d7300c0eef2fb4056e8de0cbfdfd6bf3a9b670b3f` |

## beta5에서 바뀐 것

- **드라이브 홈 1.1.0-beta.2 → 1.1.0-beta.3** ([릴리스](https://github.com/lunenk/DL3-DriveHome/releases/tag/v1.1.0-beta.3))
  - 시계를 길게 눌러 여는 런처 메뉴에 **시동 안전 안내**를 추가했습니다. **자동으로 닫기**를 고르면 시동 때마다 나오는 순정 안전 안내(‘동의함’) 화면을 닫습니다. 기본은 **직접 ‘동의함’ 누르기**(순정 그대로)입니다.
  - 닫는 방법은 NEMESIS 스토어 패키지 `local.hkmc.factory82`와 같습니다(NEMESIS root로 `service call com.hkmc.factory 82`, 부팅·화면 켜짐·QuickBoot 복귀마다 한 번). 그 패키지가 이미 설치되어 있으면 드라이브 홈은 호출하지 않습니다.
  - 82번 호출은 공개 문서가 없는 순정 기능이고 되돌리는 호출은 알려져 있지 않습니다. 옵션을 끄면 다음 시동부터 호출하지 않습니다.
- **DL3 Wireless LAN AP 1.0.1 → 1.1.0-beta.1** (무선랜카드 경로 전용, 내장 Wi-Fi 차량과는 관계없음)
  - 같은 동글이 CarPlay 연결을 2분 이상 유지한 부팅이 2번 쌓이면, 다음 부팅부터 Android 부팅 완료를 기다리지 않고 드라이버를 올리고 순정 설정 파일의 SSID·암호와 마지막으로 성공한 채널로 AP를 켭니다. Android가 올라오면 실시간 순정 값과 대조해 다르면 새 값으로 다시 켭니다.
  - 검증된 AX900mini는 AP가 켜진 뒤 2분 안에 시동을 끈 경우 다음 부팅에서 재장착을 요구하지 않습니다(3번 연속이면 요구).
  - 핫스팟 서비스는 첫 AP가 켜질 때까지 우선순위를 높여(nice -10) 실행합니다.
- **통합 설치 앱 1.0.99.6(코드 16):** LAN AP 1.0.1이 있으면 1.1.0-beta.1 업데이트 단계, 드라이브 홈 1.1.0-beta.2 이하가 있으면 1.1.0-beta.3 업데이트 단계를 보여 줍니다. USB는 통합 설치 1.0.99.5(beta5, 코드 15)도 업데이트합니다.
- DL3 Wireless CarPlay + AA 1.1.0-beta.5와 DL3 Stock AP 1.1.0-beta.2는 beta5와 같은 파일입니다.

## 들어 있는 것

| 패키지 | 버전 | 비고 |
| --- | --- | --- |
| DL3 통합 설치 | 1.1.0-beta.6 (NEMESIS 1.0.99.6, 앱 코드 16) | LAN AP·드라이브 홈 업데이트 단계 |
| DL3 Stock AP (`hmgapi.dl3-stock-ap`) | 1.1.0-beta.2 (NEMESIS 1.0.99.2) | 변경 없음 |
| DL3 Wireless LAN AP | 1.1.0-beta.1 (NEMESIS 1.0.99.1) | 검증된 동글 빠른 연결 |
| DL3 Wireless CarPlay + AA (`hmgapi.k5-dl3-usb-carplay`) | 1.1.0-beta.5 (NEMESIS 1.0.99.5) | 변경 없음 |
| 드라이브 홈 | 1.1.0-beta.3 (NEMESIS 1.0.99.3, 앱 코드 18) | 시동 안전 안내 옵션 |

필요한 것: HMG-API 1.1.0 이상(1.1.0-rc.10 가능), NEMESIS 1.17.1 이상. 대상: 국내형 K5 DL3 계열 260902.

## 검사한 것

- 드라이브 홈: DL3-DriveHome PR #13의 서명 APK(인증서 `2851e9bb…`)를 그대로 넣었습니다. 통합 USB 안의 드라이브 홈은 설명 문구만 다르고 APK는 단독판과 같은 바이트입니다(패키지 설명 검사).
- LAN AP: lunenk/DL3HEV-Nemesis-CarPlay-TBT PR #23의 패키지(`b2b8327b…`)를 그대로 넣었습니다. 그 저장소에서 1.0.1 재빌드 대조와 빠른 시작 검사를 통과했습니다.
- 설치 앱 단계 판단 518개(LAN AP 1.0.1 → beta1, 드라이브 홈 beta.1·beta.2 → beta.3 포함), USB 스크립트·패키지 설명 검사, rc10 엔진 패키지 설치 검사(CI).
- 실차: 아직 확인하지 않았습니다.

## 실차에서 확인할 것

- 드라이브 홈 ‘시동 안전 안내’를 켠 뒤 시동·화면 켜짐·QuickBoot 복귀에서 ‘동의함’ 화면이 닫히는지
- LAN AP: 업데이트 후 CarPlay 2분 이상 유지 부팅 2번 → 세 번째 부팅에 상태 화면 ‘순정 설정’ 줄이 `빠른 시작 적용 chN` → `빠른 시작 확인 chN`으로 바뀌는지, 연결 시간이 줄었는지, 부팅 중 켠 AP가 Android 부팅 뒤에도 유지되는지
- beta5 → beta6 USB·앱 업데이트
