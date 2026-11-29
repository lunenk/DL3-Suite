K5 DL3(Gen5W, NEMESIS)용 DL3 통합 설치 1.0.4입니다. USB 하나로 아래 세 패키지를 설치합니다.

| 패키지 | 버전 |
| --- | --- |
| DL3 Wireless LAN AP | 1.0.1 |
| DL3 Wireless CarPlay | 1.0.2 |
| 드라이브 홈 | 1.0.4 |

**DL3 Wireless CarPlay 1.0.2**는 업스트림 [Wireless CarPlay + Android Auto 2.2.0](https://github.com/Open-HMG/hmgapi-wireless-cp-aa/releases/tag/v2.2.0)을 바탕으로 합니다. 업스트림 2.2.0은 2.2.0-rc.9와 같은 코드이고, 1.0.1도 이 코드를 썼으므로 차량에서 바뀌는 것은 없습니다. [HMG-API 1.1.0](https://github.com/Open-HMG/HMG-API/releases/tag/v1.1.0) 이상이 필요합니다. HMG-API 1.1.0은 1.1.0-rc.10과 같은 코드라서 rc10도 그대로 쓸 수 있습니다.

이 묶음에서 업스트림과 다르게 바꾼 것은 두 가지입니다.
- 계기판·HUD 길 안내(TBT) 설정: 순정 내비 방식 길 안내(`tbt_fit`), 항상 근거리 화면(`dl3_always_near`)
- 직접 만든 무선랜 AP 서비스(DL3 Wireless LAN AP, ipTIME AX900mini)

**1.0.4 변경 사항**
- 설치·제거가 진행되는 동안 왼쪽 단계 목록이 사라졌다가 다음 단계에서 다시 나타나던 문제를 고쳤습니다. 이제 진행 중에도 목록이 그대로 보이고, 지금 설치(제거)하는 항목이 표시됩니다.
- 패키지 구성은 1.0.3과 같습니다. 통합 설치 1.0.1~1.0.3이 있는 차량은 새 USB를 꽂으면 통합 설치 앱만 1.0.4로 업데이트됩니다.

**1.0.3 변경 사항**
- 기준 버전을 업스트림 정식판으로 바꿨습니다: Wireless CarPlay + Android Auto 2.2.0, HMG-API 1.1.0 이상.
- DL3 Wireless CarPlay 1.0.2: 패키지 설명과 설정 안내의 기준 버전 표기만 바뀌었고 코드는 1.0.1과 같습니다. 1.0.1과 서명이 같아 지우지 않고 그 위에 업데이트됩니다.

**설치 전에 필요한 것:** HMG-API 1.1.0 이상(rc10도 가능), NEMESIS 1.17.1 이상(1.17.2 호환성 검증됨), ipTIME AX900mini, FAT32 USB

**설치:** `DL3-Setup-1.0.4-USB.zip`을 USB 최상위에 압축 해제 → USB를 꽂고 팝업에서 스크립트 실행 → Operation Successful 확인 → NEMESIS에서 DL3 통합 설치 선택 후 Launch. 자세한 순서와 주의사항은 [README](https://github.com/lunenk/DL3-Suite#readme)에 있습니다.

- HMG-API 1.1.0 환경과 CarPlay 1.0.1 → 1.0.2 업데이트는 실차에서 아직 확인하지 않았습니다(자동 검사만 통과).
- DL3HEV22에서만 테스트했고, DL3 계열에만 설치되도록 열어 두었습니다.
- Apple CarPlay만 테스트했습니다. Android Auto는 테스트하지 않았습니다.

설치와 사용 중에 생기는 모든 문제는 설치한 사용자에게 책임이 있습니다.

파일 무결성은 함께 올린 `SHA256SUMS`로 확인할 수 있습니다. (릴리스 정리: Claude)
