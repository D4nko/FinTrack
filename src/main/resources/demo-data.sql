insert into users (name, surname, age, email) values
('Demo', 'Sender', 25, 'sender@fintrack.test'),
('Demo', 'Recipient', 26, 'recipient@fintrack.test');
insert into account (account_number, balance, user_id)
select 'DEMO-001', 1000.00, id from users where surname = 'Sender';
insert into account (account_number, balance, user_id)
select 'DEMO-002', 200.00, id from users where surname = 'Recipient';
