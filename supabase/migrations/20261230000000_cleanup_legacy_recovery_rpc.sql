-- Drop the retired combined recovery RPC superseded by monk_verify_recovery_only
-- and monk_commit_recovery_rotation.
drop function if exists public.monk_verify_and_rotate_recovery(uuid, text, text);
