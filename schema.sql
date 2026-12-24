-- =============================================================================
-- NEXCHAT — Supabase PostgreSQL Schema, Triggers, Realtime & RLS Policies
-- =============================================================================
-- Run this script in the Supabase SQL Editor (Dashboard -> SQL Editor -> New).
-- Security model:
--   * Default-deny RLS enabled on every public table.
--   * Only publishable anon keys belong on clients; NEVER expose service_role.
--   * Security-definer helpers lock search_path = '' to prevent hijacking.
-- =============================================================================

create extension if not exists "pgcrypto";

-- -----------------------------------------------------------------------------
-- Utility Triggers
-- -----------------------------------------------------------------------------
create or replace function public.set_updated_at()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
begin
  new.updated_at = timezone('utc', now());
  return new;
end;
$$;

-- -----------------------------------------------------------------------------
-- 1. User Profiles (1:1 with auth.users)
-- -----------------------------------------------------------------------------
create table if not exists public.profiles (
  id uuid primary key references auth.users (id) on delete cascade,
  full_name text not null check (char_length(full_name) between 1 and 100),
  display_name text not null check (char_length(display_name) between 1 and 80),
  username text not null unique check (username ~ '^[a-z0-9_]{3,24}$'),
  bio text not null default '' check (char_length(bio) <= 280),
  date_of_birth text check (date_of_birth is null or char_length(date_of_birth) <= 32),
  avatar_url text check (avatar_url is null or (avatar_url ~ '^https://' and char_length(avatar_url) <= 600)),
  is_online boolean not null default false,
  onboarding_completed boolean not null default false,
  created_at timestamptz not null default timezone('utc', now()),
  updated_at timestamptz not null default timezone('utc', now())
);

create index if not exists idx_profiles_username on public.profiles (username);

drop trigger if exists trg_profiles_updated_at on public.profiles;
create trigger trg_profiles_updated_at
  before update on public.profiles
  for each row execute procedure public.set_updated_at();

-- Auto-create profile row when a new auth.users record is created
create or replace function public.handle_new_user()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
declare
  fallback_name text;
  fallback_username text;
begin
  fallback_name := coalesce(
    nullif(trim(new.raw_user_meta_data ->> 'full_name'), ''),
    nullif(trim(new.raw_user_meta_data ->> 'name'), ''),
    'NEXCHAT User'
  );
  fallback_username := 'user_' || substr(replace(new.id::text, '-', ''), 1, 10);

  insert into public.profiles (id, full_name, display_name, username, avatar_url)
  values (
    new.id,
    left(fallback_name, 100),
    left(fallback_name, 80),
    fallback_username,
    case
      when coalesce(new.raw_user_meta_data ->> 'avatar_url', '') ~ '^https://'
      then left(new.raw_user_meta_data ->> 'avatar_url', 600)
      else null
    end
  )
  on conflict (id) do nothing;
  return new;
end;
$$;

drop trigger if exists on_auth_user_created on auth.users;
create trigger on_auth_user_created
  after insert on auth.users
  for each row execute procedure public.handle_new_user();

-- -----------------------------------------------------------------------------
-- 2. Conversations & Membership
-- -----------------------------------------------------------------------------
create table if not exists public.conversations (
  id uuid primary key default gen_random_uuid(),
  conversation_type text not null check (conversation_type in ('direct', 'group')),
  title text not null check (char_length(title) between 1 and 100),
  created_by uuid not null references public.profiles (id) on delete restrict,
  last_message text check (last_message is null or char_length(last_message) <= 400),
  last_sender_id uuid references public.profiles (id) on delete set null,
  created_at timestamptz not null default timezone('utc', now()),
  updated_at timestamptz not null default timezone('utc', now())
);

drop trigger if exists trg_conversations_updated_at on public.conversations;
create trigger trg_conversations_updated_at
  before update on public.conversations
  for each row execute procedure public.set_updated_at();

create table if not exists public.conversation_members (
  conversation_id uuid not null references public.conversations (id) on delete cascade,
  user_id uuid not null references public.profiles (id) on delete cascade,
  role text not null default 'member' check (role in ('owner', 'admin', 'member')),
  is_pinned boolean not null default false,
  is_archived boolean not null default false,
  last_read_at timestamptz not null default timezone('utc', now()),
  joined_at timestamptz not null default timezone('utc', now()),
  primary key (conversation_id, user_id)
);

create index if not exists idx_conversation_members_user on public.conversation_members (user_id);

