# compact-log

대화 압축 직전 자동 기록 (PreCompact 훅). 최근 20개만 유지.

## 2026-11-04 02:44 UTC · auto
- 브랜치: claude/replica-skill-install-ll9jb4 · HEAD c6c6fb4
- 커밋 안 된 파일: 0개
- 최근 커밋:
  - c6c6fb4 test: test plan, edge cases and axe scan; fix long category names, direct-opened edit screens, checkbox state, image role
  - 33c47c8 build: sync display settings with the account (user_settings)
  - cc438a3 build: drag bottom sheets down to close; 할 일 정보 보기 as a sheet

## 2026-11-07 14:01 UTC · auto
- 브랜치: claude/replica-skill-install-ll9jb4 · HEAD d81d439
- 커밋 안 된 파일: 0개
- 최근 커밋:
  - d81d439 docs: phase 2 (friends) plan and the recordings it needs
  - 7f1e531 build: font choice and feed memo line limit in display settings
  - c03bb2b build: 오늘 할 일 home-screen widget (Android)

## 2026-11-12 08:32 UTC · auto
- 브랜치: claude/replica-skill-install-ll9jb4 · HEAD 3b3703a
- 커밋 안 된 파일: 20개
  - `pp/app.json`
  - `app/package-lock.json`
  - `app/package.json`
  - `app/src/app/_layout.tsx`
  - `app/src/components/StoredImage.tsx`
  - `app/src/components/TodoRow.tsx`
  - `app/src/components/index.ts`
  - `app/src/features/chat/ChatScreen.tsx`
  - `app/src/features/diary/DiaryScreen.tsx`
  - `app/src/features/home/HomeScreen.tsx`
- 최근 커밋:
  - 3b3703a feat: D-day 당일 포함 and a red circle on D-day dates; routine 종료 날짜 없음 switch
  - e57716c fix: chat field stays above the keyboard (B16) — keyboard height from window insets via react-native-keyboard-controller
  - ad9c91c build: crews as in the second recording — crew chat, ⋯ menu (members, my category, copy link, stop/resume recruiting, edit/delete), crew chips and crew home

## 2026-11-12 09:55 UTC · auto
- 브랜치: claude/replica-skill-install-ll9jb4 · HEAD bfc9dfb
- 커밋 안 된 파일: 0개
- 최근 커밋:
  - bfc9dfb feat: 여러 날 할 일 — to-dos over several days: thin lines on the calendar, a 긴 할 일 calendar with labelled bars, grey once done
  - 0f800b0 feat: drag a to-do onto a calendar date to move it there
  - 8d530a6 feat: 알림 in four tabs — 친구의 할 일, 친구의 일기, 받은 관심, 공지

## 2026-11-20 07:18 UTC · auto
- 브랜치: claude/replica-skill-install-ll9jb4 · HEAD a366521
- 커밋 안 된 파일: 7개
  - `pp/src/components/Calendar.tsx`
  - `app/src/features/home/CalendarPager.tsx`
  - `app/src/features/today/AgendaList.tsx`
  - `app/src/features/today/CalendarTab.tsx`
  - `app/src/theme/tokens.ts`
  - `replica/design/tokens.json`
  - `replica/design/tokens.light.json`
- 최근 커밋:
  - a366521 docs: handoff trim
  - bc7c0cf feat: design app — 홈 becomes a summary with shortcuts; 달력 is the day agenda under a month; picked day as a white cell, today grey
  - f338e6a docs: handoff trim

## 2026-11-23 02:31 UTC · auto
- 브랜치: claude/replica-skill-install-ll9jb4 · HEAD e2ebdd1
- 커밋 안 된 파일: 1개
  - `pp/src/features/today/parts.tsx`
- 최근 커밋:
  - e2ebdd1 fix: picked calendar day gets a fresh rounded box like today's; navigation-bar module loaded only when the APK has it, so the version stays 1.0.0 and phones keep getting updates (the last-week grid fix now reaches them)
  - c7a238b docs: handoff trim
  - 3e28ea4 feat: main app — sheets drawn in-app so the keyboard opens at once and stays between fields, auto focus on double-tap edit, bigger to-do title centred on its star, no checking off future days, deleting a manual routine's to-do brings back its + line, and skins (황혼의 재즈, 8비트 모험 with the Galmuri pixel font) in 설정 → 스킨

