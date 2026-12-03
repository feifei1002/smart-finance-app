BEGIN;

CREATE OR REPLACE FUNCTION public.manual_transaction_account_guard()
RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE
    owner UUID;
    account UUID;
    deletion_time TIMESTAMPTZ;
BEGIN
    IF TG_OP = 'UPDATE' AND NEW.user_id IS DISTINCT FROM OLD.user_id THEN
        RAISE EXCEPTION 'Transactions cannot change owner' USING ERRCODE = '23514';
    END IF;

    IF TG_OP = 'UPDATE' AND NEW.account_id IS DISTINCT FROM OLD.account_id THEN
        PERFORM 1
        FROM public.manual_accounts a
        WHERE a.user_id = OLD.user_id AND a.id IN (OLD.account_id, NEW.account_id)
        ORDER BY a.id
        FOR UPDATE;

        SELECT a.deleted_at INTO deletion_time
        FROM public.manual_accounts a
        WHERE a.user_id = OLD.user_id AND a.id = OLD.account_id;
        IF NOT FOUND OR deletion_time IS NOT NULL THEN
            RAISE EXCEPTION 'Account unavailable' USING ERRCODE = 'P0002';
        END IF;
    END IF;

    IF TG_OP = 'DELETE' THEN
        owner := OLD.user_id;
        account := OLD.account_id;
    ELSE
        owner := NEW.user_id;
        account := NEW.account_id;
    END IF;

    SELECT a.deleted_at INTO deletion_time
    FROM public.manual_accounts a WHERE a.user_id = owner AND a.id = account FOR UPDATE;
    IF NOT FOUND THEN
        IF TG_OP = 'DELETE' THEN RETURN OLD; END IF;
        RAISE EXCEPTION 'Account unavailable' USING ERRCODE = 'P0002';
    END IF;
    IF deletion_time IS NOT NULL AND TG_OP <> 'DELETE' THEN
        RAISE EXCEPTION 'Account unavailable' USING ERRCODE = 'P0002';
    END IF;
    IF TG_OP = 'DELETE' THEN RETURN OLD; END IF;
    RETURN NEW;
END;
$$;

CREATE OR REPLACE FUNCTION public.manual_transaction_account_touch()
RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    IF TG_OP = 'DELETE' THEN
        UPDATE public.manual_accounts SET updated_at = clock_timestamp()
        WHERE user_id = OLD.user_id AND id = OLD.account_id;
        RETURN OLD;
    END IF;
    IF TG_OP = 'UPDATE' AND NEW.account_id IS DISTINCT FROM OLD.account_id THEN
        UPDATE public.manual_accounts SET updated_at = clock_timestamp()
        WHERE user_id = OLD.user_id AND id = OLD.account_id;
    END IF;
    UPDATE public.manual_accounts SET updated_at = clock_timestamp()
    WHERE user_id = NEW.user_id AND id = NEW.account_id;
    RETURN NEW;
END;
$$;

COMMIT;