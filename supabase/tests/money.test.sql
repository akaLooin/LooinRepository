-- 자산 (20261212000000_money.sql): own money only, pulled with the rest
\set ON_ERROR_STOP 1
\set QUIET 1
\o /dev/null
-- other tests run older migrations again (an older pull_changes); bring this one back first
\ir ../migrations/20261212000000_money.sql
\ir ../migrations/20261213000000_money_category.sql
\ir ../migrations/20261214000000_money_records.sql
create function pg_temp.as_user(u text) returns void language sql as $$ select set_config('request.jwt.claim.sub', u, false) $$;
grant execute on function pg_temp.as_user(text) to authenticated;
insert into auth.users (id) values ('00000000-0000-0000-0000-0000b0b0b001'), ('00000000-0000-0000-0000-0000b0b0b002');
set role authenticated;
select pg_temp.as_user('00000000-0000-0000-0000-0000b0b0b001');
insert into money_accounts (id, user_id, name, amount) values ('b0b00000-0000-0000-0000-000000000001', auth.uid(), '월급 통장', 1500000);
insert into money_plans (id, user_id, title, amount, repeat, every, start, account_id) values ('b0b00000-0000-0000-0000-000000000002', auth.uid(), '헬스', 30000, 'weekly', 2, '2026-12-03', 'b0b00000-0000-0000-0000-000000000001');
update money_accounts set is_main = true where id = 'b0b00000-0000-0000-0000-000000000001';
insert into money_records (id, user_id, kind, amount, account_id, title, day) values ('b0b00000-0000-0000-0000-000000000003', auth.uid(), 'out', 4500, 'b0b00000-0000-0000-0000-000000000001', '커피', '2026-12-12');
do $$ begin
  assert jsonb_array_length(pull_changes('1970-01-01')->'money_accounts') = 1, 'my accounts come with the sync';
  assert jsonb_array_length(pull_changes('1970-01-01')->'money_plans') >= 1, 'my plans come with the sync';
  assert jsonb_array_length(pull_changes('1970-01-01')->'notes') >= 0, 'notes still pulled';
  assert jsonb_array_length(pull_changes('1970-01-01')->'money_records') = 1, 'my records come with the sync';
end $$;
-- 20261222000000: 이체 (with the account it goes to) and 예산 are plans too; other kinds are still refused
insert into money_plans (id, user_id, title, amount, direction, account_id, to_account_id) values ('b0b00000-0000-0000-0000-000000000004', auth.uid(), '적금', 300000, 'move', 'b0b00000-0000-0000-0000-000000000001', 'b0b00000-0000-0000-0000-000000000001');
insert into money_plans (id, user_id, title, amount, direction, category) values ('b0b00000-0000-0000-0000-000000000005', auth.uid(), '식비 예산', 400000, 'budget', 'food');
do $$ begin
  assert (select to_account_id from money_plans where id = 'b0b00000-0000-0000-0000-000000000004') is not null, 'an 이체 keeps where it goes';
  begin
    insert into money_plans (id, user_id, title, amount, direction) values (gen_random_uuid(), auth.uid(), 'x', 1, 'gift');
    raise exception 'unknown kinds must be refused';
  exception when check_violation then null;
  end;
end $$;
select pg_temp.as_user('00000000-0000-0000-0000-0000b0b0b002');
do $$ begin
  assert (select count(*) from money_accounts) = 0 and (select count(*) from money_plans) = 0 and (select count(*) from money_records) = 0, 'nobody else reads them';
  assert jsonb_array_length(pull_changes('1970-01-01')->'money_accounts') = 0, 'nor pulls them';
end $$;
do $$ begin
  begin
    insert into money_accounts (id, user_id, name, amount) values ('b0b00000-0000-0000-0000-000000000009', '00000000-0000-0000-0000-0000b0b0b001', '남의 것', 1);
    raise exception 'wrote into someone else''s money';
  exception when insufficient_privilege then null;
  end;
end $$;
reset role;
\o
\echo ok money: own only, pulled with the rest
