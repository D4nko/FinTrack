-- Do not remove historical quotes: GBP and CHF are absent until the next successful NBP import.
ALTER TABLE nbp_rate_table ADD COLUMN IF NOT EXISTS gbp_pln NUMERIC(18,8) CHECK (gbp_pln > 0);
ALTER TABLE nbp_rate_table ADD COLUMN IF NOT EXISTS chf_pln NUMERIC(18,8) CHECK (chf_pln > 0);

-- Replace only the original currency checks, once per database.
DO '
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conrelid = ''account''::regclass
                   AND conname = ''account_currency_supported'') THEN
        ALTER TABLE account DROP CONSTRAINT IF EXISTS account_currency_check,
            ADD CONSTRAINT account_currency_supported CHECK (currency IN (''PLN'', ''EUR'', ''USD'', ''GBP'', ''CHF''));
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conrelid = ''ledger_entry''::regclass
                   AND conname = ''ledger_entry_currency_supported'') THEN
        ALTER TABLE ledger_entry DROP CONSTRAINT IF EXISTS ledger_entry_currency_check,
            ADD CONSTRAINT ledger_entry_currency_supported CHECK (currency IN (''PLN'', ''EUR'', ''USD'', ''GBP'', ''CHF''));
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conrelid = ''transfers''::regclass
                   AND conname = ''transfers_source_currency_supported'') THEN
        ALTER TABLE transfers DROP CONSTRAINT IF EXISTS transfers_source_currency_check,
            ADD CONSTRAINT transfers_source_currency_supported CHECK (source_currency IN (''PLN'', ''EUR'', ''USD'', ''GBP'', ''CHF''));
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conrelid = ''transfers''::regclass
                   AND conname = ''transfers_target_currency_supported'') THEN
        ALTER TABLE transfers DROP CONSTRAINT IF EXISTS transfers_target_currency_check,
            ADD CONSTRAINT transfers_target_currency_supported CHECK (target_currency IN (''PLN'', ''EUR'', ''USD'', ''GBP'', ''CHF''));
    END IF;
END';