-- -----------------------------------------------------------------------------
-- 3. Messages
-- -----------------------------------------------------------------------------
create table if not exists public.messages (
  id uuid primary key default gen_random_uuid(),
  conversation_id uuid not null references public.conversations (id) on delete cascade,
  sender_id uuid not null references public.profiles (id) on delete restrict,
  sender_name text not null check (char_length(sender_name) between 1 and 80),
  body text not null default '' check (char_length(body) <= 4000),
  reply_to_id uuid references public.messages (id) on delete set null,
  attachment_url text check (attachment_url is null or (attachment_url ~ '^https://' and char_length(attachment_url) <= 600)),
  is_voice_note boolean not null default false,
  voice_duration_sec integer not null default 0 check (voice_duration_sec between 0 and 3600),
  translated_text text check (translated_text is null or char_length(translated_text) <= 4000),
  reactions jsonb not null default '[]'::jsonb,
  read_by uuid[] not null default array[]::uuid[],
  is_edited boolean not null default false,
  created_at timestamptz not null default timezone('utc', now()),
  updated_at timestamptz not null default timezone('utc', now())
);

create index if not exists idx_messages_convo_created on public.messages (conversation_id, created_at asc);
create index if not exists idx_messages_sender on public.messages (sender_id);

drop trigger if exists trg_messages_updated_at on public.messages;
create trigger trg_messages_updated_at
  before update on public.messages
  for each row execute procedure public.set_updated_at();

-- Keep parent conversation preview in sync atomically on new message
create or replace function public.sync_conversation_last_message()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
begin
  update public.conversations
  set
    last_message = case
      when new.is_voice_note then 'Voice note'
      when char_length(trim(new.body)) > 0 then left(trim(new.body), 400)
      else 'Attachment'
    end,
    last_sender_id = new.sender_id,
    updated_at = timezone('utc', now())
  where id = new.conversation_id;
  return new;
end;
$$;

drop trigger if exists trg_messages_sync_convo on public.messages;
create trigger trg_messages_sync_convo
  after insert on public.messages
  for each row execute procedure public.sync_conversation_last_message();

-- -----------------------------------------------------------------------------
-- 4. Communities & Membership
-- -----------------------------------------------------------------------------
create table if not exists public.communities (
  id uuid primary key default gen_random_uuid(),
  creator_id uuid not null references public.profiles (id) on delete restrict,
  name text not null check (char_length(name) between 1 and 80),
  category text not null check (char_length(category) between 1 and 40),
  community_type text not null check (community_type in ('Public Group', 'Private Group', 'Channel')),
  visibility text not null check (visibility in ('public', 'private')),
  description text not null default '' check (char_length(description) <= 500),
  member_count integer not null default 1 check (member_count >= 0),
  created_at timestamptz not null default timezone('utc', now()),
  updated_at timestamptz not null default timezone('utc', now())
);

create index if not exists idx_communities_visibility on public.communities (visibility);

drop trigger if exists trg_communities_updated_at on public.communities;
create trigger trg_communities_updated_at
  before update on public.communities
  for each row execute procedure public.set_updated_at();

create table if not exists public.community_members (
  community_id uuid not null references public.communities (id) on delete cascade,
  user_id uuid not null references public.profiles (id) on delete cascade,
  role text not null default 'member' check (role in ('owner', 'admin', 'member')),
  joined_at timestamptz not null default timezone('utc', now()),
  primary key (community_id, user_id)
);

create index if not exists idx_community_members_user on public.community_members (user_id);

create or replace function public.sync_community_member_count()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
declare
  target_id uuid;
begin
  target_id := coalesce(new.community_id, old.community_id);
  update public.communities c
  set member_count = (
    select count(*)::integer
    from public.community_members cm
    where cm.community_id = target_id
  )
  where c.id = target_id;
  return null;
end;
$$;

drop trigger if exists trg_community_members_count on public.community_members;
create trigger trg_community_members_count
  after insert or delete on public.community_members
  for each row execute procedure public.sync_community_member_count();

