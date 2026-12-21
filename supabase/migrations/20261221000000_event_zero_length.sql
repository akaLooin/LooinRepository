-- An event may start and end at the same moment, as Google allows (user, 2026-12-21): the end may equal the start.
do $$
declare c record;
begin
  for c in select conname from pg_constraint
    where conrelid = 'public.events'::regclass and contype = 'c' and pg_get_constraintdef(oid) like '%end_time > start_time%'
  loop
    execute format('alter table public.events drop constraint %I', c.conname);
  end loop;
end $$;
alter table public.events drop constraint if exists events_end_after_start;
alter table public.events add constraint events_end_after_start check (all_day or end_date > start_date or end_time >= start_time);
