-- Run manually on a backup first, with application writers stopped.
-- Assumes the default schema and Spring's default table and column names.
BEGIN;
LOCK TABLE account, address IN ACCESS EXCLUSIVE MODE;

DO $$
DECLARE
    pin_constraint text;
BEGIN
    IF EXISTS (
        SELECT 1 FROM account
        WHERE balance IS NULL OR balance < 0
           OR balance::numeric >= 100000000000000000
           OR balance::numeric <> round(balance::numeric, 2)
    ) THEN
        RAISE EXCEPTION 'Review invalid or fractional-cent balances before migration';
    END IF;

    FOR pin_constraint IN
        SELECT c.conname FROM pg_constraint c
        JOIN pg_attribute a ON a.attrelid = c.conrelid AND a.attname = 'pin_code'
        WHERE c.conrelid = 'address'::regclass AND c.contype = 'u'
          AND c.conkey = ARRAY[a.attnum]
    LOOP
        EXECUTE format('ALTER TABLE address DROP CONSTRAINT %I', pin_constraint);
    END LOOP;
END $$;

ALTER TABLE account ALTER COLUMN balance TYPE numeric(19,2) USING balance::numeric,
                    ALTER COLUMN balance SET NOT NULL;
COMMIT;
