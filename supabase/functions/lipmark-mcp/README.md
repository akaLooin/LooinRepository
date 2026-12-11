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

## 설치: 휴대폰 브라우저로 (PC 없이, 한 번만)

이 PR이 작업 브랜치에 합쳐지면 GitHub Actions(`.github/workflows/deploy-lipmark-mcp.yml`)가 서버에 자동으로 올립니다.
그 전에 아래 1~3을 해 두면 됩니다. 비밀 글자는 채팅이나 저장소에 붙이지 마세요.

1. **비밀 글자 만들기**: Supabase 웹 → 프로젝트 → SQL Editor → New query → 아래 한 줄 Run → 나온 64자 글자 복사
   ```sql
   select replace(gen_random_uuid()::text, '-', '') || replace(gen_random_uuid()::text, '-', '');
   ```
2. **Supabase에 비밀 2개 저장**: Edge Functions → Secrets → Add new secret
   - `LIPMARK_MCP_TOKEN` = 1번 글자
   - `LIPMARK_MCP_USER_ID` = Authentication → Users → 내 계정의 **UID**
3. **GitHub에 배포 열쇠 저장**
   - supabase.com → 오른쪽 위 계정 → Account preferences → **Access Tokens** → Generate new token (이름 `github-deploy`) → 복사
   - github.com → LooinRepository → Settings → Secrets and variables → Actions → New repository secret → Name `SUPABASE_ACCESS_TOKEN`, Secret = 복사한 토큰
   - 프로젝트 주소는 이미 있는 `SUPABASE_URL` 비밀에서 읽습니다.
4. **합치기**: PR을 작업 브랜치에 합치면 Actions의 "립마크 MCP deploy"가 돌면서 올립니다.
   이미 합친 뒤에 3번을 했다면: Actions → 립마크 MCP deploy → 마지막 실행 → Re-run all jobs.
5. **Claude에 연결**: Claude 앱 → 설정 → 플러그인(또는 커넥터) → **사용자 지정 커넥터 추가**
   - 이름: `립마크`
   - 주소: `https://<ref>.supabase.co/functions/v1/lipmark-mcp/<1번 글자>` (`<ref>` = Supabase 대시보드 주소의 `/project/` 뒤 글자)
   - OAuth 칸은 비워 둡니다.
6. 확인: Claude에게 "립마크 오늘 할 일 보여줘"라고 해 보기.

## 연결이 안 될 때

Supabase 웹 → Edge Functions → `lipmark-mcp` → **Logs**에서 Claude가 연결을 시도한 시각의 줄을 봅니다. 키는 로그에 나오지 않습니다.

| 로그 | 뜻 / 할 일 |
| --- | --- |
| 아무 줄도 없음 | 주소의 앞부분(`https://<ref>.supabase.co/functions/v1/lipmark-mcp/`)이 틀림. 프로젝트 id와 철자 확인 |
| `not set up` | Edge Functions → Secrets의 `LIPMARK_MCP_TOKEN`(32자 이상)이나 `LIPMARK_MCP_USER_ID`(UID 모양)가 비었거나 잘못됨 |
| `key is missing` | 주소 끝에 `/` 와 키가 빠짐 |
| `key does not match` | 주소 끝의 키와 Secrets의 키가 다름. 두 길이가 같이 나오니 비교 (보통 64) |
| `ok: initialize` | 서버까지는 잘 옴. Claude 쪽에서 커넥터를 다시 연결해 보기 |

## 설치: PC로 (PowerShell, 위 대신)

1. `cd C:\Users\User\LooinRepository` → `git pull`
2. 위 1~2번처럼 Supabase에 비밀 2개 저장 (또는 `npx.cmd supabase secrets set LIPMARK_MCP_TOKEN=<글자> --project-ref <ref>`)
3. `npx.cmd supabase functions deploy lipmark-mcp --no-verify-jwt --project-ref <ref>`
4. 위 5~6번

## 개발자용

- `core.ts`: 도구와 MCP 응답(데이터베이스 없이 테스트 가능). 루틴 규칙은 `app/src/lib/routines.ts`의 `occursOn`과 같아야 함
- `index.ts`: 비밀 확인 + Supabase 연결 (서비스 키라서 모든 쿼리에 `user_id = 주인` 조건을 직접 붙임)
- 테스트: `node supabase/functions/lipmark-mcp/core.test.ts` (Node 22.18 이상)
- 타입 확인: `deno check supabase/functions/lipmark-mcp/index.ts`
- 시간대: 기본 Asia/Seoul. 바꾸려면 `LIPMARK_TIME_ZONE` 비밀 설정
