# DL3 Suite 1.1.0-beta.9 (Stock AP · CarPlay + AA, 시험판)

Claude(Anthropic)가 2026-12-01에 만든 시험판입니다. beta2~beta8 위에 업데이트합니다. **실차에서 아직 확인하지 않았습니다.**

| 파일 | SHA-256 |
| --- | --- |
| `DL3-Setup-StockAP-AA-beta9-USB.zip` (통합 설치 USB) | `83c22241bfcd4731fa661d03a0bdcb70d134cb3fcfb9130048bc580361e1871a` |

## beta8에서 바뀐 것

- **CarPlay + AA 1.1.0-beta.6 → 1.1.0-beta.7: 시동 후 CarPlay 자동 복귀** (설정 `dl3_resume_carplay`, 기본 켬)
  - 가끔 시동 후 무선 CarPlay가 연결됐는데도 CarPlay 화면으로 바뀌지 않고 미디어 화면이 뜨던 문제에 대한 대응입니다. 순정은 시동 후 마지막 소스(CarPlay)를 잠시 기다리는데, 무선 CarPlay가 그보다 늦게 붙으면 미디어 화면으로 넘어가는 것으로 추정합니다(로그로 확정하지 못함).
  - 새 주행에서 무선 CarPlay가 연결되고, 지난 주행에서 CarPlay를 듣고 있었으며, 연결 3초 뒤에도 차가 CarPlay 모드가 아니면 한 번 CarPlay로 전환합니다(미디어 목록에서 CarPlay를 누른 것과 같은 순정 모드 전환).
  - 지난 주행에서 다른 소스를 들었거나, 주행 중 끊겼다가 2분 안에 다시 연결된 경우에는 하지 않습니다. 설치 뒤 첫 주행은 기록용이라 다음 시동부터 동작합니다.
- **통합 설치 앱 1.0.99.9(코드 19):** CarPlay + AA beta.2~beta.6(HMG-API가 다시 올린 1.0.98.6 항목 포함)을 beta.7로 업데이트합니다. USB는 1.0.99.8(beta8, 코드 18)도 업데이트합니다.

## 들어 있는 것

| 패키지 | 버전 | 비고 |
| --- | --- | --- |
| DL3 통합 설치 | 1.1.0-beta.9 (NEMESIS 1.0.99.9, 앱 코드 19) | CarPlay + AA beta.7 인식 |
| DL3 Stock AP (`hmgapi.dl3-stock-ap`) | 1.1.0-beta.3 (NEMESIS 1.0.99.3) | beta8과 같음 |
| DL3 Wireless LAN AP | 1.1.0-beta.3 (NEMESIS 1.0.99.3) | beta8과 같음 |
| DL3 Wireless CarPlay + AA (`hmgapi.k5-dl3-usb-carplay`) | 1.1.0-beta.7 (NEMESIS 1.0.99.7) | 시동 후 CarPlay 자동 복귀 |
| 드라이브 홈 | 1.1.0-beta.8 (NEMESIS 1.0.99.8, 앱 코드 23) | beta8과 같음(HMG-API 버전 인식 수정 포함) |

모든 패키지에 NEMESIS 1.17.1 이상 조건(`usb-handler@>=1.17.1`)이 있습니다. 필요한 것: HMG-API 1.1.0 이상(1.1.0-rc.10 가능), NEMESIS 1.17.1 이상. 대상: 국내형 K5 DL3 계열 260902.

## 검사한 것

- 설치 앱 단계 판단 560개, USB 스크립트·패키지 설명 검사, CarPlay 판단 로직 PC 시험(`tools/connectresume`).

## 실차에서 확인할 것

- CarPlay를 듣다 시동을 끈 뒤 다음 시동에서 미디어 화면이 떠도 CarPlay로 돌아오는지
- 라디오를 듣다 끈 경우 CarPlay로 바뀌지 않는지
