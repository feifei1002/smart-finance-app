BEGIN;
CREATE INDEX IF NOT EXISTS manual_transactions_dashboard_date_idx
    ON public.manual_transactions(user_id, transaction_timestamp DESC, created_at DESC, id DESC);
CREATE INDEX IF NOT EXISTS manual_transactions_dashboard_account_recent_idx
    ON public.manual_transactions(user_id, account_id, transaction_timestamp DESC, created_at DESC, id DESC);
COMMIT;
