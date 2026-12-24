-- IronSet Cloud Sync Schema (Supabase / Postgres 17)
-- Per-user encrypted workout snapshots with strict Row-Level Security.

create table if not exists public.ironset_user_snapshots (
  user_id uuid primary key references auth.users(id) on delete cascade,
  payload jsonb not null,
  updated_at timestamptz not null default now()
);

alter table public.ironset_user_snapshots enable row level security;

revoke all on table public.ironset_user_snapshots from anon;
grant select, insert, update, delete on table public.ironset_user_snapshots to authenticated;

drop policy if exists "Users read own ironset snapshot" on public.ironset_user_snapshots;
create policy "Users read own ironset snapshot"
  on public.ironset_user_snapshots
  for select
  to authenticated
  using ((select auth.uid()) = user_id);

drop policy if exists "Users insert own ironset snapshot" on public.ironset_user_snapshots;
create policy "Users insert own ironset snapshot"
  on public.ironset_user_snapshots
  for insert
  to authenticated
  with check ((select auth.uid()) = user_id);

drop policy if exists "Users update own ironset snapshot" on public.ironset_user_snapshots;
create policy "Users update own ironset snapshot"
  on public.ironset_user_snapshots
  for update
  to authenticated
  using ((select auth.uid()) = user_id)
  with check ((select auth.uid()) = user_id);

drop policy if exists "Users delete own ironset snapshot" on public.ironset_user_snapshots;
create policy "Users delete own ironset snapshot"
  on public.ironset_user_snapshots
  for delete
  to authenticated
  using ((select auth.uid()) = user_id);
