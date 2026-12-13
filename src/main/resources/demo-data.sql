INSERT INTO users (name, surname, age, email) VALUES
('Demo', 'Sender', 25, 'sender@fintrack.test'),
('Demo', 'Recipient', 26, 'recipient@fintrack.test')
ON CONFLICT (email) DO NOTHING;
INSERT INTO account (account_number, balance, user_id)
SELECT 'DEMO-001', 1000.00, id FROM users WHERE email = 'sender@fintrack.test'
ON CONFLICT (account_number) DO NOTHING;
INSERT INTO account (account_number, balance, user_id)
SELECT 'DEMO-002', 200.00, id FROM users WHERE email = 'recipient@fintrack.test'
ON CONFLICT (account_number) DO NOTHING;
INSERT INTO account (account_number, balance, user_id, currency)
SELECT 'DEMO-EUR', 0.00, id, 'EUR' FROM users WHERE email = 'recipient@fintrack.test'
ON CONFLICT (account_number) DO NOTHING;
INSERT INTO account (account_number, balance, user_id, currency)
SELECT 'DEMO-USD', 0.00, id, 'USD' FROM users WHERE email = 'recipient@fintrack.test'
ON CONFLICT (account_number) DO NOTHING;

INSERT INTO account (account_number, balance, user_id, currency)
SELECT 'DEMO-GBP', 0.00, id, 'GBP' FROM users WHERE email = 'recipient@fintrack.test'
ON CONFLICT (account_number) DO NOTHING;
INSERT INTO account (account_number, balance, user_id, currency)
SELECT 'DEMO-CHF', 0.00, id, 'CHF' FROM users WHERE email = 'recipient@fintrack.test'
ON CONFLICT (account_number) DO NOTHING;
