# DL3 Wireless CarPlay + AA 1.1.0-beta.7 (NEMESIS 1.0.99.7, 시험판)

Claude 작업분 (2026-12-01). 실차에서는 아직 확인하지 않았습니다.

## 바뀐 것
- **시동 후 CarPlay 자동 복귀** (설정 `dl3_resume_carplay`, 기본 켬): 가끔 시동 후 무선 CarPlay가 연결됐는데도
  CarPlay 화면으로 바뀌지 않고 미디어 화면이 뜨는 문제에 대한 대응입니다. 순정은 시동 후 마지막 소스(CarPlay)를
  잠시 기다리는데, 무선 CarPlay가 그보다 늦게 붙으면 미디어 화면으로 넘어가는 것으로 추정합니다(로그로 확정하지 못함).
  - 새 주행에서 무선 CarPlay가 연결되고, 지난 주행에서 CarPlay를 듣고 있었으며, 연결 3초 뒤에도 차가 CarPlay 모드가
    아니면 한 번 CarPlay로 전환합니다(미디어 목록에서 CarPlay를 누른 것과 같은 순정 모드 전환).
  - 지난 주행에서 라디오 등 다른 소스를 들었거나, 주행 중 끊겼다가 2분 안에 다시 연결된 경우에는 하지 않습니다.
  - 끄면 이전과 같습니다(재부팅 필요).
- 그 밖의 코드·레시피·파일은 1.1.0-beta.6과 같습니다.

## 설치
같은 서명이라 1.0.1~1.1.0-beta.6 위에 그대로 Update 합니다.
1. `DL3-CarPlay-AA-1.1.0-beta.7-USB.zip`을 FAT32 USB 최상위에 풉니다. `packages` 안의 zip은 압축된 상태로 둡니다.
2. 주차 상태에서 USB를 꽂고 NEMESIS Package Store의 USB 목록에서 'DL3 Wireless CarPlay + AA'를 Update 합니다.
3. 재부팅합니다. 첫 주행은 "지난 주행 소스"를 기록하는 주행이라 다음 시동부터 동작합니다.

통합 설치 앱은 이 버전을 지원 목록에 없는 버전으로 표시할 수 있습니다. 다음 Suite 시험판에 포함합니다.

## 출처
- 소스: lunenk/DL3HEV-Nemesis-CarPlay-TBT 브랜치 `claude/project-thread-tprpya` (`dipo/ConnectResume.java`, `Bridge.java`, PC 시험 `tools/connectresume`)
- hooks.jar: CI 실행 46764315984, sha256 `5fa168173dec7f143391202849ec7545c9c221008a4c13a9986b6609c6b45654`
- 패키지: `dl3-setup/tools/carplay_beta7_component.py` (beta6 부품에서 hooks.jar·설정 한 줄·버전·문구만 변경, 1.0.1 키 서명)

설치나 사용 중 발생하는 문제는 사용자 본인의 책임입니다.
