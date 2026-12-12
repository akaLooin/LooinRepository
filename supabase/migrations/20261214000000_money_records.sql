-- 자산 기록 (2026-12-12, 이용자 요청): 지출·수입·옮김 기록, 주 계좌 하나, 지출마다 나가는 계좌.
-- Supabase SQL Editor에서 실행 (20261213000000 다음). 여러 번 실행해도 안전하다. 본인만 본다.

alter table money_accounts add column if not exists is_main boolean not null default false;
alter table money_plans add column if not exists account_id uuid;

create table if not exists money_records (
  id uuid primary key,
  user_id uuid not null references profiles(id) on delete cascade,
  kind text not null default 'out' check (kind in ('out', 'in', 'move')),
  amount bigint not null default 0 check (amount >= 0),
  account_id uuid,
  to_account_id uuid,
  title text not null default '' check (char_length(title) <= 60),
  category text not null default 'etc' check (char_length(category) between 1 and 20),
  day date not null default current_date,
  plan_id uuid,
  plan_period text check (plan_period is null or char_length(plan_period) <= 20),
  recorded_at timestamptz not null default now(),
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  deleted_at timestamptz
);
create index if not exists money_records_sync on money_records (user_id, updated_at);

drop trigger if exists money_records_updated on money_records;
create trigger money_records_updated before update on money_records
  for each row execute function set_updated_at();

alter table money_records enable row level security;
drop policy if exists own_money_records on money_records;
create policy own_money_records on money_records for all
  using (user_id = auth.uid()) with check (user_id = auth.uid());
revoke all on money_records from anon;

-- the app's sync pulls them too
create or replace function pull_changes(since timestamptz)
returns jsonb language sql stable security invoker as $$
  select jsonb_build_object(
    'server_time', now(),
    'profiles',         (select coalesce(jsonb_agg(p), '[]') from profiles p         where p.id = auth.uid() and p.updated_at > since),
    'user_settings',    (select coalesce(jsonb_agg(s), '[]') from user_settings s    where s.user_id = auth.uid() and s.updated_at > since),
    'categories',       (select coalesce(jsonb_agg(c), '[]') from categories c       where c.user_id = auth.uid() and c.updated_at > since),
    'routines',         (select coalesce(jsonb_agg(r), '[]') from routines r         where r.user_id = auth.uid() and r.updated_at > since),
    'todos',            (select coalesce(jsonb_agg(t), '[]') from todos t            where t.user_id = auth.uid() and t.updated_at > since),
    'ddays',            (select coalesce(jsonb_agg(d), '[]') from ddays d            where d.user_id = auth.uid() and d.updated_at > since),
    'reminders',        (select coalesce(jsonb_agg(m), '[]') from reminders m        where m.user_id = auth.uid() and m.updated_at > since),
    'diaries',          (select coalesce(jsonb_agg(y), '[]') from diaries y          where y.user_id = auth.uid() and y.updated_at > since),
    'event_categories', (select coalesce(jsonb_agg(k), '[]') from event_categories k where k.user_id = auth.uid() and k.updated_at > since),
    'events',           (select coalesce(jsonb_agg(e), '[]') from events e           where e.user_id = auth.uid() and e.updated_at > since),
    'notes',            (select coalesce(jsonb_agg(n), '[]') from notes n            where n.user_id = auth.uid() and n.updated_at > since),
    'money_accounts',   (select coalesce(jsonb_agg(a), '[]') from money_accounts a   where a.user_id = auth.uid() and a.updated_at > since),
    'money_plans',      (select coalesce(jsonb_agg(q), '[]') from money_plans q      where q.user_id = auth.uid() and q.updated_at > since),
    'money_records',    (select coalesce(jsonb_agg(w), '[]') from money_records w    where w.user_id = auth.uid() and w.updated_at > since)
  );
$$;

create or replace function purge_deleted() returns void
language plpgsql security definer set search_path = public as $$
begin
  delete from todos            where deleted_at < now() - interval '30 days';
  delete from routines         where deleted_at < now() - interval '30 days';
  delete from categories       where deleted_at < now() - interval '30 days';
  delete from ddays            where deleted_at < now() - interval '30 days';
  delete from reminders        where deleted_at < now() - interval '30 days';
  delete from diaries          where deleted_at < now() - interval '30 days';
  delete from events           where deleted_at < now() - interval '30 days';
  delete from event_categories where deleted_at < now() - interval '30 days';
  delete from notes            where deleted_at < now() - interval '30 days';
  delete from money_accounts   where deleted_at < now() - interval '30 days';
  delete from money_plans      where deleted_at < now() - interval '30 days';
  delete from money_records    where deleted_at < now() - interval '30 days';
end $$;
revoke execute on function purge_deleted() from public, anon, authenticated;
