-- Additive, rerunnable upgrade. Existing single-currency rows were PLN.
ALTER TABLE account ADD COLUMN IF NOT EXISTS currency VARCHAR(3) NOT NULL DEFAULT 'PLN'
    CHECK (currency IN ('PLN', 'EUR', 'USD'));
ALTER TABLE ledger_entry ADD COLUMN IF NOT EXISTS currency VARCHAR(3) NOT NULL DEFAULT 'PLN'
    CHECK (currency IN ('PLN', 'EUR', 'USD'));

CREATE TABLE IF NOT EXISTS nbp_rate_table (
    table_number VARCHAR(32) PRIMARY KEY,
    effective_date DATE NOT NULL,
    eur_pln NUMERIC(18,8) NOT NULL CHECK (eur_pln > 0),
    usd_pln NUMERIC(18,8) NOT NULL CHECK (usd_pln > 0)
);

ALTER TABLE transfers ADD COLUMN IF NOT EXISTS source_currency VARCHAR(3) NOT NULL DEFAULT 'PLN'
    CHECK (source_currency IN ('PLN', 'EUR', 'USD'));
ALTER TABLE transfers ADD COLUMN IF NOT EXISTS target_currency VARCHAR(3) NOT NULL DEFAULT 'PLN'
    CHECK (target_currency IN ('PLN', 'EUR', 'USD'));
ALTER TABLE transfers ADD COLUMN IF NOT EXISTS target_amount NUMERIC(19,2) CHECK (target_amount > 0);
UPDATE transfers SET target_amount = amount WHERE target_amount IS NULL;
ALTER TABLE transfers ALTER COLUMN target_amount SET NOT NULL;
ALTER TABLE transfers ADD COLUMN IF NOT EXISTS rate_table_number VARCHAR(32)
    REFERENCES nbp_rate_table(table_number);
ALTER TABLE transfers ADD COLUMN IF NOT EXISTS rate_date DATE;
ALTER TABLE transfers ADD COLUMN IF NOT EXISTS source_pln_rate NUMERIC(18,8)
    CHECK (source_pln_rate > 0);
ALTER TABLE transfers ADD COLUMN IF NOT EXISTS target_pln_rate NUMERIC(18,8)
    CHECK (target_pln_rate > 0);
