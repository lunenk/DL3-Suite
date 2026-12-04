# AP 1.1.1 펌웨어 셸 호환성 검증

작업: Codex(OpenAI), 결함 발견·공동 검토: Claude Opus 5.5 높음(Anthropic). 날짜: 2026-12-04.

## 확인한 결함

1.1.0의 `wlan_has_ip`는 `${wlan_addr%%[[:space:]]*}`로 주소 뒤를 잘랐습니다. 제공된 펌웨어의 mksh R43에서는 이 문자 클래스가 동작하지 않아 주소 뒤의 Bcast/Mask도 남고, 정상 IP와 비교해도 false가 됩니다. `beta3_up`의 hostapd/interface 실패 경로로 이어집니다. 정상 연결을 유지한 채 DHCP만 복구하려고 추가했던 검사지만, 펌웨어 셸 호환성을 놓쳤습니다. 도입 커밋은 `d3f0550`입니다.

`read_profile`의 `[[:cntrl:]]`도 R43에서 제어문자 검사가 되지 않았습니다. 정상 이름 `validc]`를 거부하고 TAB/BEL/DEL은 허용하는 것을 확인했습니다.

IP 검사는 BusyBox 출력의 리터럴 공백으로 자르도록 수정했습니다. 프로필 검사는 BusyBox printf로 ASCII 1–31·127 범위를 구성해 셸이 지원하는 범위 패턴으로 검사합니다. 한글 등 정상 비ASCII 문자열은 유지합니다. 이전 awk 구현으로 롤백하지 않았습니다.

## 최종 소스로 실행한 시험

| 검사 | 1.1.0 | 수정 소스 |
| --- | --- | --- |
| 실제 `wlan_has_ip` 함수, 정상 IP | 실패 | 통과 |
| IP 7개: 정상·다른 주소·같은 접두어·미할당·IPv6만·빈 출력·명령 실패 | 첫 정상 검사부터 실패 | 7/7 통과 |
| 실제 `read_profile`, 정상 `validc]` SSID | 실패 | 통과 |
| 프로필 8개: 정상·괄호·한글·TAB·BEL·DEL·CR·LF | 정상 이름 오거부 | 8/8 통과 |

최종 `dl3-setup/tests/hotspot-ip.sh`와 `hotspot-profile.sh`를 ARM Android 4.4.2 게스트에서 아래 펌웨어 셸로 직접 실행했습니다. 이 셸은 같은 Gen5W 계열인 **팰리세이드 US 2023**의 `system.ext4` 추출본입니다. Claude는 AOSP 4.4.2 게스트의 R43에서도 같은 결과를 확인했습니다. DL3 자체의 셸은 직접 확인하지 못했습니다.

Linux CI도 같은 시험 파일을 실행하지만 현대 셸(dash)을 사용합니다. 문자 클래스를 지원하므로 R43 비호환을 자동으로 탐지하는 검사는 아닙니다. R43 호환성은 이번 게스트 시험에서 별도로 확인했습니다. 기존 회귀시험은 함수를 대체하거나 현대 셸에서 실행해 호환성 결함을 놓쳤습니다.

- 펌웨어 mksh SHA-256: `fd474037e5ae14aa95cf35b4503872d863b9e03141604f46cb470da4d65a61a3`
- 패키지 BusyBox SHA-256: `3d31efecd4d09625a5d04597ad857f3475d35e6d63a3365912a7edd4c60770a5`
- `bin/ap-conf.sh` SHA-256(LF): `ef767c22816038ae6f0b3dbc40ef2244994e9b2dc848f85ad6d7ab44373b1b32`
- `svc/hotspot.sh` SHA-256(LF): `6af2f13392d82d54448f08654c2a49bc00f75a844682f370835492052018f732`

이 시험은 실제 함수와 펌웨어 셸을 사용하되 ifconfig 출력을 시험 데이터로 공급합니다. Claude는 별도로 게스트의 실제 BusyBox ifconfig 출력(eth0·lo의 정상 IP, 다른 IP, 같은 접두어, IPv4 미할당, 명령 실패)에서도 수정 전·후를 대조했습니다. `beta3_up` 전체를 끝까지 실행한 검증은 아니며, 실제 무선 드라이버·AX900mini·hostapd의 무선 동작, HU 펌웨어 전체 부팅, 차량의 재부팅 및 CarPlay 세션은 검증하지 않았습니다. 차량에서 동일 증상을 만들 수 있는 코드 결함을 확인한 것이며, 모든 실차 실패 원인을 확정한 것은 아닙니다.

## 첫 차량 시험

이전 실패의 `ax-start.pending` 기록은 재설치 후에도 남을 수 있습니다. 업데이트와 재부팅을 마친 뒤 “무선랜카드를 뽑았다가 다시 꽂아 주세요.”가 나오면, 동글을 뽑고 10초 이상 기다린 뒤 다시 꽂습니다. 이 보호 동작을 이번 수정에서 제거하지 않았습니다.

실패가 남으면 NEMESIS의 단계·핫스팟·AP Sync 표시와 함께, 가능할 때 `sh -c 'echo $KSH_VERSION'`, 패키지 BusyBox의 `ifconfig dl3ap0`, `getprop sys.kp.dl3_ap_state` 결과를 확인합니다. 이는 DL3 셸 버전과 실제 IP 할당 여부를 구분하기 위한 자료입니다.
