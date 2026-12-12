-- 지출 캘린더: the amount and account written in the event sheet (user, 2026-12-12: not in the description).
-- Kept only in 립마크 (Google never sees them; a change made in Google keeps them). Until this runs, the phone keeps
-- events with these set waiting and sends them afterwards.
alter table public.events add column if not exists spend_amount bigint;
alter table public.events drop constraint if exists events_spend_amount_check;
alter table public.events add constraint events_spend_amount_check check (spend_amount is null or spend_amount between 1 and 999999999999);
alter table public.events add column if not exists spend_account_id uuid;
