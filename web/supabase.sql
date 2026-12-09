-- Қонақүй: бұлттағы ортақ база (Supabase → SQL Editor → New query → Run)
-- Бір жол (id = 1): бүкіл SQLite базасы base64 түрінде және нұсқа нөмірі.
-- Сайт (GitHub Pages), әкімші беті және Android қосымшасы осы жолды оқиды және жазады.

create table if not exists public.hotel_db (
  id          int primary key check (id = 1),
  version     bigint not null,
  data        text not null,
  updated_by  text not null default '',
  updated_at  timestamptz not null default now()
);

-- Соңғы нұсқалардың көшірмесі: қате жазылса, қалпына келтіруге болады
create table if not exists public.hotel_db_history (
  version     bigint primary key,
  data        text not null,
  updated_by  text not null,
  updated_at  timestamptz not null
);

create or replace function public.hotel_db_keep() returns trigger
language plpgsql security definer set search_path = public as $$
begin
  insert into hotel_db_history (version, data, updated_by, updated_at)
  values (new.version, new.data, new.updated_by, new.updated_at)
  on conflict (version) do nothing;
  delete from hotel_db_history where version < new.version - 50;
  return new;
end $$;

drop trigger if exists hotel_db_keep on public.hotel_db;
create trigger hotel_db_keep after insert or update on public.hotel_db
for each row execute function public.hotel_db_keep();

-- Нұсқа тек бірге өсе алады: ескі нұсқамен үстінен жазу мүмкін емес
create or replace function public.hotel_db_guard() returns trigger
language plpgsql as $$
begin
  if new.version <> old.version + 1 then raise exception 'version must grow by 1'; end if;
  return new;
end $$;

drop trigger if exists hotel_db_guard on public.hotel_db;
create trigger hotel_db_guard before update on public.hotel_db
for each row execute function public.hotel_db_guard();

-- Қол жеткізу: сайт anon (publishable) кілтімен оқиды, қосады және жаңартады; өшіру жоқ
alter table public.hotel_db enable row level security;
alter table public.hotel_db_history enable row level security;
grant select, insert, update on public.hotel_db to anon;
revoke all on public.hotel_db_history from anon;

drop policy if exists hotel_db_read on public.hotel_db;
drop policy if exists hotel_db_insert on public.hotel_db;
drop policy if exists hotel_db_update on public.hotel_db;
create policy hotel_db_read   on public.hotel_db for select to anon using (true);
create policy hotel_db_insert on public.hotel_db for insert to anon with check (id = 1);
create policy hotel_db_update on public.hotel_db for update to anon using (true) with check (id = 1);