## 2026-11-23 15:02 UTC · auto
- 브랜치: claude/replica-skill-install-ll9jb4 · HEAD 91aacfc
- 커밋 안 된 파일: 5개
  - `pp/scripts/test-gcal.ts`
  - `supabase/functions/_shared/gcal.ts`
  - `supabase/functions/google-calendar/index.ts`
  - `supabase/tests/run.sh`
  - `supabase/migrations/20261127000000_google_more.sql`
- 최근 커밋:
  - 91aacfc fix: Google Calendar — a label colour goes as the label only (sending the old colorId too made Google show another colour); alarms match both ways: 알림 없음 is no alarm in Google too, Google's default alarm shows in 립마크 as it rings, all-day alarms convert between 9:00 and midnight; the one-time refresh also fills alarms
  - 51f5e24 fix: Google Calendar — a write Google refuses is reported (설정 → 구글 캘린더, 지금 맞추기) and a refused label is retried as an old colorId; a change made while a Google sync runs goes right after it
  - 7f08e7b docs: PC to-do — label colours, place and meetings filled in (51 events)

## 2026-12-08 11:58 UTC · auto
- 브랜치: claude/replica-skill-install-ll9jb4 · HEAD 7c6e712
- 커밋 안 된 파일: 3개
  - `pp/src/features/events/EventCheck.tsx`
  - `app/src/features/events/EventDayScreen.tsx`
  - `app/src/features/today/AgendaList.tsx`
