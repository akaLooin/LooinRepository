-- 하이브리드 모드 (2026-12-08, 이용자 요청): 여러 날 일정은 기본으로 체크 하나를 모든 날이 같이 쓰고, 일정마다
-- "날마다 따로 체크"를 켜면 하루씩 따로 끝냄 표시를 한다. 그 설정을 적어 두는 칸.
-- Supabase SQL Editor에서 실행 (20261202000000 다음). 여러 번 실행해도 안전하다. 구글 캘린더에는 올라가지 않는다.
alter table events add column if not exists done_each_day boolean not null default false;
