# HANDOFF — 지금 어디까지 왔나

마지막 갱신: 2026-12-12 · 브랜치 `claude/replica-skill-install-ll9jb4` (main보다 앞섬, PR 없음)

## 한 줄 요약
**이름(11-21)**: 메인 앱 = 립마크(Lib Mark, 디자인 앱 빌드), 복사 앱 = 기존 앱, 관리자 앱 = 립마크 관리자, 원본 앱 = todo mate. 아이콘 `app/assets/libmark/`(노트 + 초록 리본 책갈피 + 별 표시, 관리자는 주황 리본); 이름·아이콘은 새 APK부터(메인·관리자). 메인 앱 공지사항은 관리자 앱에서 쓴 것만(복사 앱의 기본 공지 숨김), 관리 메뉴에서 할 일 캘린더 뺌.
**시작 속도(11-22)**: 업데이트 안 기다림(`fallbackToCacheTimeout` 0), 받은 업데이트는 나갈 때 적용(`lib/quietUpdates.ts`), 저장된 계정으로 바로 열기(`peekSavedUserId`).
**11-23 1~11차(요약)**: 아래 내비게이션 바(`expo-navigation-bar`, 다음 APK), 메인 앱 시트 = 앱 안(`Portal`), 스킨(`theme/skins.ts`), 달력 넘김 `CalendarPager`, 일정 반복·일정 카테고리(`saveEventIn`/`deleteEventIn`), 강조 색, 입력칸 `useOwnText`, 디데이 빛·안내, 일기 낭만 농도, 지금 업데이트(`lib/updateNow.ts`, `UpdateCurtain`), 시작 화면 초록(새 APK부터), 막대 순서 강조→종일→시간, 보기만 구글 일정(`isReadOnlyEvent`). 차수별 자세한 건 `replica/build-log.md`.
**구글 캘린더 양방향(11-23~)**: 서버 함수 `supabase/functions/google-calendar`, 변환 `_shared/gcal.ts`, 앱 `lib/googleCalendar.ts`. 모든 항목 양쪽, 실시간(watch → `/notify` → Realtime), 라벨(캘린더마다, 이름 포함, 자동 새로 받기). 자세한 건 `replica/build-log.md` "HANDOFF에서 옮김 (12-09)". **PC 할 일: `docs/context/PC-TODO.md`**.
**친구(11-24, SQL 20261128000000)**: 친구 = 서로 팔로우(`are_friends`, `Person.isFriend`), 반응·응원은 친구만, 응원 = `cheer()` RPC(하루 한 번, 알림 type `cheer`, 푸시 문구 `payload.ts`), 친구 화면 확성기 버튼, 커뮤니티·사람 목록에 친구 탭. **일정 공개 범위(11-26, SQL 20261129000000)**: `event_categories.visibility`(기본 private, friends 추가), `friend_events()` RPC(제목·시간만), 보기 설정에 카테고리별 나만/친구/팔로워/전체, 친구 화면에 그날 일정.
**메모장(12-07, SQL 20261130000000)**: 표 `notes`(동기화 TABLES에 추가, `pull_changes`에 notes), `features/notes/`(목록 `/notes`, 편집 `/notes/[id]`, 적는 대로 저장), 홈·달력 탭 오른쪽으로 밀면 손가락을 따라 왼쪽 탭처럼 들어오는 화면 폭 메모장(앱 전체가 오른쪽으로 밀려남: 루트 `NotesPushed` + `NotesDrawerHost`, 상태 `lib/notesDrawer.ts`, 안에서 목록·편집, 왼쪽으로 밀기·✕·뒤로 = 닫기; `/notes` 화면도 남아 있음). 12-05 새 APK 설치 완료.
**12-08 (요약)**: 하이브리드 모드(일정 체크: `EventCheck`, `toggleEventDone`, 여러 날은 공유·`doneEachDay`), 일정 카테고리 순서(보기 설정 화살표 = 달력·편집 목록 순서), 왼쪽 캘린더 색 `HeadBox`, 시간 바퀴 가운데 맞춤, 공휴일 빨간 날, 스킨 7개(`mecha`, `ink`), 서버 `fields_hash`로 같은 PATCH 건너뜀. SQL은 20261203000000까지 실행 완료. 자세한 건 build-log.
**12-09**: 스티커 새로 = 마크 친구들(`components/Sticker.tsx`, id `mark.*`, 옛 클로버는 `StickerClover.tsx`로 복사 앱 전용, 서로의 id를 같은 이름으로 그림). 일기 오늘의 노래(`Diary.song`, SQL 20261204000000 — PC-TODO 31, `features/diary/song.tsx`, `lib/song.ts`). 푸시 문구 mark.* 인식(push 재배포 완료). SQL 20261204000000 실행 완료.
**12-11~12**: 메모장 패널 타이핑 수정, 하루 알림 켜기/끄기·아침점심저녁(`prefs.dailyReminders/remindersPaused`). **자산(12-12, 나만 보기)**: 표 `money_accounts`·`money_plans`(SQL 20261212000000 — PC-TODO 33), 계산 `lib/money.ts`(테스트 `test-money.ts`), 화면 `features/money/MoneyScreen.tsx`(`/money`), 반복(매일·N주마다·매년 등, `occurrences`), 쉼표 입력, 오른쪽→왼쪽 밀기 = 자산 창(`lib/moneyDrawer.ts`, `MoneyDrawerHost`; 방향은 onMoveShouldSet에서 정함, 폰은 grant 때 dx=0), 홈 자산 카드, ≡ 메뉴 목록형, 월급날 기준 한 달(`periodOf`, prefs `moneyPayday` 이 폰만), 지출 분류(`category`, SQL 20261213000000 — PC-TODO 34)·남은/나간 거르기·날짜순/분류별, 지출 시트 달력은 따로 단계. 지출 캘린더(구글 캘린더 하나, 설명의 "지출 금액: ??원" = 지출·제목 = 이름, 반복 = 고정, `lib/moneyCalendar.ts`, `useMoneyPlans`, prefs `moneyCalendarId/moneyCalDone/moneyCalCategory`), 하이브리드 체크한 날 = 나간 돈(`doneDates`), '월급날' 라벨 일정 = 월급날(한 달에 둘이면 경고 후 직접 정한 날). 기록 지출/수입/옮김(표 `money_records`, SQL 20261214000000 — PC-TODO 35), 잔액 = 직접 적은 금액 ± 그 뒤 기록 − 체크한 캘린더 지출(`accountBalance`), 주 계좌 하나(`isMain`)·계좌 순서(`moveMoneyAccount`), 지출의 계좌(`accountId`, 캘린더는 설명 '지출 계좌: ??' 없으면 주 계좌, `spendAccounts`), 동그라미 = 기록 남김·캘린더 지출은 달력 체크도. ≡ 메뉴 = 오른쪽 패널 목록(`components/SidePanel.tsx`), 달력 탭 다시 누르면 오늘. 다음 단계 후보: 예상 수입, 결제일 달력 표시·알림, 지출 기록.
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
- 화면 폭 맞춤 축소, 설정 동기화(화면 설정 10개 계정, 나머지 기기)

