# HANDOFF — 지금 어디까지 왔나

마지막 갱신: 2027-01-02 · 브랜치 `claude/replica-skill-install-ll9jb4` (main보다 앞섬, PR 없음)

## 한 줄 요약
**이름(11-21)**: 메인 앱 = 립마크(Lib Mark, 디자인 앱 빌드), 복사 앱 = 기존 앱, 관리자 앱 = 립마크 관리자, 원본 앱 = todo mate. 아이콘 `app/assets/libmark/`(노트 + 초록 리본 책갈피 + 별 표시, 관리자는 주황 리본); 이름·아이콘은 새 APK부터(메인·관리자). 메인 앱 공지사항은 관리자 앱에서 쓴 것만(복사 앱의 기본 공지 숨김), 관리 메뉴에서 할 일 캘린더 뺌.
**시작 속도(11-22)**: 업데이트 안 기다림(`fallbackToCacheTimeout` 0), 받은 업데이트는 나갈 때 적용(`lib/quietUpdates.ts`), 저장된 계정으로 바로 열기(`peekSavedUserId`).
**11-23 1~11차**: 내비게이션 바, 앱 안 시트, 스킨, 달력 넘김, 일정 반복·카테고리, 지금 업데이트 등. 자세한 건 build-log "HANDOFF에서 옮김 (12-16)".
**구글 캘린더 양방향(11-23~)**: 서버 함수 `supabase/functions/google-calendar`, 변환 `_shared/gcal.ts`, 앱 `lib/googleCalendar.ts`. 모든 항목 양쪽, 실시간(watch → `/notify` → Realtime), 라벨(캘린더마다, 이름 포함, 자동 새로 받기). 자세한 건 build-log (12-09). **PC 할 일: `docs/context/PC-TODO.md`**.
**친구·일정 공개 범위(11-24~26, SQL 20261128·29)**: 친구 = 서로 팔로우, 응원 `cheer()`, 카테고리별 공개 범위·`friend_events()`. 자세한 건 build-log.
**메모장(12-07)**: 표 `notes`, `features/notes/`, 홈·달력에서 오른쪽으로 밀면 메모장(`lib/notesDrawer.ts`, `NotesPushed`). 자세한 건 build-log.
**12-08·09**: 하이브리드 모드(`EventCheck`, `toggleEventDone`), 일정 카테고리 순서, 스킨 7개, 스티커 마크 친구들(`components/Sticker.tsx`), 일기 오늘의 노래. SQL은 20261204000000까지 실행 완료. 자세한 건 build-log.
**12-11~12**: 메모장 패널 타이핑 수정, 하루 알림(`prefs.dailyReminders/remindersPaused`). **자산(12-12, 나만 보기, SQL 33~36 실행 완료)**: 계산 `lib/money.ts`·`lib/moneyCalendar.ts`(테스트 `test-money*.ts`), 화면 `features/money/MoneyScreen.tsx`, 훅 `useMoneyPlans`, 오른쪽→왼쪽 밀기 = 자산 창(`lib/moneyDrawer.ts`). 월급날 기준 한 달, 분류·거르기, 기록 지출/수입/옮김(`money_records`), 잔액 = 직접 적은 금액 ± 그 뒤 기록 − 체크한 캘린더 지출, 주 계좌·순서. 지출 캘린더 = 구글 캘린더 하나, 일정 시트 설명 아래 **지출 금액·지출 계좌**(`events.spend_amount/spend_account_id`, `features/events/SpendFields.tsx`, 립마크에만; 옛 설명 '지출 금액: ??원'도 읽음), 하이브리드 체크 = 나간 돈, '월급날' 라벨 = 월급날. 여유 자금 안 넣는 계좌의 지출은 계산·곧 나갈 돈에서 뺌(`inFreeMoney`), 요약 아래 빠른 기록 버튼, 매일 지출 묻기(`dailyAsks`, `features/money/DailyAsk.tsx`, doneMonths `d:/x:날짜`, 캘린더는 prefs `moneyCalSkip`, 밤 9시 알림 `money:날짜`), 기록 계좌 = 목록. ≡ 메뉴 = 오른쪽 패널(`components/SidePanel.tsx`), 달력 탭 다시 누르면 오늘. 자세한 건 build-log "HANDOFF에서 옮김 (12-12)".
**속도(12-16)**: 기기 저장 = 표마다 따로(`data/localCopy.ts`, v2, 옛 v1도 읽음), 0.7초 모아 저장·나갈 때 바로; 받은 게 같으면 화면 안 다시 그림(`applyPull`); 날짜별 색인(`todosForDay`, `eventsOn`), 반복 일정 계산 `repeatDays`; 달력 넘김 앞뒤 한 달만 그림. 측정 도구는 build-log.
**12-21**: 시작=끝 일정 허용(SQL 37, `Block.end` = 실제 끝, 그리기만 최소 20분), 숨긴 캘린더는 홈에서도 숨김(`useCalendarEvents`). 자산: 이체 계획(`direction` move, `toAccountId`, `freeSign`)·예산(`direction` budget, `budgetStates`, `BudgetCard`), SQL 38.
**12-22 글자 두 배 입력 수정**: 글 입력칸은 모두 `components/TypingInput.tsx`(치는 동안 앱이 다시 쓰지 않음, `lib/typedEcho.ts`). 그냥 `TextInput`은 숫자·색상 코드·로그인만(테스트가 막음). 폰 확인 대기.
**12-23 매일 지출 묻기**: 답한 뒤에도 홈 카드에 남음(`dailyToday`, '바꾸기'), 자산의 동그라미는 매일 지출이면 오늘까지만 답함(전에는 한 달치를 끝내서 다음 월급날까지 안 물음), 한 달치로 표시된 것은 '매일 묻기'로 되돌림. `e2e/daily-ask.js`. '매일' 판정은 `dailyIds`: 반복이 매일인 지출·이체 + 앞뒤 일주일에 3일 이상 나가는 것(월~금 반복, 같은 제목의 하루짜리 일정들). 폰 확인 대기.
**12-24 지출 계좌**: 반복 지출 일정에서 "이 일정만" 고친 날은 그날의 계좌·금액을 씀(`spendOf`, 다르면 따로 된 지출로), 안 정한 것은 반복의 것. 매일 묻기 카드에 계좌 이름. `e2e/spend-account.js`. 폰 확인 대기.
**12-30 자산 기록 리디자인**: 날짜마다 카드 하나(합계 포함), 순서 = 최근 날짜 → 늦은 시간 → 시간 모름(`lib/moneyRecords.ts`), 거르기·더 보기(`features/money/RecordList.tsx`, 공용 `parts.tsx`). `e2e/money-records.js`. 폰 확인 대기.
**2027-01-02 자산 기록 달력**: 기록이 달력으로 먼저 보임(날마다 나간 돈·들어온 돈, 누르면 아래에 그날 기록, 그날로 추가), ◀ ▶ 지난달, 목록으로 바꾸기(prefs `moneyRecordView`). 기록의 한 달 = 1일~말일(이용자 결정, `monthBack`; 자산의 나머지는 월급날 기준), 지난달 계산 `features/money/useRecordMonth.ts`. 폰 확인 대기.
todo mate 개인용 재구현(Expo + Supabase).

