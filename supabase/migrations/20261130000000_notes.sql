-- 메모장 (2026-12-07, 이용자 요청): 홈·달력에서 왼쪽→오른쪽으로 밀면 열리는 메모 여러 개.
-- Supabase SQL Editor에서 실행 (20261129000000 다음). 여러 번 실행해도 안전하다. 메모는 본인만 본다.

create table if not exists notes (
  id uuid primary key,
  user_id uuid not null references profiles(id) on delete cascade,
  title text not null default '' check (char_length(title) <= 100),
  body text not null default '' check (char_length(body) <= 20000),
  pinned boolean not null default false,
  color text check (color is null or color ~ '^#[0-9A-Fa-f]{6}$'),
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  deleted_at timestamptz
);
create index if not exists notes_sync on notes (user_id, updated_at);

drop trigger if exists notes_updated on notes;
create trigger notes_updated before update on notes
  for each row execute function set_updated_at();

alter table notes enable row level security;
drop policy if exists own_notes on notes;
create policy own_notes on notes for all
  using (user_id = auth.uid()) with check (user_id = auth.uid());

-- the app's sync pulls notes too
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
    'notes',            (select coalesce(jsonb_agg(n), '[]') from notes n            where n.user_id = auth.uid() and n.updated_at > since)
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
end $$;
revoke execute on function purge_deleted() from public, anon, authenticated;