-- -----------------------------------------------------------------------------
-- 5. Stories / Status Posts
-- -----------------------------------------------------------------------------
create table if not exists public.stories (
  id uuid primary key default gen_random_uuid(),
  author_id uuid not null references public.profiles (id) on delete cascade,
  text text not null check (char_length(text) between 1 and 500),
  emoji text not null default '✨' check (char_length(emoji) between 1 and 16),
  bg_preset_id text not null default 'cyber' check (char_length(bg_preset_id) <= 32),
  privacy text not null default 'Everyone' check (privacy in ('Everyone', 'Contacts', 'Close Friends', 'Only Me')),
  visibility text not null default 'public' check (visibility in ('public', 'private')),
  expires_at timestamptz not null default (timezone('utc', now()) + interval '24 hours'),
  created_at timestamptz not null default timezone('utc', now()),
  updated_at timestamptz not null default timezone('utc', now())
);

create index if not exists idx_stories_visibility_expires on public.stories (visibility, expires_at);

drop trigger if exists trg_stories_updated_at on public.stories;
create trigger trg_stories_updated_at
  before update on public.stories
  for each row execute procedure public.set_updated_at();

-- -----------------------------------------------------------------------------
-- Helper Membership Functions (avoid recursive RLS policy evaluation)
-- -----------------------------------------------------------------------------
create or replace function public.is_conversation_member(p_conversation_id uuid)
returns boolean
language sql
stable
security definer
set search_path = ''
as $$
  select exists (
    select 1
    from public.conversation_members cm
    where cm.conversation_id = p_conversation_id
      and cm.user_id = auth.uid()
  );
$$;

create or replace function public.is_community_member(p_community_id uuid)
returns boolean
language sql
stable
security definer
set search_path = ''
as $$
  select exists (
    select 1
    from public.community_members cm
    where cm.community_id = p_community_id
      and cm.user_id = auth.uid()
  );
$$;

revoke all on function public.is_conversation_member(uuid) from public;
grant execute on function public.is_conversation_member(uuid) to authenticated;

revoke all on function public.is_community_member(uuid) from public;
grant execute on function public.is_community_member(uuid) to authenticated;

-- -----------------------------------------------------------------------------
-- Enable Row Level Security (Default Deny)
-- -----------------------------------------------------------------------------
alter table public.profiles enable row level security;
alter table public.conversations enable row level security;
alter table public.conversation_members enable row level security;
alter table public.messages enable row level security;
alter table public.communities enable row level security;
alter table public.community_members enable row level security;
alter table public.stories enable row level security;

-- ---- profiles ----
drop policy if exists "Authenticated users can view directory profiles" on public.profiles;
create policy "Authenticated users can view directory profiles"
  on public.profiles for select
  to authenticated
  using (true);

drop policy if exists "Users insert own profile" on public.profiles;
create policy "Users insert own profile"
  on public.profiles for insert
  to authenticated
  with check (id = auth.uid());

drop policy if exists "Users update own profile" on public.profiles;
create policy "Users update own profile"
  on public.profiles for update
  to authenticated
  using (id = auth.uid())
  with check (id = auth.uid());

-- ---- conversations ----
drop policy if exists "Members can view conversations" on public.conversations;
create policy "Members can view conversations"
  on public.conversations for select
  to authenticated
  using (public.is_conversation_member(id) or created_by = auth.uid());

drop policy if exists "Authenticated users create conversations" on public.conversations;
create policy "Authenticated users create conversations"
  on public.conversations for insert
  to authenticated
  with check (created_by = auth.uid());

drop policy if exists "Members update conversations" on public.conversations;
create policy "Members update conversations"
  on public.conversations for update
  to authenticated
  using (public.is_conversation_member(id))
  with check (public.is_conversation_member(id));

drop policy if exists "Creators delete conversations" on public.conversations;
create policy "Creators delete conversations"
  on public.conversations for delete
  to authenticated
  using (created_by = auth.uid());

-- ---- conversation_members ----
drop policy if exists "Members view conversation roster" on public.conversation_members;
create policy "Members view conversation roster"
  on public.conversation_members for select
  to authenticated
  using (user_id = auth.uid() or public.is_conversation_member(conversation_id));

drop policy if exists "Creator adds initial members" on public.conversation_members;
create policy "Creator adds initial members"
  on public.conversation_members for insert
  to authenticated
  with check (
    user_id = auth.uid()
    or exists (
      select 1 from public.conversations c
      where c.id = conversation_id and c.created_by = auth.uid()
    )
  );

drop policy if exists "Users update own membership state" on public.conversation_members;
create policy "Users update own membership state"
  on public.conversation_members for update
  to authenticated
  using (user_id = auth.uid())
  with check (user_id = auth.uid());

