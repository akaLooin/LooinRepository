# Browser checks

Each script drives the web build in Chromium (Playwright) at 411×891 and prints a JSON result with any console errors.
They run against **demo mode** (no Supabase keys), so the sample data is the same every time.

```bash
npx expo export --platform web --output-dir /tmp/web     # build without .env.local values
node e2e/serve.js /tmp/web &                              # serves on http://localhost:8765 with SPA fallback
node e2e/slice.js /tmp/shots                              # second argument: where screenshots go
```

| script | covers |
| --- | --- |
| slice.js | home: add, check, to-do menu, 내일 또 하기, top menu |
| cat.js | categories: hex colour, visibility, new, end, delete |
| rt.js | routines: occurrences on home, manual-add row, repeat, time, new |
| pend.js | manual-add routine row adds with one tap |
| dd.js | D-days: list, new repeating, delete |
| home-options.js | calendar filter, 리스트 메뉴 (hide done, collapse), input at top |
| capture-for-diff.js | screenshots in the reference states for replica-diff |
| edge.js | edge cases from replica/test-plan.md (empty/long/emoji input, double submit, back mid-edit, long names, past D-day, direct-opened edit, 360 wide) and an axe scan |
| calendar.js | calendar swipe/arrows page months (1st / last day picked), title → today, edit mode and draft kept across days |
| auth.js | 비밀번호 찾기 screen, e-mail check, server error message (build with dummy keys, see the file) |
| settings.js | every 설정 row opens its screen; profile ID check, 관심사, 성별, 생년월, privacy sheet, FAQ, 마이 gear |
| menus.js | the to-do menu rows for today/past × done/undone match the original's four menus |
| sheets.js | drag sheets down to close, short drag springs back, 정보 보기 as a sheet, header buttons still tap |
| photos.js | proof photo, profile photo, diary photo (pass an image path as the 3rd argument) |
| inbox-listmenu.js | 보관함 as the page left of home (button, swipe there and back, add, 오늘하기) and 리스트 메뉴 |
| drag.js | hold-and-drag reorder: categories, D-days, home to-dos (survives reload), a to-do dragged into another category, routines |
| tm.js | timer start/pause, survives reload, info screen |
| chat.js | 대화 (demo): unread dot on 보내기, list → conversation, send text / big emoji / emoji panel, 전송됨 on the last one, read after opening, new conversation from a profile |
| todo-calendar.js | 할 일 캘린더 from the home menu: to-dos in each day, 설정 → 화면 limit → "+n", week view, tapping a day opens home on it |
| crew.js | 크루: row in 둘러보기, crew page ranking/medal/crown, 참가 신청 → 참가 신청 중 → cancel, 크루란? FAQ, search, 만들기 (confirm, toast), crew chat, ⋯ menu, 모집 중단, 수정, crew chip → crew home + add |
| diary.js | 일기 from the button next to the profile: sticker on top, 기분 온도 from the bottom button, colour grid, 임시 저장 on leaving and back next time, sticker beside the profile, sheet ⋯ → 삭제 |
| feed.js | 친구 소식 in 둘러보기: a followed friend's finished to-dos and diary, sticker reaction, 피드에서 좋아요 보이기 off, search replaces it |
| friends.js | demo people: friend chip → friend home, heart → emoji/sticker reaction and take back, their diary (sheet, sticker reaction), 주간 보기, 둘러보기 search → profile → follow (clovers) / request, profile's home button, 알림, 마이 counts → 친구 lists |
| st.js | display settings (theme, week start), profile edit |
| dy.js | diary: mood, text, background, reopen, empty removes |
| photo-view.js | 사진 크게 보기: a to-do photo opens full screen, ⋯ → 사진 저장 (no 신고하기 on my own photo), close |
| pomodoro.js | 뽀모도로 from the timer's ⋯: 5-minute stepper, countdown, pause, 그만하기, the end records the time, back to 스톱워치 |
| search.js | 할 일·일기 검색 from the home top: empty hint, highlighted hit under its day, 일기 filter, nothing found, a result opens home on its day |
| alerts.js | 알림 tabs: 친구의 할 일 / 친구의 일기 (feed by kind), 받은 관심, 공지; the tab is remembered |
| drag-date.js | hold a home to-do and drop it on a calendar date: the date lights up, the to-do moves there (after reload too). Tall window, so the to-do and the calendar are both on screen |
| events.js | 일정: ▼ one-tap switch, nothing under the 일정 캘린더, hour grid, tap 14:00 → 알림 없음, minute wheel → 저장, tap selects (handles, 수정/삭제), stretch, hold-and-move, tap beside lets go, 수정 → 종일, reload, 삭제, scroll on into the next day, old 여러 날 할 일 → event |
| important.js | 중요한 날: hold a to-do's check → its day glows (again: off; a tap still checks); 강조 sits right of 수정 on a selected event, the editor switch follows, the bar glows on the 일정 캘린더 and the day on the 할 일 캘린더 |
| rm.js | reminders add/duplicate/delete, to-do alarm |

Unit tests (no browser): `npm test`.
| saved-copy.js | the saved copy: first save writes every table, reload keeps a new to-do, an old one-entry copy still loads and is rewritten |
| typing.js | (main app build, `APP_VARIANT=design`; first argument: address) Korean composed letter by letter: the app never rewrites a word field while typing; adding or ✕ empties it |
| daily-ask.js | (main app build; address, then a folder for screenshots) 매일 나가는 지출: asked on home, stays after the answer, 바꾸기, the circle in 자산 answers only days up to today, 매일 묻기 after a whole-month mark |
| spend-account.js | (main app build; address, then a folder for screenshots) 지출 계좌 picked for one time or the whole of a repeating 지출 캘린더 event: the answered spending leaves that account |
| money-records.js | (main app build; address, then a folder for screenshots) 자산 기록: the month calendar and the months before, then the list: a card a day in order, totals, filters, 더 보기, a row opens its sheet |
