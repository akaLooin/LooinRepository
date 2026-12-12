-- 자산 (2026-12-12, 이용자 요청): 지금 있는 돈(통장·현금·적금)과 이번 달 고정·예상 지출로 여유 자금을 본다.
-- Supabase SQL Editor에서 실행 (20261204000000 다음). 여러 번 실행해도 안전하다. 자산은 본인만 본다(친구·팔로워에게 안 보임).

create table if not exists money_accounts (
  id uuid primary key,
  user_id uuid not null references profiles(id) on delete cascade,
  name text not null default '' check (char_length(name) <= 40),
  amount bigint not null default 0,
  spendable boolean not null default true,
  sort_order int not null default 0,
  amount_at timestamptz not null default now(),
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  deleted_at timestamptz
);
create index if not exists money_accounts_sync on money_accounts (user_id, updated_at);

create table if not exists money_plans (
  id uuid primary key,
  user_id uuid not null references profiles(id) on delete cascade,
  title text not null default '' check (char_length(title) <= 60),
  amount bigint not null default 0 check (amount >= 0),
  direction text not null default 'out' check (direction in ('out', 'in')),
  repeat text not null default 'monthly' check (repeat in ('once', 'daily', 'weekly', 'monthly', 'yearly')),
  every smallint not null default 1 check (every between 1 and 365),
  start date not null default current_date,
  no_date boolean not null default false,
  done_months text[] not null default '{}',
  sort_order int not null default 0,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  deleted_at timestamptz
);
create index if not exists money_plans_sync on money_plans (user_id, updated_at);
-- 반복 (12-12 두 번째): 처음 버전을 이미 실행했어도 칸이 생기게
alter table money_plans add column if not exists repeat text not null default 'monthly';
alter table money_plans add column if not exists every smallint not null default 1;
alter table money_plans add column if not exists start date not null default current_date;
alter table money_plans add column if not exists no_date boolean not null default false;

drop trigger if exists money_accounts_updated on money_accounts;
create trigger money_accounts_updated before update on money_accounts
  for each row execute function set_updated_at();
drop trigger if exists money_plans_updated on money_plans;
create trigger money_plans_updated before update on money_plans
  for each row execute function set_updated_at();

-- 본인만: 읽기·쓰기 모두 user_id = 나
alter table money_accounts enable row level security;
drop policy if exists own_money_accounts on money_accounts;
create policy own_money_accounts on money_accounts for all
  using (user_id = auth.uid()) with check (user_id = auth.uid());
alter table money_plans enable row level security;
drop policy if exists own_money_plans on money_plans;
create policy own_money_plans on money_plans for all
  using (user_id = auth.uid()) with check (user_id = auth.uid());
revoke all on money_accounts, money_plans from anon;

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
    'money_plans',      (select coalesce(jsonb_agg(q), '[]') from money_plans q      where q.user_id = auth.uid() and q.updated_at > since)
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
end $$;
revoke execute on function purge_deleted() from public, anon, authenticated;