drop policy if exists "Users leave or creator removes member" on public.conversation_members;
create policy "Users leave or creator removes member"
  on public.conversation_members for delete
  to authenticated
  using (
    user_id = auth.uid()
    or exists (
      select 1 from public.conversations c
      where c.id = conversation_id and c.created_by = auth.uid()
    )
  );

-- ---- messages ----
drop policy if exists "Members read messages" on public.messages;
create policy "Members read messages"
  on public.messages for select
  to authenticated
  using (public.is_conversation_member(conversation_id));

drop policy if exists "Members send own messages" on public.messages;
create policy "Members send own messages"
  on public.messages for insert
  to authenticated
  with check (
    sender_id = auth.uid()
    and public.is_conversation_member(conversation_id)
  );

drop policy if exists "Sender edits own message" on public.messages;
create policy "Sender edits own message"
  on public.messages for update
  to authenticated
  using (sender_id = auth.uid() and public.is_conversation_member(conversation_id))
  with check (sender_id = auth.uid() and public.is_conversation_member(conversation_id));

drop policy if exists "Sender deletes own message" on public.messages;
create policy "Sender deletes own message"
  on public.messages for delete
  to authenticated
  using (sender_id = auth.uid());

-- ---- communities ----
drop policy if exists "View public or joined communities" on public.communities;
create policy "View public or joined communities"
  on public.communities for select
  to authenticated
  using (visibility = 'public' or creator_id = auth.uid() or public.is_community_member(id));

drop policy if exists "Authenticated users create communities" on public.communities;
create policy "Authenticated users create communities"
  on public.communities for insert
  to authenticated
  with check (creator_id = auth.uid());

drop policy if exists "Creators update communities" on public.communities;
create policy "Creators update communities"
  on public.communities for update
  to authenticated
  using (creator_id = auth.uid())
  with check (creator_id = auth.uid());

drop policy if exists "Creators delete communities" on public.communities;
create policy "Creators delete communities"
  on public.communities for delete
  to authenticated
  using (creator_id = auth.uid());

-- ---- community_members ----
drop policy if exists "View community membership" on public.community_members;
create policy "View community membership"
  on public.community_members for select
  to authenticated
  using (
    user_id = auth.uid()
    or public.is_community_member(community_id)
    or exists (
      select 1 from public.communities c
      where c.id = community_id and c.visibility = 'public'
    )
  );

drop policy if exists "Join public community or creator adds member" on public.community_members;
create policy "Join public community or creator adds member"
  on public.community_members for insert
  to authenticated
  with check (
    (
      user_id = auth.uid()
      and exists (
        select 1 from public.communities c
        where c.id = community_id and c.visibility = 'public'
      )
    )
    or exists (
      select 1 from public.communities c
      where c.id = community_id and c.creator_id = auth.uid()
    )
  );

drop policy if exists "Leave community or creator removes member" on public.community_members;
create policy "Leave community or creator removes member"
  on public.community_members for delete
  to authenticated
  using (
    user_id = auth.uid()
    or exists (
      select 1 from public.communities c
      where c.id = community_id and c.creator_id = auth.uid()
    )
  );

-- ---- stories ----
drop policy if exists "View public or own stories" on public.stories;
create policy "View public or own stories"
  on public.stories for select
  to authenticated
  using ((visibility = 'public' and expires_at > timezone('utc', now())) or author_id = auth.uid());

drop policy if exists "Authors create stories" on public.stories;
create policy "Authors create stories"
  on public.stories for insert
  to authenticated
  with check (author_id = auth.uid());

drop policy if exists "Authors update own stories" on public.stories;
create policy "Authors update own stories"
  on public.stories for update
  to authenticated
  using (author_id = auth.uid())
  with check (author_id = auth.uid());

drop policy if exists "Authors delete own stories" on public.stories;
create policy "Authors delete own stories"
  on public.stories for delete
  to authenticated
  using (author_id = auth.uid());

-- -----------------------------------------------------------------------------
-- Realtime Publication (for live chat & community updates)
-- -----------------------------------------------------------------------------
do $$
begin
  alter publication supabase_realtime add table public.messages;
exception when duplicate_object then null;
end $$;

do $$
begin
  alter publication supabase_realtime add table public.conversations;
exception when duplicate_object then null;
end $$;

do $$
begin
  alter publication supabase_realtime add table public.communities;
exception when duplicate_object then null;
end $$;

do $$
begin
  alter publication supabase_realtime add table public.stories;
exception when duplicate_object then null;
end $$;
