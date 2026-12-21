-- 자산 (2026-12-21, 이용자 요청): 이번 달 지출에 계좌 간 이체(direction 'move', 받는 계좌 to_account_id), 그리고
-- 분류별 예산(direction 'budget': 이번 달 그 분류 지출에 쓰려고 떼어 두는 돈). 여러 번 실행해도 안전하다.
alter table public.money_plans add column if not exists to_account_id uuid;
do $$
declare c record;
begin
  for c in select conname from pg_constraint
    where conrelid = 'public.money_plans'::regclass and contype = 'c' and pg_get_constraintdef(oid) like '%direction%'
  loop
    execute format('alter table public.money_plans drop constraint %I', c.conname);
  end loop;
end $$;
alter table public.money_plans add constraint money_plans_direction_check check (direction in ('out', 'in', 'move', 'budget'));
