create table profiles (
  id uuid primary key references auth.users on delete cascade,
  username text unique not null check (username ~ '^[a-z0-9_]{3,20}$'),
  avatar_path text,
  avatar_decor text);

create table nicknames (
  owner uuid not null references profiles on delete cascade,
  friend uuid not null references profiles on delete cascade,
  nickname text not null check (length(nickname) between 1 and 30),
  primary key (owner, friend));

create table friendships (
  id uuid primary key default gen_random_uuid(),
  requester uuid not null references profiles, addressee uuid not null references profiles,
  status text not null default 'pending' check (status in ('pending','accepted')),
  check (requester <> addressee));
create unique index one_pair on friendships (least(requester,addressee), greatest(requester,addressee));

create table vlogs (
  id uuid primary key default gen_random_uuid(),
  owner uuid not null references profiles, vlog_date date not null,
  parts int not null, duration_ms bigint not null, unique (owner, vlog_date));

create table vlog_shares (
  vlog_id uuid references vlogs on delete cascade, friend uuid references profiles,
  primary key (vlog_id, friend));

create table messages (
  id bigint generated always as identity primary key,
  sender uuid not null references profiles, receiver uuid not null references profiles,
  body text not null check (length(body) between 1 and 1000),
  vlog_id uuid references vlogs on delete set null,
  created_at timestamptz not null default now());

create function new_user() returns trigger language plpgsql security definer set search_path = public as $$
begin insert into profiles values (new.id, new.raw_user_meta_data->>'username'); return new; end $$;
create trigger on_signup after insert on auth.users for each row execute function new_user();

create function are_friends(other uuid) returns boolean language sql security definer set search_path = public as $$
  select exists(select 1 from friendships where status='accepted'
    and ((requester=auth.uid() and addressee=other) or (addressee=auth.uid() and requester=other))) $$;
create function owns_vlog(v uuid) returns boolean language sql security definer set search_path = public as $$
  select exists(select 1 from vlogs where id=v and owner=auth.uid()) $$;
create function can_view(v uuid) returns boolean language sql security definer set search_path = public as $$
  select owns_vlog(v) or exists(select 1 from vlog_shares s join vlogs g on g.id=s.vlog_id
    where s.vlog_id=v and s.friend=auth.uid() and are_friends(g.owner)) $$;

alter table profiles enable row level security;
alter table nicknames enable row level security;
alter table friendships enable row level security;
alter table vlogs enable row level security;
alter table vlog_shares enable row level security;
alter table messages enable row level security;

create policy p_read on profiles for select to authenticated using (true);
create policy p_update on profiles for update to authenticated using (id=auth.uid()) with check (id=auth.uid());
revoke update on profiles from authenticated;
grant update (avatar_path, avatar_decor) on profiles to authenticated;
create policy n_owner on nicknames for all to authenticated using (owner=auth.uid()) with check (owner=auth.uid());
create policy f_read on friendships for select to authenticated using (auth.uid() in (requester,addressee));
create policy f_ask on friendships for insert to authenticated with check (requester=auth.uid() and status='pending');
create policy f_accept on friendships for update to authenticated using (addressee=auth.uid()) with check (addressee=auth.uid() and status='accepted');
create policy f_remove on friendships for delete to authenticated using (auth.uid() in (requester,addressee));
create policy v_read on vlogs for select to authenticated using (owner=auth.uid() or can_view(id));
create policy v_write on vlogs for all to authenticated using (owner=auth.uid()) with check (owner=auth.uid());
create policy s_read on vlog_shares for select to authenticated using (friend=auth.uid() or owns_vlog(vlog_id));
create policy s_add on vlog_shares for insert to authenticated with check (owns_vlog(vlog_id) and are_friends(friend));
create policy s_del on vlog_shares for delete to authenticated using (owns_vlog(vlog_id));
create policy m_read on messages for select to authenticated using (auth.uid() in (sender,receiver));
create policy m_send on messages for insert to authenticated with check (
  sender=auth.uid() and are_friends(receiver) and (vlog_id is null or can_view(vlog_id)));

revoke update on friendships from authenticated;
grant update (status) on friendships to authenticated;

insert into storage.buckets (id, name, public) values ('vlogs','vlogs',false);
-- path: <owner_id>/<vlog_id>/part1.mp4 and thumb.jpg
create policy o_all on storage.objects for all to authenticated
  using (bucket_id='vlogs' and (storage.foldername(name))[1]=auth.uid()::text)
  with check (bucket_id='vlogs' and (storage.foldername(name))[1]=auth.uid()::text);
create policy o_read on storage.objects for select to authenticated
  using (bucket_id='vlogs' and can_view(((storage.foldername(name))[2])::uuid));

insert into storage.buckets (id, name, public) values ('avatars','avatars',false);
create policy a_write on storage.objects for all to authenticated
  using (bucket_id='avatars' and (storage.foldername(name))[1]=auth.uid()::text)
  with check (bucket_id='avatars' and (storage.foldername(name))[1]=auth.uid()::text);
create policy a_read on storage.objects for select to authenticated
  using (bucket_id='avatars');

alter publication supabase_realtime add table messages, friendships, vlog_shares;
