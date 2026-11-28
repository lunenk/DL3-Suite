# DL3 통합 설치 화면 디자인 기준

Claude(Anthropic)가 2026-11-28에 정했습니다. 드라이브 홈 0.6에서 참고한 두 문서(Frontend Design, Taste Skill)와
새로 찾은 Impeccable을 비교했고, 이 화면에는 Impeccable을 기준으로 삼았습니다.

| 문서 | 이 화면에 맞는 정도 |
| --- | --- |
| [Impeccable](https://github.com/pbakaus/impeccable/blob/main/.claude/skills/impeccable/SKILL.md) 4.11 (Operate 모드, `reference/operate.md`, `android.md`, `craft-floor.md`) | 기준. 앱 화면(Operate)과 Android 네이티브를 따로 다루고, 기능 화면에서 하지 말 것(Refuse 목록)이 구체적입니다. |
| [Frontend Design](https://github.com/anthropics/skills/blob/main/skills/frontend-design/SKILL.md) | AI 티 나는 기본값 목록과 문구 원칙만 가져왔습니다. 나머지는 웹 첫 화면용입니다. |
| [Taste Skill (anti-slop)](https://github.com/Leonxlnx/taste-skill/blob/main/skills/taste-skill/SKILL.md) 2.5 | 회사 웹사이트 전용(사진, 히어로, 셰이더)이라 쓰지 않았습니다. |

## 화면의 일

정차한 운전자가 팔 길이에서 한 번에 하나씩 누르며 네 가지를 설치합니다. 성공은 "지금 무엇을 누를지 바로 아는 것"입니다.
Impeccable의 Operate 모드: 익숙한 형태가 장점이고, 꾸밈보다 정확함과 절제가 우선입니다.

## 토큰

- 색(밤의 차 실내, 드라이브 홈의 블루 호라이즌에서): 바탕 `#0E1726`, 단계 목록 판 `#13213A`(한 단계 밝은 같은 색조),
  글자 `#E4EBF4`, 보조 글자 `#A3B3C8`(바탕 색조로 물들임, 대비 7.9:1), 아직 안 한 단계 테두리 `#5B6E88`,
  강조 `#9CC8FF`(주 버튼과 현재 단계에만), 완료 `#7FCFAA`, 확인 필요 `#EDBC6A`(드라이브 홈 AP 노랑).
  어두운 화면은 분류가 아니라 사용 장면(실내, 밤, 순정 UI가 어두움)으로 골랐습니다.
- 글꼴: Pretendard Regular·SemiBold 한 벌(드라이브 홈과 같은 파일). 크기 17·20·24·28sp, 비율 약 1.2.
  명령 출력 기록만 고정폭(실제 코드 출력이라서).
- 배치: 왼쪽 40% 단계 목록, 오른쪽 60% 지금 할 일(제목, 안내 60자 안팎 줄, 버튼). 버튼 높이 64dp(손가락 48dp보다 넉넉하게,
  차에서 팔을 뻗어 누르는 거리), 버튼 사이 16dp.

## 지킨 것

- 단계 번호는 실제 순서라서 씁니다(HMG-API가 먼저여야 NEMESIS를 올릴 수 있음).
- 상태 표시는 그린 도형(원, 체크, 느낌표)이고 글꼴 기호(✓ ●)나 이모지를 쓰지 않습니다.
- 주 버튼은 한 화면에 하나, 이름은 하는 일 그대로입니다("HMG-API 업데이트", "패키지 설치", "지금 재부팅").
  다른 앱을 여는 버튼만 테두리 버튼입니다.
- 대화상자는 되돌릴 수 없는 재부팅 확인 하나뿐입니다. 진행 중 상태는 제목 옆 작은 원형 진행 표시로만 보입니다.
- 버튼은 기본, 눌림, 포커스, 비활성 상태를 모두 가집니다.

## 뺀 것 (AI 티 나는 기본값)

Frontend Design의 목록과 Impeccable의 Refuse 목록에서 이 화면에 해당하는 것을 뺐습니다.

- 제목 위 작은 라벨, 대문자 라벨, 제목 속 한 단어만 강조
- 가운데 점으로 이은 정보 줄("A · B · C"), 버튼 글자 끝 화살표
- 똑같은 둥근 카드 나열, 모든 상자에 같은 그림자, 장식용 그라데이션·유리 효과, 상자 한쪽 세로 막대
- 검정 대신 쓰는 #111 계열, "기술적인" 느낌용 고정폭 글꼴
- 들어올 때마다 미끄러지는 애니메이션(움직임은 상태가 바뀔 때만)
- 사과하거나 모호한 오류 문구(무엇이 실패했고 어떻게 고치는지 씁니다)

`checks/PlanCheck.java`가 단계 문구에 가운데 점과 화살표가 없는지도 확인합니다.
