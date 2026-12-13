insert into users (name, surname, age) values ('Demo', 'Sender', 25), ('Demo', 'Recipient', 26);
insert into account (account_number, balance, user_id)
select 'DEMO-001', 1000.00, id from users where surname = 'Sender';
insert into account (account_number, balance, user_id)
select 'DEMO-002', 200.00, id from users where surname = 'Recipient';
