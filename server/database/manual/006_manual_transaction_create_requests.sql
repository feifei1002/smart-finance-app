BEGIN;

CREATE TABLE IF NOT EXISTS public.manual_transaction_create_requests (
    user_id UUID NOT NULL REFERENCES public.users(id) ON DELETE CASCADE,
    request_id UUID NOT NULL,
    request_hash TEXT NOT NULL CHECK (length(request_hash) = 64),
    transaction_id UUID NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT clock_timestamp(),
    PRIMARY KEY (user_id, request_id)
);

INSERT INTO public.manual_transaction_create_requests
    (user_id, request_id, request_hash, transaction_id, created_at)
SELECT user_id, create_request_id, create_request_hash, id, created_at
FROM public.manual_transactions
WHERE create_request_id IS NOT NULL
  AND create_request_hash IS NOT NULL
  AND length(create_request_hash) = 64
ON CONFLICT (user_id, request_id) DO NOTHING;

COMMIT;