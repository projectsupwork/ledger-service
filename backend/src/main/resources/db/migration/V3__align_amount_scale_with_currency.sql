-- The domain refuses amounts with more decimal places than the currency allows, but the
-- schema was declaring NUMERIC(19, 4) — four decimals the domain would never accept and
-- the ledger could never round-trip. Two decimals covers every currency this service
-- handles (a 0-digit currency such as JPY fits trivially); widening it again is a
-- deliberate decision, not something a column default should grant by accident.
ALTER TABLE accounts       ALTER COLUMN balance TYPE NUMERIC(19, 2);
ALTER TABLE transfers      ALTER COLUMN amount  TYPE NUMERIC(19, 2);
ALTER TABLE ledger_entries ALTER COLUMN amount  TYPE NUMERIC(19, 2);