- 최근 커밋:
  - 7c6e712 feat: 보기 설정 lists the 일정 카테고리 in their order with up/down arrows; the server's clean-up of a deleted Google calendar's category is less strict (held its events, none of a live calendar, nothing left shown)
  - 289f3db feat: skins — two new ones, 슈퍼메카닉 (gunmetal, steel edges, cockpit HUD with corner brackets, scan line, grid and status lights) and 신선놀음 (hanji and ink, layered ink mountains, drifting mist, plum petals, a seal); more life in the others (shooting stars and a dusk glow, pixel sparkles and clouds, hearts in three tints with glints, near and far snow and a snow bank)
  - 149fde9 fix: 하이브리드 모드 polish — checking an event redraws only that event (each event's times kept), the star sits centred in its own box, all-day chips keep the check on the left; manual routine rows use the to-do's text size; 보기 설정 sits in the day's title row; 강조 no longer covers the calendar's colour line

## 2026-12-09 01:16 UTC · auto
- 브랜치: claude/replica-skill-install-ll9jb4 · HEAD 9c3829e
- 커밋 안 된 파일: 0개
- 최근 커밋:
  - 9c3829e fix: a long diary scrolls with the keyboard up (the text field no longer takes the drag) and follows the new line when writing at the end
  - 383ec86 docs: HANDOFF back near its size (Google and 12-08 details moved to the build log)
  - bb7ccf8 feat: 립마크's own stickers (마크 친구들: the app's check star with a face and a librarian's marking-note prop each; old clover ids drawn as their 마크, the copy app keeps its clovers); the diary's 오늘의 노래 (title, singer, a link; ▶ plays it or searches YouTube; friends see it)

## 2026-12-12 04:14 UTC · auto
- 브랜치: claude/replica-skill-install-ll9jb4 · HEAD 70a6e60
- 커밋 안 된 파일: 13개
  - `pp/scripts/test-money.ts`
  - `app/src/app/_layout.tsx`
  - `app/src/data/rows.ts`
  - `app/src/data/store.ts`
  - `app/src/data/types.ts`
  - `app/src/features/home/HomeMenu.tsx`
  - `app/src/features/money/MoneyScreen.tsx`
  - `app/src/features/notes/NotesDrawer.tsx`
  - `app/src/features/notes/useNotesSwipe.ts`
  - `app/src/lib/money.ts`
- 최근 커밋:
  - 70a6e60 merge: lipmark-mcp from the remote branch
  - c52f801 feat: 자산 (only the owner sees it): accounts entered by hand, the month's fixed and expected spending, and this month's free money with a per-day amount; tables money_accounts and money_plans (SQL 20261212000000)
  - db7b30b fix: lipmark-mcp easier to connect and to trace

## 2026-12-12 11:57 UTC · auto
- 브랜치: claude/replica-skill-install-ll9jb4 · HEAD 328e9ec
- 커밋 안 된 파일: 0개
- 최근 커밋:
  - 328e9ec feat: 자산 기록 (지출 / 수입 / 옮김) with balances counted from them, one 주 계좌, account order, the account each spending leaves (지출 계좌 in the calendar description, else the 주 계좌); the circle checks the calendar too and takes the money out of that account (SQL 20261214000000)
  - 19fd690 feat: a 지출 캘린더 event checked off in 하이브리드 모드 counts as gone out in 자산
  - d6a34af fix: the right-to-left swipe opens 자산 on the phone (the side is picked before React Native's grant sets dx to 0); feat: 지출 캘린더 reads the amount from "지출 금액: ??원" in the description, the title stays the name

## 2026-12-16 05:19 UTC · auto
- 브랜치: claude/replica-skill-install-ll9jb4 · HEAD aef97d1
- 커밋 안 된 파일: 11개
  - `pp/package.json`
  - `app/scripts/test-sync.ts`
  - `app/src/components/Calendar.tsx`
  - `app/src/data/occurrences.ts`
  - `app/src/data/store.ts`
  - `app/src/data/sync.ts`
  - `app/src/features/home/CalendarPager.tsx`
  - `app/src/lib/events.ts`
  - `app/src/widget/taskHandler.tsx`
  - `app/scripts/test-repeat-days.ts`
- 최근 커밋:
  - aef97d1 feat: 매일 묻기 for daily fixed spendings (나갔어요 / 안 나갔어요 on 자산 and home, an evening notice while unanswered); the record sheet picks accounts from a list
  - 8579be1 Merge branch 'claude/replica-skill-install-ll9jb4' of https://github.com/akaLooin/LooinRepository into claude/replica-skill-install-ll9jb4
  - 50544a4 feat: spendings from an account kept out of the free money stay out of it and of 곧 나갈 돈; quick 지출 / 수입 / 옮김 buttons above the accounts; fix: a written spending keeps its account after a restart or a pull

## 2026-12-22 06:59 UTC · auto
- 브랜치: claude/replica-skill-install-ll9jb4 · HEAD 7294a43
- 커밋 안 된 파일: 0개
- 최근 커밋:
  - 7294a43 docs: PC-TODO 37 done (google-calendar redeployed)
  - 23f4a3a docs: PC-TODO 38 done (to_account_id confirmed by the schema check)
  - a260f09 ci: fix the schema check's indentation

## 2026-12-24 05:20 UTC · auto
- 브랜치: claude/replica-skill-install-ll9jb4 · HEAD ae1b6d1
- 커밋 안 된 파일: 5개
  - `pp/scripts/test-money-calendar.ts`
  - `app/src/features/events/EventSheets.tsx`
  - `app/src/features/events/SpendFields.tsx`
  - `app/src/features/money/DailyAsk.tsx`
  - `app/src/lib/moneyCalendar.ts`
- 최근 커밋:
  - ae1b6d1 fix: the daily question also covers daily 이체 and spendings that go out on 3 or more days of a week (weekday repeats, an event written for each day)
  - 2b6c5e7 fix: the daily spending question stays on home after it is answered (바꾸기), and the circle in 자산 answers only the days up to today instead of ending the question for the month
  - 929292f chore: drop test screenshots, ignore them in app/

## 2027-01-02 03:49 UTC · auto
- 브랜치: claude/replica-skill-install-ll9jb4 · HEAD df0d358
- 커밋 안 된 파일: 0개
- 최근 커밋:
  - df0d358 feat: 자산 기록 redesigned: one card a day with its total, newest day and latest time first, category icons, 지출 / 수입 / 옮김 filters, older days behind 더 보기
  - f1b9e2a fix: one time of a repeating spending event uses the 지출 계좌 and amount picked for it (they were ignored for the repeat's, so it left the 주 계좌); the daily question names the account
  - ae1b6d1 fix: the daily question also covers daily 이체 and spendings that go out on 3 or more days of a week (weekday repeats, an event written for each day)
