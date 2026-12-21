# PC가 생기면 할 일 (모아 둔 목록)

이용자 요청 (2026-11-23): "PC 사용 가능하다고 하면 지난 것들까지 합해서 PC로 무엇을 해야 하는지 쭉 알려 달라."
→ 이용자가 "PC 돼" 하면 이 파일을 기준으로, **아직 안 한 것만** 순서대로 한 단계씩 안내한다. 끝난 항목은 ✅로 바꾸고 날짜를 적는다.
자세한 원문은 `replica/backend.md`의 번호. 경로는 모두 `C:\Users\User\LooinRepository\...`.

## A. Supabase SQL 실행 (폰 브라우저로도 가능)
Supabase 웹 → 프로젝트 → SQL Editor → New query → 파일 내용 전부 붙여 넣고 Run. 여러 번 실행해도 안전함. **위에서부터 순서대로.**
- ✅ (11-23) `supabase\migrations\20261109000300_crews2.sql` (크루 2차)
- ✅ (11-23) `supabase\migrations\20261112000000_my_features.sql` (디데이 당일 포함·신고·여러 날 할 일)
- ✅ (11-23) `supabase\migrations\20261120000000_important.sql` (중요 표시)
- ✅ (11-23) `supabase\migrations\20261124000000_event_repeat_categories.sql` (일정 반복·일정 카테고리)
- ✅ (11-23) `supabase\migrations\20261125000000_google_calendar.sql` (구글 캘린더, 바로 위 것 다음에)
- ✅ 20261107~20261109000200, 20261118000000_events, 20261121000000_admin, 20261122000000_admin_live

## B. Supabase 대시보드 설정 (폰 브라우저로도 가능)
- ✅ (11-23, 이미 있었음) 비밀번호 찾기 링크: Authentication → URL Configuration → Redirect URLs → `todomateclone://**` 추가 (backend.md 8)
- ✅ (11-23, 이미 있었음) 크루 대화 푸시: Database → Webhooks → `push-crew-messages`, 표 `crew_messages`, 헤더 `x-push-secret` (backend.md 17, 아래 C의 push 다시 올리기 뒤에)

## C. PC에서 (PowerShell)
1. ✅ (11-23) 최신 코드 받기: `cd C:\Users\User\LooinRepository` → `git pull`
2. ✅ (11-23) 부품 설치: `cd app` → `npm.cmd install`
3. ✅ (11-23) 서버 함수 올리기 (`C:\Users\User\LooinRepository`에서, `<ref>` = Supabase 주소의 프로젝트 id):
   - ✅ (11-23) `npx.cmd supabase functions deploy push --no-verify-jwt --project-ref <ref>` (크루 대화 푸시, backend.md 17)
   - ✅ (11-23) `npx.cmd supabase functions deploy admin-broadcast --project-ref <ref>` (관리자 앱 전체 알림, backend.md 23.2) — 했는지 미확인
   - ✅ (11-23) `npx.cmd supabase functions deploy google-calendar --no-verify-jwt --project-ref <ref>` (D를 먼저)
4. ✅ (12-05, 립마크·관리자 새 APK 설치 완료) (11-23 시도: expo 무료 요금제의 이번 달 안드로이드 빌드 횟수를 다 써서 실패 → **12월 1일 이후** 다시. 유료 Starter로 바로 할 수도 있음) 새 APK 빌드 (`C:\Users\User\LooinRepository\app`에서). **빌드 전에 `git pull` → `npm.cmd install` 먼저**(11-23 expo-splash-screen 추가: 시작 화면이 흰색 → 립마크 짙은 초록). 앱 이름·아이콘(립마크), 내비게이션 바 색, 픽셀 글꼴, 새 네이티브 부품이 이때 들어감. 데이터는 그대로:
   - ✅ 메인 앱(립마크): `npx.cmd eas-cli@latest build -p android --profile design`
   - ✅ 관리자 앱: `npx.cmd eas-cli@latest build -p android --profile admin`
   - [ ] 복사 앱(원할 때만): `npx.cmd eas-cli@latest build -p android --profile preview`

