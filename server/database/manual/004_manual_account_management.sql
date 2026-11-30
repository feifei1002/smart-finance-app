BEGIN;

ALTER TABLE public.manual_accounts
    ADD COLUMN IF NOT EXISTS deleted_at TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS balance_version BIGINT NOT NULL DEFAULT 0
        CHECK (balance_version >= 0);

CREATE INDEX IF NOT EXISTS manual_accounts_active_user_created_idx
    ON public.manual_accounts(user_id, created_at DESC, id DESC)
    WHERE deleted_at IS NULL;

-- An individual account must never cascade-delete historical transactions.
-- Deferred NO ACTION still permits whole-user deletion when its user FKs
-- cascade-delete both accounts and transactions in the same transaction.
ALTER TABLE public.manual_transactions
    DROP CONSTRAINT IF EXISTS manual_transactions_owner_account_fkey;
ALTER TABLE public.manual_transactions
    ADD CONSTRAINT manual_transactions_owner_account_fkey
    FOREIGN KEY (user_id, account_id)
    REFERENCES public.manual_accounts(user_id, id)
    ON DELETE NO ACTION DEFERRABLE INITIALLY DEFERRED;

CREATE TABLE IF NOT EXISTS public.manual_balance_adjustments (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL REFERENCES public.users(id) ON DELETE CASCADE,
    account_id UUID NOT NULL,
    amount NUMERIC NOT NULL,
    balance_before NUMERIC NOT NULL,
    balance_after NUMERIC NOT NULL,
    reason VARCHAR(500),
    created_at TIMESTAMPTZ NOT NULL DEFAULT clock_timestamp(),
    CONSTRAINT manual_adjustments_owner_account_fkey
        FOREIGN KEY (user_id, account_id)
        REFERENCES public.manual_accounts(user_id, id)
        ON DELETE NO ACTION DEFERRABLE INITIALLY DEFERRED,
    CONSTRAINT manual_adjustments_amount_check CHECK (
        amount NOT IN ('NaN'::numeric, 'Infinity'::numeric, '-Infinity'::numeric)
        AND amount <> 0 AND scale(amount) <= 2
    ),
    CONSTRAINT manual_adjustments_balances_check CHECK (
        balance_before NOT IN ('NaN'::numeric, 'Infinity'::numeric, '-Infinity'::numeric)
        AND balance_after NOT IN ('NaN'::numeric, 'Infinity'::numeric, '-Infinity'::numeric)
        AND scale(balance_before) <= 2 AND scale(balance_after) <= 2
        AND balance_after = balance_before + amount
    ),
    CONSTRAINT manual_adjustments_reason_check CHECK (
        reason IS NULL OR char_length(btrim(reason)) BETWEEN 1 AND 500
    )
);

CREATE INDEX IF NOT EXISTS manual_adjustments_account_created_idx
    ON public.manual_balance_adjustments(user_id, account_id, created_at DESC, id DESC);

CREATE TABLE IF NOT EXISTS public.manual_account_management_requests (
    user_id UUID NOT NULL REFERENCES public.users(id) ON DELETE CASCADE,
    request_id UUID NOT NULL,
    account_id UUID NOT NULL,
    request_hash TEXT NOT NULL CHECK (length(request_hash) = 64),
    response_json TEXT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT clock_timestamp(),
    PRIMARY KEY (user_id, request_id),
    CONSTRAINT manual_management_request_account_fkey
        FOREIGN KEY (user_id, account_id)
        REFERENCES public.manual_accounts(user_id, id)
        ON DELETE NO ACTION DEFERRABLE INITIALLY DEFERRED
);

CREATE OR REPLACE FUNCTION public.manual_account_revision_before_update()
RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    IF NEW.user_id IS DISTINCT FROM OLD.user_id
       OR NEW.id IS DISTINCT FROM OLD.id
       OR NEW.currency IS DISTINCT FROM OLD.currency
       OR NEW.starting_balance IS DISTINCT FROM OLD.starting_balance THEN
        RAISE EXCEPTION 'Immutable account field' USING ERRCODE = '23514';
    END IF;
    IF OLD.deleted_at IS NOT NULL AND NEW.deleted_at IS DISTINCT FROM OLD.deleted_at THEN
        RAISE EXCEPTION 'Deleted accounts cannot be reactivated' USING ERRCODE = '23514';
    END IF;
    NEW.balance_version := OLD.balance_version + 1;
    NEW.updated_at := clock_timestamp();
    RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS manual_account_revision_trigger ON public.manual_accounts;
CREATE TRIGGER manual_account_revision_trigger
    BEFORE UPDATE ON public.manual_accounts
    FOR EACH ROW EXECUTE FUNCTION public.manual_account_revision_before_update();

-- Serialize all transaction writers on the parent account, including future
-- transaction edit/delete endpoints. Do not bump the version in BEFORE INSERT:
-- ON CONFLICT DO NOTHING can execute BEFORE triggers without inserting a row.
CREATE OR REPLACE FUNCTION public.manual_transaction_account_guard()
RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE
    owner UUID;
    account UUID;
    deletion_time TIMESTAMPTZ;
BEGIN
    IF TG_OP = 'UPDATE' AND (
        NEW.user_id IS DISTINCT FROM OLD.user_id OR NEW.account_id IS DISTINCT FROM OLD.account_id
    ) THEN
        RAISE EXCEPTION 'Moving transactions between accounts is not supported'
            USING ERRCODE = '23514';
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
    UPDATE public.manual_accounts SET updated_at = clock_timestamp()
    WHERE user_id = NEW.user_id AND id = NEW.account_id;
    RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS manual_transaction_guard_trigger ON public.manual_transactions;
CREATE TRIGGER manual_transaction_guard_trigger
    BEFORE INSERT OR UPDATE OR DELETE ON public.manual_transactions
    FOR EACH ROW EXECUTE FUNCTION public.manual_transaction_account_guard();
DROP TRIGGER IF EXISTS manual_transaction_touch_trigger ON public.manual_transactions;
CREATE TRIGGER manual_transaction_touch_trigger
    AFTER INSERT OR UPDATE OR DELETE ON public.manual_transactions
    FOR EACH ROW EXECUTE FUNCTION public.manual_transaction_account_touch();

CREATE OR REPLACE FUNCTION public.manual_adjustment_account_guard()
RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE
    deletion_time TIMESTAMPTZ;
    account_kind TEXT;
BEGIN
    SELECT a.deleted_at, a.account_type INTO deletion_time, account_kind
    FROM public.manual_accounts a
    WHERE a.user_id = NEW.user_id AND a.id = NEW.account_id FOR UPDATE;
    IF NOT FOUND OR deletion_time IS NOT NULL THEN
        RAISE EXCEPTION 'Account unavailable' USING ERRCODE = 'P0002';
    END IF;
    IF account_kind <> 'credit_card' AND NEW.balance_after < 0 THEN
        RAISE EXCEPTION 'Negative balance not allowed' USING ERRCODE = '23514';
    END IF;
    RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS manual_adjustment_guard_trigger ON public.manual_balance_adjustments;
CREATE TRIGGER manual_adjustment_guard_trigger
    BEFORE INSERT ON public.manual_balance_adjustments
    FOR EACH ROW EXECUTE FUNCTION public.manual_adjustment_account_guard();
DROP TRIGGER IF EXISTS manual_adjustment_touch_trigger ON public.manual_balance_adjustments;
CREATE TRIGGER manual_adjustment_touch_trigger
    AFTER INSERT ON public.manual_balance_adjustments
    FOR EACH ROW EXECUTE FUNCTION public.manual_transaction_account_touch();

COMMIT;