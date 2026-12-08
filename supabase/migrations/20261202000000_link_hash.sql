-- 구글로 마지막에 보낸 내용의 지문 (2026-12-08): 립마크에만 있는 변경(하이브리드 모드의 끝냄 표시 등)은 구글에 다시 쓰지 않게.
-- Supabase SQL Editor에서 실행 (20261201000000 다음). 여러 번 실행해도 안전하다.
alter table google_event_links add column if not exists fields_hash text;
