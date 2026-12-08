-- 하이브리드 모드 (2026-12-08, 이용자 요청): 일정도 할 일처럼 끝냄 표시. 끝낸 날(반복이면 그 회차의 날)을 적어 둔다.
-- Supabase SQL Editor에서 실행 (20261130000000 다음). 여러 번 실행해도 안전하다. 구글 캘린더에는 올라가지 않는다.
alter table events add column if not exists done_dates jsonb not null default '[]';