## 진행 현황 (`replica/features.csv`의 clone 열)
- 필수(must) 32개: 완료 28 · 일부 4
- 권장(should) 17개: 완료 6 · 일부 3 · 미착수 8
- 화면별 상태와 어려웠던 점: `replica/build-log.md`

## 만들어진 것
- 홈(캘린더 + 클로버 + 카테고리별 할 일), 할 일 메뉴 시트, 인라인 추가/편집, 끌어서 순서 바꾸기
- 카테고리(색상 코드 입력), 루틴(반복 6종, 수동 추가는 회색 + 줄), 디데이(고정/반복), 타이머, 할 일 정보
- 일기(기분·글·공개 범위·배경색), 리마인더 + 할 일 시간 알림(폰 로컬 알림)
- 프로필, 설정 전체(원본 영상대로, Premium 제외), 화면 설정 15개(폰트 4종)
- 홈: 캘린더 카테고리 거르기(▼), 리스트 메뉴(원본 방식: 미완료 내일/다른 날, 할 일 선택, 모두 복사, 모두 삭제), 할 일 상단 입력, 카테고리 접기(누르면 접힘, 길게 누르면 편집)
- 보관함(날짜 없는 할 일): 왼쪽 위 버튼 또는 캘린더 아래에서 오른쪽으로 스와이프
- 사진: 할 일 인증·프로필·일기(4장), 1600px로 줄여 Storage 업로드
- 로그인(이메일 + 비밀번호), 오프라인 우선 동기화(AsyncStorage + Supabase), 계정 삭제 함수
- 화면 폭 맞춤 축소, 설정 동기화

