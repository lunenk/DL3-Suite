# DL3 Suite 1.1.0-beta.8 (Stock AP · CarPlay + AA, 시험판)

Claude(Anthropic)가 2026-12-01에 만든 시험판입니다. beta2~beta7 위에 업데이트합니다. **실차에서 아직 확인하지 않았습니다.**

| 파일 | SHA-256 |
| --- | --- |
| `DL3-Setup-StockAP-AA-beta8-USB.zip` (통합 설치 USB) | `34a7919b27f908a6c70a54be0f4ffa81778a01709ae576e8b7d727ea9e0d8284` |

## beta7에서 바뀐 것

- **통합 설치 앱이 CarPlay + AA를 ‘설치된 버전 1.0.98.6은 이 설치본으로 변경할 수 없습니다’로 막던 문제를 고쳤습니다.**
  - 원인: HMG-API 1.1.0은 부팅 때와 HMG-API 설치 뒤, 자기가 설치한 모드를 NEMESIS 목록에 자기 형식으로 다시 올립니다(공개 소스 `NemesisSync.java`). 이때 1.1.0-beta.N을 1.0.98.N으로 적는데, 우리 패키지는 1.0.99.N을 써 왔습니다. 그래서 CarPlay + AA 1.1.0-beta.6(1.0.99.6)은 다시 시작한 뒤 NEMESIS 매니저에 1.0.98.6, "listed here by HMG-API"로 보입니다. Stock AP도 같습니다.
  - beta7의 NEMESIS 1.17.1 조건과는 관계없습니다. 이전 시험판에도 있던 일입니다.
  - 수정: 앱이 HMG-API가 올린 1.0.98.N 항목을 우리 1.0.99.N과 같은 버전으로 읽습니다. 이미 beta.6이면 ‘완료’, 이전 시험판이면 업데이트로 표시합니다. 패키지와 기능은 그대로이고, NEMESIS 매니저의 1.0.98.6 표시는 HMG-API가 하는 것이라 계속 보입니다.
- **드라이브 홈 1.1.0-beta.7 → 1.1.0-beta.8:** beta.7이 HMG-API 1.1.0을 인식하지 못해 우측 분할 화면 숨기기를 켤 수 없던 문제를 고쳤습니다(차에 없는 `sed`·`head`를 쓰던 버전 확인).
- **통합 설치 앱 1.0.99.8(코드 18):** USB는 1.0.99.7(beta7, 코드 17)도 업데이트합니다.

## 들어 있는 것

| 패키지 | 버전 | 비고 |
| --- | --- | --- |
| DL3 통합 설치 | 1.1.0-beta.8 (NEMESIS 1.0.99.8, 앱 코드 18) | HMG-API 등록 항목 인식 |
| DL3 Stock AP (`hmgapi.dl3-stock-ap`) | 1.1.0-beta.3 (NEMESIS 1.0.99.3) | beta7과 같음 |
| DL3 Wireless LAN AP | 1.1.0-beta.3 (NEMESIS 1.0.99.3) | beta7과 같음 |
| DL3 Wireless CarPlay + AA (`hmgapi.k5-dl3-usb-carplay`) | 1.1.0-beta.6 (NEMESIS 1.0.99.6) | beta7과 같음 |
| 드라이브 홈 | 1.1.0-beta.8 (NEMESIS 1.0.99.8, 앱 코드 23) | HMG-API 버전 인식 수정 |

모든 패키지에 NEMESIS 1.17.1 이상 조건(`usb-handler@>=1.17.1`)이 있습니다. 필요한 것: HMG-API 1.1.0 이상(1.1.0-rc.10 가능), NEMESIS 1.17.1 이상. 대상: 국내형 K5 DL3 계열 260902.

## 검사한 것

- 설치 앱 단계 판단 556개(HMG-API가 올린 1.0.98.6·1.0.98.5 CarPlay + AA, 1.0.98.3·1.0.98.2 Stock AP 포함), USB 스크립트·패키지 설명 검사.

## 실차에서 확인할 것

- beta7 → beta8 USB 업데이트 뒤 통합 설치 앱에서 CarPlay + AA 행이 ‘완료’로 보이는지
- 드라이브 홈: HMG-API 1.1.0 차에서 ‘우측 분할 화면’ 숨기기 설치·제거
