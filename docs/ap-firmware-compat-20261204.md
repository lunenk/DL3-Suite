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

최종 `dl3-setup/tests/hotspot-ip.sh`와 `hotspot-profile.sh`를 ARM Android 4.4.2 게스트에서 아래 펌웨어 셸로 직접 실행했습니다. Linux CI에서도 동일 검사를 실행합니다. 기존 회귀시험은 함수를 대체하거나 현대 셸에서 실행해 호환성 결함을 놓쳤습니다.

- 펌웨어 mksh SHA-256: `fd474037e5ae14aa95cf35b4503872d863b9e03141604f46cb470da4d65a61a3`
- 패키지 BusyBox SHA-256: `3d31efecd4d09625a5d04597ad857f3475d35e6d63a3365912a7edd4c60770a5`
- `bin/ap-conf.sh` SHA-256(LF): `ef767c22816038ae6f0b3dbc40ef2244994e9b2dc848f85ad6d7ab44373b1b32`
- `svc/hotspot.sh` SHA-256(LF): `6af2f13392d82d54448f08654c2a49bc00f75a844682f370835492052018f732`

이 시험은 실제 함수와 펌웨어 셸을 사용하되 ifconfig 출력을 시험 데이터로 공급합니다. 실제 무선 드라이버·AX900mini·hostapd의 무선 동작, HU 펌웨어 전체 부팅, 차량의 재부팅 및 CarPlay 세션은 검증하지 않았습니다. 차량에서 동일 증상을 만들 수 있는 코드 결함을 확인한 것이며, 모든 실차 실패 원인을 확정한 것은 아닙니다.