## 이용자 환경
- Windows PC(PowerShell, `npm.cmd`/`npx.cmd`), 저장소 `C:\Users\User\LooinRepository`, 삼성 안드로이드. Supabase 서울, `app/.env.local` 있음. 폰 확인은 APK(EAS Update)로

## APK · 업데이트
- **EAS Update(11-20)**: 푸시하면 GitHub Actions가 preview·design 채널로 보냄(`.github/workflows/eas-update.yml`, 비밀 `EXPO_TOKEN` 필요). 이용자 할 일: 토큰 만들어 GitHub 비밀에 넣기 + 업데이트 기능 든 APK 한 번 더 빌드(backend.md 22). 네이티브 바뀌면 app.json version 올리고 새 APK 안내
- EAS로 빌드(`cd app` → `npx.cmd eas-cli build --platform android --profile preview`), 순서 `replica/backend.md` 7번. projectId는 app.json. 푸시용 google-services.json은 EAS 파일 변수(저장소에 없음)

## 2단계(친구·대화·크루) 완료 — 자세한 건 `replica/build-log.md`, `replica/backend.md` 9~18
- 친구·대화·스티커·할 일 캘린더·푸시✅·피드·일기·크루 1·2차
- SQL 실행 완료 ✅: 20261107000000 ~ 20261109000200. 20261118000000_events도 실행 ✅. **미실행/미확인**: 20261120000000_important, 20261109000300_crews2, 20261112000000_my_features
- 이용자 PC 할 일: push 재배포 + Webhook crew_messages(backend.md 17), `npm.cmd install` 후 새 APK(새 네이티브 부품: clipboard·keyboard-controller·reanimated·media-library)

## 5단계: 출시 리디자인 (2026-11-21~)
- 자세한 건 build-log "HANDOFF에서 옮김 (11-23)"

## Claude 연결 (12-11): `supabase/functions/lipmark-mcp` (MCP 서버: 할 일 보기·더하기·끝내기, 주인 한 명만). 이용자 할 일: PC-TODO F

## 알려진 한계
- 두 기기 동시 사용은 가짜 서버 테스트로만 확인
- `npm audit`: Expo 빌드 도구 쪽 moderate 8개(앱 번들 아님)
- 비밀번호 재설정: 앱 쪽 완료(로그인 → 비밀번호를 잊으셨나요?, 설정 → 비밀번호 바꾸기). Supabase 대시보드에 Redirect URL `todomateclone://**` 추가 필요(backend.md 8번), APK에서만 링크 동작

## 작업 방법
- 단위 테스트 `cd app && npm test`, DB 규칙 `supabase/tests/run.sh`, 원본 비교 결과 `replica/parity.md`, 타입 `npx tsc --noEmit`
- 화면 확인: 웹으로 내보낸 뒤 `app/e2e/*.js`(README 표)
- 컨텍스트: 기능 하나 끝날 때마다, 또는 컨텍스트가 70%쯤 차면 `/context-handoff`로 이 파일과 DECISIONS.md 갱신 후 푸시
- 훅: SessionStart(시작·재개·압축 후 이 파일 주입), PreCompact(압축 직전 `docs/context/compact-log.md`에 상태 기록). 둘 다 `.claude/hooks/`