## 이용자 환경
- Windows PC(PowerShell, `npm.cmd`/`npx.cmd`), 저장소 `C:\Users\User\LooinRepository`, 삼성 안드로이드. Supabase 서울, `app/.env.local` 있음. 폰 확인은 APK(EAS Update)로

## APK · 업데이트
- **EAS Update(11-20)**: 푸시하면 GitHub Actions가 preview·design 채널로 보냄(`.github/workflows/eas-update.yml`, 비밀 `EXPO_TOKEN` 필요). 이용자 할 일: 토큰 만들어 GitHub 비밀에 넣기 + 업데이트 기능 든 APK 한 번 더 빌드(backend.md 22). 네이티브 바뀌면 app.json version 올리고 새 APK 안내
- EAS로 빌드(`cd app` → `npx.cmd eas-cli build --platform android --profile preview`), 순서 `replica/backend.md` 7번. projectId는 app.json. 푸시용 google-services.json은 EAS 파일 변수(저장소에 없음)
- 이용자 할 일 남음: Supabase Redirect URL `todomateclone://**`(backend.md 8)

## 2단계(친구·대화·크루) 완료 — 자세한 건 `replica/build-log.md`, `replica/backend.md` 9~18
- 친구·대화·스티커·할 일 캘린더·푸시✅·피드·일기(기분 온도·임시 저장)·크루 1·2차
- SQL 실행 완료 ✅: 20261107000000 ~ 20261109000200. 20261118000000_events도 실행 ✅. **미실행/미확인**: 20261120000000_important, 20261109000300_crews2, 20261112000000_my_features
- 이용자 PC 할 일: push 재배포 + Webhook crew_messages(backend.md 17), `npm.cmd install` 후 새 APK(새 네이티브 부품: clipboard·keyboard-controller·reanimated·media-library)

## 5단계: 출시 리디자인 (2026-11-21~)
- 디자인 앱(`DESIGN_TRIAL`) 구조·관리자 앱·속도·끌기 등 자세한 내용은 `replica/build-log.md`의 "HANDOFF에서 옮김 (11-23)"

## Claude 연결 (12-11): `supabase/functions/lipmark-mcp` (MCP 서버: 할 일 보기·더하기·끝내기, 주인 한 명만). 이용자 할 일: PC-TODO F

## 알려진 한계
- 실제 Supabase 대상 동기화는 폰 로그인까지만 확인, 두 기기 동시 사용은 가짜 서버 테스트로만 확인
- `npm audit`: Expo 빌드 도구 쪽 moderate 8개(앱 번들 아님)
- 비밀번호 재설정: 앱 쪽 완료(로그인 → 비밀번호를 잊으셨나요?, 설정 → 비밀번호 바꾸기). Supabase 대시보드에 Redirect URL `todomateclone://**` 추가 필요(backend.md 8번), APK에서만 링크 동작

## 작업 방법
- 단위 테스트 `cd app && npm test` (89개), DB 규칙 `supabase/tests/run.sh`, 원본 비교 결과 `replica/parity.md`, 타입 `npx tsc --noEmit`
- 화면 확인: 웹으로 내보낸 뒤 `app/e2e/*.js` 26개
- 컨텍스트: 기능 하나 끝날 때마다, 또는 컨텍스트가 70%쯤 차면 `/context-handoff`로 이 파일과 DECISIONS.md 갱신 후 푸시
- 훅: SessionStart(시작·재개·압축 후 이 파일 주입), PreCompact(압축 직전 `docs/context/compact-log.md`에 상태 기록). 둘 다 `.claude/hooks/`
