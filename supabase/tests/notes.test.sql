-- 메모장 (20261130000000_notes.sql): own notes only, pulled with the rest
\set ON_ERROR_STOP 1
\set QUIET 1
\o /dev/null
-- events.test.sql runs an older migration again (an older pull_changes); bring this one back first
\ir ../migrations/20261130000000_notes.sql
create function pg_temp.as_user(u text) returns void language sql as $$ select set_config('request.jwt.claim.sub', u, false) $$;
grant execute on function pg_temp.as_user(text) to authenticated;
insert into auth.users (id) values ('00000000-0000-0000-0000-0000a0a0a001'), ('00000000-0000-0000-0000-0000a0a0a002');
set role authenticated;
select pg_temp.as_user('00000000-0000-0000-0000-0000a0a0a001');
insert into notes (id, user_id, title, body, pinned) values ('a0a00000-0000-0000-0000-000000000001', auth.uid(), '장보기', '우유', true);
do $$ begin
  assert jsonb_array_length(pull_changes('1970-01-01')->'notes') = 1, 'my note comes with the sync: ' || (select string_agg(k, ',') from jsonb_object_keys(pull_changes('1970-01-01')) k) || ' count ' || (select count(*) from notes);
end $$;
select pg_temp.as_user('00000000-0000-0000-0000-0000a0a0a002');
do $$ begin
  assert (select count(*) from notes) = 0, 'nobody else reads it';
  assert jsonb_array_length(pull_changes('1970-01-01')->'notes') = 0, 'nor pulls it';
end $$;
reset role;
\o
\echo ok notes: own only, pulled with the rest
