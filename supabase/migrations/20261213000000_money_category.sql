-- 자산: 지출 분류 (user, 2026-12-12: categories and filters for the spending list).
-- Until this runs, the phone keeps changed spending rows waiting and sends them afterwards.
alter table public.money_plans add column if not exists category text not null default 'etc';
alter table public.money_plans drop constraint if exists money_plans_category_check;
alter table public.money_plans add constraint money_plans_category_check check (char_length(category) between 1 and 20);
