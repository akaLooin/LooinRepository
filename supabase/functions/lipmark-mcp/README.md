# 립마크 MCP 서버 (Claude 연결)

Claude가 립마크의 할 일을 직접 보고, 더하고, 끝냄 표시를 할 수 있게 해 주는 서버 기능입니다 (2026-12-11).
앱 코드는 건드리지 않아서 새 APK도, 앱 업데이트도 필요 없습니다.

## Claude가 할 수 있는 것

| 도구 | 하는 일 |
| --- | --- |
| `list_todos` | 날짜별 할 일 보기 (오늘부터, 최대 31일치). 루틴으로 생기는 할 일도 앱과 똑같이 나옴 |
| `list_inbox` | 보관함(날짜 없는 할 일) 보기 |
| `list_categories` | 카테고리 목록 |
| `add_todo` | 할 일 더하기 (날짜·카테고리 지정, 또는 보관함) |
| `set_todo_done` | 끝냄 표시 / 되돌리기. 앱처럼 내일 이후 할 일은 아직 못 끝냄 |

지우기, 고치기, 일정·일기·친구 기능은 일부러 넣지 않았습니다.

## 안전장치

- 서버 주소 끝에 **긴 비밀 글자**가 붙어 있어야만 응답합니다. 틀리면 "없는 주소"(404)로 답합니다.
- 비밀 글자가 없거나 32자보다 짧게 설정되면 **아무도 못 들어옵니다.**
- `LIPMARK_MCP_USER_ID`로 정한 **한 사람(루인)의 행만** 읽고 씁니다. 다른 사람 데이터는 볼 수 없습니다.
- 그래서 **연결 주소 전체가 비밀번호**입니다. 채팅, 저장소, 스크린샷에 붙이지 마세요.
  새어 나간 것 같으면 아래 2단계에서 `LIPMARK_MCP_TOKEN`만 새로 만들면 예전 주소는 바로 막힙니다.

## 설치 (PC, PowerShell, 한 번만)

`<ref>` = Supabase 프로젝트 id (대시보드 주소의 `/project/` 뒤 글자).

1. 최신 코드 받기
   ```powershell
   cd C:\Users\User\LooinRepository
   git pull
   ```
2. 비밀 글자 만들어 Supabase에 저장하기 (화면에 나온 글자는 3단계에서 한 번만 씁니다)
   ```powershell
   $t = [guid]::NewGuid().ToString("N") + [guid]::NewGuid().ToString("N")
   npx.cmd supabase secrets set LIPMARK_MCP_TOKEN=$t --project-ref <ref>
   $t
   ```
3. 내 사용자 id 저장하기: Supabase 웹 → Authentication → Users → 내 계정 줄의 **UID** 복사 →
   ```powershell
   npx.cmd supabase secrets set LIPMARK_MCP_USER_ID=<복사한 UID> --project-ref <ref>
   ```
4. 서버 기능 올리기
   ```powershell
   npx.cmd supabase functions deploy lipmark-mcp --no-verify-jwt --project-ref <ref>
   ```
5. Claude에 연결하기: Claude 앱 → 설정 → 플러그인(또는 커넥터) → **사용자 지정 커넥터 추가**
   - 이름: `립마크`
   - 주소: `https://<ref>.supabase.co/functions/v1/lipmark-mcp/<2단계의 $t 글자>`
   - OAuth 칸은 비워 둡니다.
6. 확인: Claude에게 "립마크 오늘 할 일 보여줘"라고 해 보기.

## 개발자용

- `core.ts`: 도구와 MCP 응답(데이터베이스 없이 테스트 가능). 루틴 규칙은 `app/src/lib/routines.ts`의 `occursOn`과 같아야 함
- `index.ts`: 비밀 확인 + Supabase 연결 (서비스 키라서 모든 쿼리에 `user_id = 주인` 조건을 직접 붙임)
- 테스트: `node supabase/functions/lipmark-mcp/core.test.ts` (Node 22.18 이상)
- 타입 확인: `deno check supabase/functions/lipmark-mcp/index.ts`
- 시간대: 기본 Asia/Seoul. 바꾸려면 `LIPMARK_TIME_ZONE` 비밀 설정