## D. 구글 캘린더 연동 준비 (backend.md 28, PC 권장)
1. ✅ (11-23, 프로젝트 libmark) https://console.cloud.google.com → 새 프로젝트 → API 및 서비스 → 라이브러리 → **Google Calendar API** → 사용
2. ✅ (11-23, 프로덕션 단계) (홈페이지·개인정보처리방침 주소 필요: 브랜딩에 https://github.com/akaLooin/LooinRepository 와 https://github.com/akaLooin/LooinRepository/blob/claude/replica-skill-install-ll9jb4/docs/privacy.md) Google 인증 플랫폼(OAuth 동의 화면): 앱 이름 `립마크`, 대상 **외부**, 데이터 액세스 → 범위 `calendar.events`, `calendar.calendarlist.readonly`, `openid`, `email` 추가 → 대상 → **앱 게시**(테스트 상태면 7일마다 연결이 끊김)
3. ✅ (11-23) 클라이언트 만들기 → **웹 애플리케이션** → 승인된 리디렉션 URI `https://<ref>.supabase.co/functions/v1/google-calendar/callback` → 클라이언트 ID·보안 비밀 복사 (채팅·저장소에 붙이지 않기)
4. ✅ (11-23) Supabase → Edge Functions → Secrets: `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET`, `GOOGLE_STATE_SECRET`(아무 긴 글자), `GOOGLE_CRON_SECRET`(다른 긴 글자)
5. ✅ (11-23) C-3의 google-calendar 올리기
6. ✅ (11-23) 15분마다 자동 맞추기: Database → Extensions → `pg_cron`, `pg_net` 켜기 → SQL Editor에 backend.md 28.7의 한 줄 (ref와 cron 비밀 넣어서)
7. ✅ (11-23, 연결됨) 폰: 프로필 → 구글 캘린더 → 구글 계정 연결하기 → 동의 ("확인되지 않은 앱"이 뜨면 고급 → 립마크(으)로 이동) → 연동할 캘린더 고르기
8. ✅ (11-23) 연결 뒤 앱으로 바로 돌아오게 고친 서버 기능 다시 올리기: `git pull` → `npx.cmd supabase functions deploy google-calendar --no-verify-jwt --project-ref <ref>` (Supabase 기본 주소는 웹페이지를 못 보여 줘서 안내 페이지 글자가 깨졌음)

9. ✅ (11-23) 캘린더 색 바뀜 따라가기 + 구글이 알려 주는 일정 색 목록 + 연결 전 립마크 일정은 절대 안 올림 반영(11-23; 올린 뒤 설정 → 구글 캘린더에 "일정 색 n가지"가 보이는지 확인): `git pull` → `npx.cmd supabase functions deploy google-calendar --no-verify-jwt --project-ref <ref>`
10. ✅ (11-23, found 0 · removed 0: 서버가 올린 립마크 일정은 없었음) (1회만) 립마크에서 올라간 일정을 구글에서 빼기: 9번 올린 뒤 SQL Editor에서 `net.http_post(... body {"action":"remove-app-uploads"}, 헤더 x-cron-secret)` 한 번 → `select status_code, content from net._http_response order by id desc limit 1;`로 결과 확인
11. ✅ (11-23, items 957 · colorId 73 · eventLabelId 83 · 라벨 정의는 calendars 권한 필요) 서버 다시 올리기(보기만 캘린더 보호 등) → **1회만** 색 다시 맞추기: SQL Editor에서 `net.http_post(... body {"action":"refresh-colors"}, 헤더 x-cron-secret)` → 10~30초 뒤 `select status_code, content from net._http_response order by id desc limit 1;` 결과를 Claude에게(`colours`에 colorId·다른 색 필드 개수가 나옴)
12. ✅ (11-23, 권한 받음·라벨 24개 확인) 구글 라벨 색: Google 인증 플랫폼 → 데이터 액세스 → 범위 `calendar.calendars.readonly` 추가·저장 → 서버 올리기 → 립마크 구글 캘린더 → "구글 권한 다시 받기" → SQL로 `labels-probe` 다시 → 결과를 Claude에게
13. ✅ (11-23, updated 51) **SQL 먼저** `supabase\migrations\20261126000000_event_details.sql`(장소·화상 회의 칸) → 서버 올리기 → SQL로 `refresh-colors` 한 번 더(라벨 색 + 장소·회의 링크를 기존 일정에도, `updated`에 고친 개수)
14. ✅ (11-23) 색 바꾸기가 구글에 안 감 → 서버 올리기(구글이 거절하면 이유 기록, 라벨 거절 시 colorId로 다시) → 색 바꾸고 지금 맞추기 → 빨간 글씨 나오면 Claude에게
15. ✅ (11-23, items 959 · updated 0) 색이 다르게 감·알림 없음인데 알림 생김 → 서버 올리기 → `refresh-colors` 한 번(알림도 구글 그대로 맞춤) → 색이 틀어졌던 일정은 립마크에서 색 다시 고르기
16. ✅ (11-23, SQL·서버·refresh 완료, 폰 확인 중) (15와 한 번에) 구글 항목 전부 + 실시간 + "이 일정만" 고침: **SQL 먼저** `supabase\migrations\20261127000000_google_more.sql`(알림 여러 개·참석자·시간대·첨부·회차 표시·실시간) → `git pull` → `npx.cmd supabase functions deploy google-calendar --no-verify-jwt --project-ref <ref>` → 15의 `refresh-colors` 한 번 → 폰에서 립마크 업데이트 후 설정 → 구글 캘린더 → 지금 맞추기(이때 구글 "바로 알림" 연결이 생김) → 확인: 구글에서 일정 하나 고치고 몇 초 안에 립마크에 바뀌는지, 립마크에서 반복 일정 하나를 "이 일정만" 고쳤을 때 구글의 다른 회차가 그대로인지
17. ✅ (11-25) (11-23, 원인: 라벨은 주소에 `eventLabelVersion=1`이 있어야 구글이 받음 → 고침) 벚꽃을 골랐는데 구글에서 초록: 서버가 구글이 라벨을 받았는지 확인하고, 안 받았으면 가장 가까운 기본 색으로 다시 올리고 립마크 색도 구글에 보이는 색으로 맞춤 → `git pull` → `npx.cmd supabase functions deploy google-calendar --no-verify-jwt --project-ref <ref>` → 색 다시 바꾸고 설정 → 구글 캘린더의 빨간 글씨 확인
18. ✅ (11-25) (11-23) 립마크에서 바꾼 색이 구글에 늦게 감 → 빠른 올리기(립마크 변경만 바로, 캘린더 목록·당겨오기는 건너뜀): `git pull` → `npx.cmd supabase functions deploy google-calendar --no-verify-jwt --project-ref <ref>` → 폰 지금 업데이트 → 색 바꿔서 몇 초 걸리는지 확인
19. ✅ (11-25) (11-23, 급하지 않음: 앱이 이미 모든 캘린더를 연동으로 바꿈) 계정의 캘린더 전부 연동(새로 생긴 캘린더도 처음부터): `git pull` → `npx.cmd supabase functions deploy google-calendar --no-verify-jwt --project-ref <ref>` (18과 한 번에)
20. ✅ (11-25, 서버 올림·멈춤 풀림·복사본 약 600개 정리, left 0; 반복이 아닌 것뿐 아니라 똑같이 두 번 저장된 반복도 정리) (11-24 새벽: 복사본이 계속 늘어나 폰에서 `update google_accounts set sync_lock = '2099-01-01';`로 맞추기를 멈춰 둠 → **서버 올린 뒤** `update google_accounts set sync_lock = null;`로 다시 켜기) (11-23, **가장 먼저**) 저장하면 구글 일정이 하나 더 생김(원인: 서버가 일정·연결을 1000개까지만 읽음 → 연결을 못 읽은 일정을 새로 올림) → `git pull` → 서버 올리기(18·19도 같이 됨) → SQL로 복사본 세기 `remove-copies` + `"dry":true` → 숫자를 Claude에게 → 괜찮으면 `"dry":false`로 한 번(같은 캘린더·제목·날짜·시간·반복인 일정 중 가장 오래된 것만 남기고 립마크·구글에서 지움)
21. ✅ (11-25, SQL·push 올림; 두 계정 실제 확인은 나중에) (11-24) 친구 = 서로 팔로우, 반응·응원(독려)은 친구만: **SQL** `supabase\migrations\20261128000000_friends_mutual.sql` → 푸시 함수 다시 올리기(응원 알림 문구) `npx.cmd supabase functions deploy push --no-verify-jwt --project-ref <ref>` → 친구 화면에서 안 끝난 할 일의 확성기 버튼 확인
22. ✅ (11-26) 일정 공개 범위(일정 카테고리·구글 캘린더별, 기본 나만): **SQL** `supabase\migrations\20261129000000_event_visibility.sql` (서버 함수 올리기는 필요 없음)
23. ✅ (12-08, 서버 올림·지금 맞추기) (11-26) 립마크에서 구글 캘린더를 고른 일정이 구글에 안 올라감(원인: 연결 전에 만든 일정은 서버가 막고 있었음 → 직접 고른 것은 올리도록 바꿈. 새 일정의 빈 라벨도 안 보냄) → `git pull` → `npx.cmd supabase functions deploy google-calendar --no-verify-jwt --project-ref <ref>` → "🎂 화린이 생일"·"💵 월급날"이 몇 초 안에 구글에 생기는지 확인
24. ✅ (12-08, SQL 실행) (12-07, 폰으로도 가능) 메모장: **SQL** `supabase\migrations\20261130000000_notes.sql` (그 전에는 메모가 폰에만 있고 실행하면 서버로 올라감)
25. ✅ (12-08, 서버 올림·지금 맞추기) (12-08) 구글에서 지운 캘린더의 일정 카테고리가 공개 범위·순서 목록에 남음 → 서버 올리기 `git pull` → `npx.cmd supabase functions deploy google-calendar --no-verify-jwt --project-ref <ref>` → 설정 → 구글 캘린더 → 지금 맞추기 → 남아 있던 카테고리가 사라졌는지 확인 (23번과 한 번에)
26. ✅ (12-08, SQL 실행) (12-08, 폰으로도 가능) 하이브리드 모드: **SQL** `alter table events add column if not exists done_dates jsonb not null default '[]';` (파일 `supabase\migrations\20261201000000_event_done.sql`) — 하이브리드 모드를 켜고 일정을 체크하기 **전에** 실행(안 하면 체크한 일정은 폰에서 기다림)
27. ✅ (12-08, 서버 올림·지금 맞추기) (12-08, SQL은 실행함 → 서버 올리기만 남음) 립마크에만 있는 변경(하이브리드 모드 체크 등)은 구글에 다시 쓰지 않게: **SQL** `alter table google_event_links add column if not exists fields_hash text;` → 서버 올리기(23·25번과 한 번에)
28. ✅ (12-08 서버 올림) (12-08) 지운 구글 캘린더의 카테고리가 아직 보기 설정에 남음 → 정리 규칙 완화한 서버 올리기 `git pull` → `npx.cmd supabase functions deploy google-calendar --no-verify-jwt --project-ref <ref>` → 지금 맞추기. 그래도 남으면 SQL 진단 결과를 Claude에게 — 진단 결과(12-08): "Talestoipia 소설"은 일정이 하나도 없던 카테고리라 서버 규칙(일정 있던 것만 지움)으로는 안 지워짐 → 폰에서 SQL 한 줄로 지움(Claude가 채팅에 줌). 서버 배포는 다른 경우를 위해 그대로 해 둠

## E. 나중에 (선택)
- [ ] 구글 앱 인증(검증) 신청: 지금은 연결할 때 "확인되지 않은 앱" 경고가 한 번 뜸(혼자·100명 이하는 그대로 써도 됨). 없애려면 내 도메인, 그 도메인의 홈페이지·개인정보처리방침, 사용 영상 등을 내고 구글 심사(몇 주)를 받아야 함. 다른 사람에게 앱을 공개할 때 진행
29. ✅ (12-08 실행 완료) (12-08) 하이브리드 모드 "날마다 따로 체크" 저장 칸: **SQL** `supabase\migrations\20261203000000_event_done_each_day.sql` (한 줄, 폰 브라우저 SQL Editor로도 됨). 실행 전엔 이 스위치를 켠 일정만 폰에 머물다 실행 후 올라감
30. ✅ (12-08 라벨 이름 폰에서 확인) 구글 라벨 이름 표시: 28번과 같은 서버 올리기 한 번으로 됨 → 폰에서 앱을 껐다 켜기(자동으로 라벨을 새로 받음) → 구글 캘린더에 올리는 일정의 색에서 라벨 이름 확인. 이름이 안 나오면 Claude가 labels-probe로 구글의 이름 항목을 찾음
31. [x] ✅ (12-09 실행 완료) 오늘의 노래 저장 칸: **SQL** `supabase\migrations\20261204000000_diary_song.sql` (폰 브라우저 SQL Editor로도 됨). 실행 전엔 노래를 넣은 일기만 폰에 머물다 실행 후 올라감
32. [x] ✅ (12-09 배포 완료) 새 스티커("mark.*")로 반응하면 푸시 문구가 "스티커로"가 되게: 푸시 함수 다시 올리기 `git pull` → `npx.cmd supabase functions deploy push --no-verify-jwt --project-ref <ref>` (안 하면 문구에 스티커 이름표가 그대로 보임)
33. ✅ (12-12) 자산 저장 칸: **SQL** `supabase\migrations\20261212000000_money.sql` (PC에서 `git pull` 후 메모장으로 열어 복사 → SQL Editor). 실행 전엔 자산·지출이 폰에만 저장되고, 실행 후 서버에 올라가 다른 폰에서도 보임(본인만)

34. ✅ (12-12) 지출 분류 칸: **SQL** `supabase\migrations\20261213000000_money_category.sql` (PC에서 `git pull` 후 메모장으로 열어 복사 → SQL Editor). 실행 전엔 새로 적거나 고친 지출이 폰에서 기다렸다가, 실행 후 서버로 올라감
35. ✅ (12-12) 자산 기록·주 계좌·지출 계좌: **SQL** `supabase\migrations\20261214000000_money_records.sql` (PC에서 `git pull` 후 메모장으로 열어 복사 → SQL Editor). 실행 전엔 기록과 고친 계좌·지출이 폰에서 기다렸다가 실행 후 올라감
36. ✅ (12-21 실행, 스키마 확인 OK) (12-12) 일정의 지출 금액·지출 계좌: **SQL** `supabase\migrations\20261215000000_event_spend.sql` (PC에서 `git pull` 후 메모장으로 열어 복사 → SQL Editor). 실행 전엔 금액·계좌를 적은 일정이 폰에서 기다렸다가 실행 후 올라감
37. [ ] (12-21, SQL ✅ 12-21 실행 · 남은 것: google-calendar 다시 올리기) 시작과 끝이 같은 시각인 일정: **SQL** `supabase\migrations\20261221000000_event_zero_length.sql` (SQL Editor에 붙여 Run; 폰 브라우저로도 가능). 실행 전엔 그런 일정이 폰에서 기다렸다가 실행 후 올라감. **그리고 PC에서** `cd C:\Users\User\LooinRepository` → `git pull` → `npx.cmd supabase functions deploy google-calendar --no-verify-jwt --project-ref <ref>` (구글에서 만든 같은 시각 일정이 1시간짜리로 바뀌지 않게)
38. ✅ (12-21 실행, 스키마 확인 OK) (12-21) 자산의 계좌 간 이체·예산: **SQL** `supabase\migrations\20261222000000_money_move_budget.sql` (SQL Editor에 붙여 Run; 폰 브라우저로도 가능). 실행 전엔 이체·예산이 폰에서 기다렸다가 실행 후 올라감
## F. 립마크를 Claude에 연결 (2026-12-11, `supabase\functions\lipmark-mcp\README.md`, 폰 브라우저로도 가능)
이용자 요청 (2026-12-11): Claude가 립마크 할 일을 직접 보게 "직접 연결". PC 없이도 되게 GitHub Actions가 배포함. 순서와 명령은 위 README.
- [x] ✅ (12-12 연결 확인: Claude가 카테고리를 읽음) Supabase Edge Functions → Secrets: `LIPMARK_MCP_TOKEN`(SQL로 만든 64자, 연결 주소의 일부라 비밀번호처럼 보관), `LIPMARK_MCP_USER_ID`(Authentication → Users의 내 UID)
- [x] ✅ GitHub 저장소 비밀 `SUPABASE_ACCESS_TOKEN` (supabase.com Access Tokens) → PR 합치면 자동 배포
- [x] ✅ Claude 설정 → 플러그인(커넥터) → 사용자 지정 커넥터 추가: `https://<ref>.supabase.co/functions/v1/lipmark-mcp/<토큰>`
