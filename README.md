# DL3 Suite

K5 DL3(Gen5W, NEMESIS)에 무선 CarPlay 구성을 USB 하나로 설치하는 **DL3 통합 설치 1.0.1**입니다.
차량 화면의 ‘DL3 통합 설치’ 앱이 단계마다 무엇을 누를지 안내하고, 제거도 같은 앱에서 합니다.

| 포함 패키지 | 버전 | 역할 |
| --- | --- | --- |
| DL3 Wireless LAN AP | 1.0.1 | USB 무선랜(AX900mini)으로 아이폰이 연결할 차량용 Wi-Fi를 만듭니다 |
| DL3 Wireless CarPlay | 1.0.1 | 무선 CarPlay와 길 안내(TBT) 표시 (HMG-API 모드) |
| 드라이브 홈 | 1.0.2 | 홈 화면: 시계·날씨·재생 곡, 핫스팟 상태 ([DL3-DriveHome](https://github.com/lunenk/DL3-DriveHome)) |

## 필요 조건

- 국내형 K5 DL3, DL322, DL3HEV, DL3HEV22의 260902 펌웨어
- NEMESIS 1.17.1 이상, HMG-API 1.1.0-rc.10 이상 (통합 설치는 이 둘을 설치하지 않습니다. 모자라면 설치를 취소하고 안내합니다)
- 무선 랜카드는 ipTIME AX900mini만 테스트했습니다. 이 패키지는 K5 DL3와 Apple CarPlay 조합에서만 동작을 확인했습니다.

설치나 사용 중 발생하는 문제는 사용자 본인의 책임입니다. HMG-API와 NEMESIS는 제거하지 마세요(부팅이 멈춘 사례가 있습니다).

## 설치

1. [`releases/dl3-suite-1.0.1/DL3-Setup-1.0.1-USB.zip`](releases/dl3-suite-1.0.1/)을 FAT32 USB 최상위에 풉니다.
2. AX900mini를 뺀 상태로 주차하고 USB를 꽂아 실행 확인창에서 ‘예’를 누릅니다.
3. USB를 빼고 앱 목록의 ‘DL3 통합 설치’에서 ‘설치 시작’을 누른 뒤, 화면 안내대로 세 패키지를 설치합니다.
4. 설치가 끝나면 동글 없이 ‘다시 시작’ → 홈 선택 창에서 ‘드라이브 홈’, ‘항상’ → 안테나 아이콘에 ‘AX 분리 확인/다시 연결/연결 대기’가 보이면 AX900mini 꽂기 → CarPlay 연결을 2분 유지.

자세한 안내는 USB 안의 README.txt([dl3-setup/README-USB.txt](dl3-setup/README-USB.txt))에 있습니다.
설치 앱 화면은 [dl3-setup/screens](dl3-setup/screens/)에서 볼 수 있습니다.

## 저장소 구성

- `dl3-setup/`: 설치 앱(`kr.dl3.setup`) 소스, USB 조립 스크립트 `build_setup.py`, 검사와 에뮬레이터 캡처
- `releases/dl3-components-1.0.1/`: 포함하는 LAN AP·CarPlay 1.0.1 패키지(서명 완료본, sha256 고정)
- `releases/drive-home-1.0.2/`: 포함하는 드라이브 홈 패키지(원본은 DL3-DriveHome)
- `releases/dl3-suite-1.0.1/`: 배포용 USB ZIP

정식 빌드만 둡니다. 테스트 이력과 LAN AP·CarPlay 패키지의 빌드 소스는 비공개 저장소 lunenk/DL3HEV-Nemesis-CarPlay-TBT에 있습니다.
ChatGPT(Codex)와 Claude가 함께 만들었습니다. 설치 앱과 이 저장소 정리는 Claude, 1.0.1 패키지 구성과 설명은 Codex 작업을 이어받았습니다.
에이전트 작업 규칙은 [AGENTS.md](AGENTS.md)에 있습니다.
