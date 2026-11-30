# DL3 Suite 1.1.0-beta.5 (Stock AP · CarPlay + AA, 시험판)

Claude(Anthropic)가 2026-11-30에 만든 시험판입니다. beta2·beta3·beta4 위에 업데이트합니다.

| 파일 | SHA-256 |
| --- | --- |
| `DL3-Setup-StockAP-AA-beta5-USB.zip` (통합 설치 USB) | `a94ff494e33f3cc40706771b4892ec858dc93eb260cf3016de4906f4d120506a` |

## beta4에서 바뀐 것

- **CarPlay TBT 문구:** 같은 뜻의 문구도 순정 그림으로 바꿉니다.
  - 고가차도·고가도로 + 좌측·우측·왼쪽·오른쪽 → 고가 옆길 그림(43번)
  - 지하차도 + 좌측·우측·왼쪽·오른쪽 → 지하차도 옆길 그림(45번)
  - 한 문구에 서로 반대 방향이 함께 있으면 휴대폰의 기본 화살표를 그대로 씁니다. 같은 방향 문구가 둘이면 같은 그림입니다.
- **beta4의 시험 설정 ‘계기판 표시 속도를 CarPlay에 전달’(`pascd_display_speed`)을 뺐습니다.**
  - 실차 결과: PASCD 문장의 속도는 계기판 값으로 바뀌었습니다(예: 차량 9.0 → 계기판 14.0 km/h). 그런데 CarPlay는 GPS가 없는 지하주차장에서만 그 값을 보여 줬고, 바깥 도로에서는 아이폰 GPS 속도를 그대로 보여 줬습니다.
  - beta4가 DiPO 데이터 폴더에 남긴 기록 파일(`app_hmgapi-pascd/one-boot`)은 DiPO가 시작할 때 지웁니다. HMG-API에 저장된 설정 값은 쓰이지 않습니다.
- 통합 설치 1.0.99.2~1.0.99.4(beta2~beta4)가 있는 차량은 USB가 1.0.99.5(코드 15)로 업데이트하고, 앱이 CarPlay + AA 1.1.0-beta.2~beta.4를 1.1.0-beta.5로 업데이트합니다(같은 서명).

## 들어 있는 것

| 패키지 | 버전 | 비고 |
| --- | --- | --- |
| DL3 통합 설치 | 1.1.0-beta.5 (NEMESIS 1.0.99.5, 앱 코드 15) | beta2~beta4 CarPlay + AA 업데이트 단계 |
| DL3 Stock AP (`hmgapi.dl3-stock-ap`) | 1.1.0-beta.2 (NEMESIS 1.0.99.2) | 변경 없음 |
| DL3 Wireless LAN AP | 1.0.1 | 변경 없음 |
| DL3 Wireless CarPlay + AA (`hmgapi.k5-dl3-usb-carplay`) | 1.1.0-beta.5 (NEMESIS 1.0.99.5) | TBT 문구 추가, 차속 시험 설정 제거 |
| 드라이브 홈 | 1.1.0-beta.2 (NEMESIS 1.0.99.2, 앱 코드 17) | 변경 없음 |

필요한 것: HMG-API 1.1.0 이상(1.1.0-rc.10 가능), NEMESIS 1.17.1 이상. 대상: 국내형 K5 DL3 계열 260902.

## 검사한 것

- CarPlay + AA 소스: lunenk/DL3HEV-Nemesis-CarPlay-TBT `claude/project-thread-48ydph`. CI가 HMG-API rc10 SDK로 hooks.jar `21da88f3…`를 빌드했습니다. 같은 CI가 beta4 소스를 다시 빌드해 beta4 hooks.jar `c2f49ff2…`와 같은 바이트가 나오는 것도 확인했습니다.
- TBT 호스트 검사 521개(새 문구 11개 포함), 기존 CarPlay·AA 호스트 검사, rc10 엔진 패키지 설치 검사, 설치 앱 단계 판단 505개(beta2~beta4 → beta5 업데이트 포함), USB 스크립트·패키지 설명 검사.
- 실차: TBT 새 문구는 아직 확인하지 않았습니다.

## 실차에서 확인할 것

- ‘고가도로 왼쪽·오른쪽’, ‘지하차도 왼쪽·오른쪽’ 안내에서 계기판·HUD 그림
- beta4 → beta5 USB·앱 업데이트
