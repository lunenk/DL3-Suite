# DL3 Suite 1.1.0-beta.7 (Stock AP · CarPlay + AA, 시험판)

Claude(Anthropic)가 2026-12-01에 만든 시험판입니다. beta2~beta6 위에 업데이트합니다. **실차에서 아직 확인하지 않았습니다.**

| 파일 | SHA-256 |
| --- | --- |
| `DL3-Setup-StockAP-AA-beta7-USB.zip` (통합 설치 USB) | `ddbc72af8f4078640eb73a59cb3e650e8dc0042ea38fa119217652e887fc15f0` |

## beta6에서 바뀐 것

- **NEMESIS 1.16에서는 설치되지 않습니다.** 통합 설치(`dl3.setup`)와 들어 있는 네 패키지 모두 `depends` 맨 앞에 `usb-handler@>=1.17.1`을 넣었습니다.
  - NEMESIS의 `usb-handler` 패키지 버전은 NEMESIS 버전과 같습니다(공개 소스 `USB_HANDLER_META`). NEMESIS 1.16.7~1.16.9도 `depends`의 버전 조건을 비교하므로, 패키지 ZIP을 USB 목록이나 다른 경로로 따로 설치하려 해도 `dep-version`(exit 22)으로 거부됩니다. `--accept-risk`로도 넘길 수 없습니다. NEMESIS 공식 패키지도 같은 방식(`usb-handler@>=1.17`)을 씁니다.
  - USB(`start-setup.sh`)와 설치 앱이 NEMESIS 버전을 먼저 읽어 1.17.1 미만이면 멈추는 기존 확인은 그대로입니다.
- **DL3 Wireless CarPlay + AA 1.1.0-beta.5 → 1.1.0-beta.6**, **DL3 Stock AP 1.1.0-beta.2 → 1.1.0-beta.3:** 위 조건만 바뀌었습니다. 코드(hooks.jar, 레시피, 파일)는 같은 바이트이고 같은 키로 서명했습니다.
- **DL3 Wireless LAN AP 1.1.0-beta.1 → 1.1.0-beta.3:** beta.2 수정(첫 AP가 켜지면 hostapd·dnsmasq를 보통 우선순위로 되돌림, beta.1에서는 주행 내내 CarPlay보다 앞섬)과 위 조건.
- **드라이브 홈 1.1.0-beta.3 → 1.1.0-beta.6** ([릴리스](https://github.com/lunenk/DL3-DriveHome/releases/tag/v1.1.0-beta.6))**:** 런처 메뉴 ‘우측 분할 화면’(Split Screen Blocker HMG-API판 설치·제거, 기본 끔)과 위 조건. 드라이브 홈 설치에는 HMG-API가 필요 없고, 옵션을 켤 때만 HMG-API 1.1.0을 확인해 없으면 이유와 함께 안내합니다.
- **통합 설치 앱 1.0.99.7(코드 17):** 위 패키지의 이전 시험판을 그 자리에서 업데이트하는 단계를 보여 줍니다(LAN AP 1.0.1·beta.1·beta.2, Stock AP beta.2, CarPlay + AA 1.0.1~beta.5, 드라이브 홈 beta.5 이하). USB는 통합 설치 1.0.99.6(beta6, 코드 16)도 업데이트합니다.

## 들어 있는 것

| 패키지 | 버전 | 비고 |
| --- | --- | --- |
| DL3 통합 설치 | 1.1.0-beta.7 (NEMESIS 1.0.99.7, 앱 코드 17) | NEMESIS 1.17.1 조건 |
| DL3 Stock AP (`hmgapi.dl3-stock-ap`) | 1.1.0-beta.3 (NEMESIS 1.0.99.3) | 조건만 |
| DL3 Wireless LAN AP | 1.1.0-beta.3 (NEMESIS 1.0.99.3) | 우선순위 수정 + 조건 |
| DL3 Wireless CarPlay + AA (`hmgapi.k5-dl3-usb-carplay`) | 1.1.0-beta.6 (NEMESIS 1.0.99.6) | 조건만 |
| 드라이브 홈 | 1.1.0-beta.6 (NEMESIS 1.0.99.6, 앱 코드 21) | 우측 분할 화면 옵션(HMG-API판) + 조건 |

필요한 것: HMG-API 1.1.0 이상(1.1.0-rc.10 가능), NEMESIS 1.17.1 이상. 대상: 국내형 K5 DL3 계열 260902.

## 검사한 것

- `build_setup.py`: 다섯 패키지 모두 `usb-handler@>=1.17.1`이 없으면 USB를 만들지 않습니다.
- 설치 앱 단계 판단 535개, USB 스크립트·패키지 설명 검사, rc10 엔진으로 CarPlay + AA beta6·Stock AP beta3 설치 검사(CI).
- 근거: NEMESIS 공개 소스 v1.16.7·v1.16.9·v1.17.1·v1.17.2의 `meta.c`(`dep_spec_match`, `meta_deps_unmet`)와 `pkg.c`(`USB_HANDLER_META`). 실제 1.16 헤드유닛에서는 확인하지 않았습니다.

## 실차에서 확인할 것

- NEMESIS 1.17.1·1.17.2 차에서 beta6 → beta7 USB·앱 업데이트와 각 패키지 업데이트가 평소처럼 되는지
- (가능하면) NEMESIS 1.16 차에서 패키지 ZIP을 넣었을 때 의존성 오류로 거부되는지
- LAN AP: AP가 켜진 뒤 hostapd·dnsmasq 우선순위가 0인지, CarPlay 느려짐이 줄었는지
- 드라이브 홈: ‘우측 분할 화면’ 숨기기 설치·제거(HMG-API판)
