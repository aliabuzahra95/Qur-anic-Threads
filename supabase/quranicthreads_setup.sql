create table if not exists public.user_backups (
  user_id uuid primary key references auth.users(id) on delete cascade,
  backup_json text not null,
  backup_version integer not null default 1,
  device_label text,
  updated_at timestamptz not null default timezone('utc', now())
);

alter table public.user_backups enable row level security;

drop policy if exists "Users can read their own backup" on public.user_backups;
create policy "Users can read their own backup"
on public.user_backups
for select
to authenticated
using (auth.uid() = user_id);

drop policy if exists "Users can insert their own backup" on public.user_backups;
create policy "Users can insert their own backup"
on public.user_backups
for insert
to authenticated
with check (auth.uid() = user_id);

drop policy if exists "Users can update their own backup" on public.user_backups;
create policy "Users can update their own backup"
on public.user_backups
for update
to authenticated
using (auth.uid() = user_id)
with check (auth.uid() = user_id);

create or replace function public.touch_user_backups_updated_at()
returns trigger
language plpgsql
as $$
begin
  new.updated_at = timezone('utc', now());
  return new;
end;
$$;

drop trigger if exists trg_user_backups_updated_at on public.user_backups;
create trigger trg_user_backups_updated_at
before update on public.user_backups
for each row
execute function public.touch_user_backups_updated_at();

create table if not exists public.study_collections (
  user_id uuid not null references auth.users(id) on delete cascade,
  id bigint not null,
  title text not null default '',
  created_at bigint not null default 0,
  updated_at bigint not null default 0,
  deleted_at bigint,
  primary key (user_id, id)
);

create table if not exists public.study_sections (
  user_id uuid not null references auth.users(id) on delete cascade,
  id bigint not null,
  collection_id bigint not null,
  title text not null default '',
  created_at bigint not null default 0,
  updated_at bigint not null default 0,
  deleted_at bigint,
  primary key (user_id, id)
);

create table if not exists public.study_notes (
  user_id uuid not null references auth.users(id) on delete cascade,
  id bigint not null,
  collection_id bigint not null,
  section_id bigint,
  title text not null default '',
  body text not null default '',
  linked_ayah_keys_json text not null default '[]',
  style_marks_json text not null default '[]',
  is_pinned boolean not null default false,
  created_at bigint not null default 0,
  updated_at bigint not null default 0,
  deleted_at bigint,
  primary key (user_id, id)
);

alter table public.study_collections enable row level security;
alter table public.study_sections enable row level security;
alter table public.study_notes enable row level security;

drop policy if exists "Users can read their own study collections" on public.study_collections;
create policy "Users can read their own study collections"
on public.study_collections
for select
to authenticated
using (auth.uid() = user_id);

drop policy if exists "Users can insert their own study collections" on public.study_collections;
create policy "Users can insert their own study collections"
on public.study_collections
for insert
to authenticated
with check (auth.uid() = user_id);

drop policy if exists "Users can update their own study collections" on public.study_collections;
create policy "Users can update their own study collections"
on public.study_collections
for update
to authenticated
using (auth.uid() = user_id)
with check (auth.uid() = user_id);

drop policy if exists "Users can read their own study sections" on public.study_sections;
create policy "Users can read their own study sections"
on public.study_sections
for select
to authenticated
using (auth.uid() = user_id);

drop policy if exists "Users can insert their own study sections" on public.study_sections;
create policy "Users can insert their own study sections"
on public.study_sections
for insert
to authenticated
with check (auth.uid() = user_id);

drop policy if exists "Users can update their own study sections" on public.study_sections;
create policy "Users can update their own study sections"
on public.study_sections
for update
to authenticated
using (auth.uid() = user_id)
with check (auth.uid() = user_id);

drop policy if exists "Users can read their own study notes" on public.study_notes;
create policy "Users can read their own study notes"
on public.study_notes
for select
to authenticated
using (auth.uid() = user_id);

drop policy if exists "Users can insert their own study notes" on public.study_notes;
create policy "Users can insert their own study notes"
on public.study_notes
for insert
to authenticated
with check (auth.uid() = user_id);

drop policy if exists "Users can update their own study notes" on public.study_notes;
create policy "Users can update their own study notes"
on public.study_notes
for update
to authenticated
using (auth.uid() = user_id)
with check (auth.uid() = user_id);
