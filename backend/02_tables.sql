-- =====================================================================================
-- SaaS multi-negocio: roles, directorio, personal, planes, clientes, membresías, citas,
-- visitas/puntos y promociones. El id del negocio es el id del dueño (auth.users.id).
-- =====================================================================================

-- ---------------------------------------------------------------- Roles
alter table public.profiles add column if not exists role text
  check (role is null or role in ('owner', 'client'));
update public.profiles set role = 'owner' where role is null;   -- las cuentas existentes son dueños

-- ---------------------------------------------------------------- Código de negocio
create or replace function public.gen_join_code() returns text
language sql volatile set search_path = '' as $$
  -- 6 caracteres sin ambiguos (sin 0/O, 1/I/L).
  select string_agg(substr('ABCDEFGHJKMNPQRSTUVWXYZ23456789', 1 + floor(random() * 31)::int, 1), '')
    from generate_series(1, 6);
$$;

alter table public.business_profiles
  add column if not exists join_code        text,
  add column if not exists listed           boolean  not null default false,
  add column if not exists category         text     check (category is null or char_length(category) <= 40),
  add column if not exists description      text     check (description is null or char_length(description) <= 200),
  add column if not exists address          text     check (address is null or char_length(address) <= 120),
  add column if not exists phone            text     check (phone is null or char_length(phone) <= 30),
  add column if not exists points_per_visit smallint not null default 10 check (points_per_visit between 0 and 1000),
  add column if not exists booking_enabled  boolean  not null default true,
  add column if not exists slot_minutes     smallint not null default 30 check (slot_minutes in (10, 15, 20, 30, 45, 60)),
  add column if not exists min_notice_minutes smallint not null default 60 check (min_notice_minutes between 0 and 2880),
  add column if not exists max_days_ahead   smallint not null default 30 check (max_days_ahead between 1 and 180);

update public.business_profiles set join_code = public.gen_join_code() where join_code is null;
alter table public.business_profiles alter column join_code set default public.gen_join_code();
alter table public.business_profiles alter column join_code set not null;
create unique index if not exists business_profiles_join_code_key on public.business_profiles (join_code);
create index if not exists business_profiles_listed_idx on public.business_profiles (listed) where listed;

-- ---------------------------------------------------------------- Servicios agendables
-- Los servicios son productos de tipo "service"; con duración se pueden reservar.
alter table public.products add column if not exists duration_minutes smallint
  check (duration_minutes is null or duration_minutes between 5 and 480);

-- ---------------------------------------------------------------- Personal
create table if not exists public.staff (
  id          uuid primary key default gen_random_uuid(),
  business_id uuid not null default auth.uid() references auth.users (id) on delete cascade,
  name        text not null check (char_length(btrim(name)) between 1 and 60),
  title       text check (title is null or char_length(title) <= 40),
  -- null = atiende todos los servicios
  service_ids uuid[],
  active      boolean not null default true,
  sort_order  integer not null default 0,
  created_at  timestamptz not null default now(),
  updated_at  timestamptz not null default now()
);
create index if not exists staff_business_idx on public.staff (business_id);

-- ---------------------------------------------------------------- Planes de membresía
create table if not exists public.membership_plans (
  id              uuid primary key default gen_random_uuid(),
  business_id     uuid not null default auth.uid() references auth.users (id) on delete cascade,
  name            text not null check (char_length(btrim(name)) between 1 and 60),
  description     text check (description is null or char_length(description) <= 200),
  benefits        text check (benefits is null or char_length(benefits) <= 300),
  price_cents     integer not null check (price_cents between 0 and 9999999),
  duration_days   smallint not null check (duration_days between 1 and 730),
  -- null = visitas ilimitadas durante la vigencia
  visits_included smallint check (visits_included is null or visits_included between 1 and 999),
  active          boolean not null default true,
  created_at      timestamptz not null default now(),
  updated_at      timestamptz not null default now()
);
create index if not exists plans_business_idx on public.membership_plans (business_id);

-- ---------------------------------------------------------------- Clientes de cada negocio
create table if not exists public.business_clients (
  business_id uuid not null references auth.users (id) on delete cascade,
  client_id   uuid not null references auth.users (id) on delete cascade,
  points      integer not null default 0,
  notes       text check (notes is null or char_length(notes) <= 300),   -- solo las ve el dueño
  joined_at   timestamptz not null default now(),
  updated_at  timestamptz not null default now(),
  primary key (business_id, client_id),
  check (business_id <> client_id)
);
create index if not exists business_clients_client_idx on public.business_clients (client_id);

-- ---------------------------------------------------------------- Membresías asignadas
create table if not exists public.client_memberships (
  id              uuid primary key default gen_random_uuid(),
  business_id     uuid not null,
  client_id       uuid not null,
  plan_id         uuid references public.membership_plans (id) on delete set null,
  plan_name       text not null,
  benefits        text,
  price_cents     integer not null default 0,
  starts_on       date not null,
  ends_on         date not null,
  visits_included smallint,
  visits_used     smallint not null default 0 check (visits_used >= 0),
  status          text not null default 'active' check (status in ('active', 'cancelled')),
  created_at      timestamptz not null default now(),
  updated_at      timestamptz not null default now(),
  check (ends_on >= starts_on),
  foreign key (business_id, client_id) references public.business_clients (business_id, client_id) on delete cascade
);
create index if not exists memberships_client_idx on public.client_memberships (business_id, client_id, ends_on desc);

-- ---------------------------------------------------------------- Citas
create table if not exists public.appointments (
  id               uuid primary key default gen_random_uuid(),
  business_id      uuid not null,
  client_id        uuid not null,
  service_id       uuid,
  service_name     text not null,
  price_cents      integer not null default 0,
  staff_id         uuid references public.staff (id) on delete set null,
  starts_at        timestamptz not null,
  ends_at          timestamptz not null,
  status           text not null default 'confirmed'
                   check (status in ('pending', 'confirmed', 'in_progress', 'completed', 'cancelled', 'no_show')),
  note             text check (note is null or char_length(note) <= 200),
  cancelled_by     text check (cancelled_by is null or cancelled_by in ('client', 'business')),
  created_by       uuid,
  created_at       timestamptz not null default now(),
  updated_at       timestamptz not null default now(),
  check (ends_at > starts_at),
  foreign key (business_id, client_id) references public.business_clients (business_id, client_id) on delete cascade,
  -- Sin traslapes por profesional (citas vivas).
  constraint appointments_no_overlap_staff exclude using gist (
    staff_id with =, tstzrange(starts_at, ends_at) with &&
  ) where (staff_id is not null and status in ('pending', 'confirmed', 'in_progress')),
  -- Negocios sin personal: un solo recurso por negocio.
  constraint appointments_no_overlap_business exclude using gist (
    business_id with =, tstzrange(starts_at, ends_at) with &&
  ) where (staff_id is null and status in ('pending', 'confirmed', 'in_progress'))
);
create index if not exists appointments_business_time_idx on public.appointments (business_id, starts_at);
create index if not exists appointments_client_idx on public.appointments (client_id, starts_at);

-- ---------------------------------------------------------------- Visitas y puntos
create table if not exists public.visits (
  id             uuid primary key default gen_random_uuid(),
  business_id    uuid not null,
  client_id      uuid not null,
  appointment_id uuid unique references public.appointments (id) on delete set null,
  membership_id  uuid references public.client_memberships (id) on delete set null,
  service_name   text,
  points         integer not null default 0,
  visited_at     timestamptz not null default now(),
  foreign key (business_id, client_id) references public.business_clients (business_id, client_id) on delete cascade
);
create index if not exists visits_client_idx on public.visits (business_id, client_id, visited_at desc);

create table if not exists public.points_ledger (
  id          uuid primary key default gen_random_uuid(),
  business_id uuid not null,
  client_id   uuid not null,
  delta       integer not null check (delta <> 0 and delta between -100000 and 100000),
  reason      text not null check (reason in ('visit', 'redeem', 'adjust')),
  note        text check (note is null or char_length(note) <= 120),
  visit_id    uuid references public.visits (id) on delete set null,
  created_at  timestamptz not null default now(),
  foreign key (business_id, client_id) references public.business_clients (business_id, client_id) on delete cascade
);
create index if not exists points_client_idx on public.points_ledger (business_id, client_id, created_at desc);

-- ---------------------------------------------------------------- Promociones
create table if not exists public.promotions (
  id          uuid primary key default gen_random_uuid(),
  business_id uuid not null default auth.uid() references auth.users (id) on delete cascade,
  title       text not null check (char_length(btrim(title)) between 1 and 60),
  body        text not null check (char_length(btrim(body)) between 1 and 240),
  recipients  integer not null default 0,
  created_at  timestamptz not null default now()
);
create index if not exists promotions_business_idx on public.promotions (business_id, created_at desc);

-- ---------------------------------------------------------------- Stripe
alter table public.subscriptions add column if not exists provider text not null default 'google_play'
  check (provider in ('google_play', 'stripe'));
create table if not exists public.stripe_customers (
  user_id     uuid primary key references auth.users (id) on delete cascade,
  customer_id text not null unique,
  created_at  timestamptz not null default now()
);

-- ---------------------------------------------------------------- updated_at
drop trigger if exists staff_touch on public.staff;
create trigger staff_touch before update on public.staff for each row execute function public.tg_touch_updated_at();
drop trigger if exists plans_touch on public.membership_plans;
create trigger plans_touch before update on public.membership_plans for each row execute function public.tg_touch_updated_at();
drop trigger if exists clients_touch on public.business_clients;
create trigger clients_touch before update on public.business_clients for each row execute function public.tg_touch_updated_at();
drop trigger if exists memberships_touch on public.client_memberships;
create trigger memberships_touch before update on public.client_memberships for each row execute function public.tg_touch_updated_at();
drop trigger if exists appointments_touch on public.appointments;
create trigger appointments_touch before update on public.appointments for each row execute function public.tg_touch_updated_at();

-- ---------------------------------------------------------------- RLS
alter table public.staff              enable row level security;
alter table public.membership_plans   enable row level security;
alter table public.business_clients   enable row level security;
alter table public.client_memberships enable row level security;
alter table public.appointments       enable row level security;
alter table public.visits             enable row level security;
alter table public.points_ledger      enable row level security;
alter table public.promotions         enable row level security;
alter table public.stripe_customers   enable row level security;

-- El dueño administra lo suyo directamente; los clientes leen lo suyo. Lo demás pasa por funciones.
create policy staff_owner_all on public.staff for all to authenticated
  using (business_id = (select auth.uid())) with check (business_id = (select auth.uid()));
create policy plans_owner_all on public.membership_plans for all to authenticated
  using (business_id = (select auth.uid())) with check (business_id = (select auth.uid()));
create policy promotions_owner_select on public.promotions for select to authenticated
  using (business_id = (select auth.uid()));

create policy clients_select on public.business_clients for select to authenticated
  using (business_id = (select auth.uid()) or client_id = (select auth.uid()));
create policy clients_owner_update on public.business_clients for update to authenticated
  using (business_id = (select auth.uid())) with check (business_id = (select auth.uid()));

create policy memberships_select on public.client_memberships for select to authenticated
  using (business_id = (select auth.uid()) or client_id = (select auth.uid()));
create policy appointments_select on public.appointments for select to authenticated
  using (business_id = (select auth.uid()) or client_id = (select auth.uid()));
create policy visits_select on public.visits for select to authenticated
  using (business_id = (select auth.uid()) or client_id = (select auth.uid()));
create policy points_select on public.points_ledger for select to authenticated
  using (business_id = (select auth.uid()) or client_id = (select auth.uid()));
create policy stripe_customers_deny on public.stripe_customers for all to anon, authenticated using (false);

-- Logotipo: lo ven también los clientes del negocio y cualquiera si el negocio está en el directorio.
create or replace function public.can_view_business(p_folder text) returns boolean
language sql stable security definer set search_path = '' as $$
  select case when p_folder !~ '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$' then false
  else p_folder::uuid = auth.uid()
      or exists (select 1 from public.business_clients c where c.business_id = p_folder::uuid and c.client_id = auth.uid())
      or exists (select 1 from public.business_profiles b where b.user_id = p_folder::uuid and b.listed) end;
$$;
revoke all on function public.can_view_business(text) from public, anon;
grant execute on function public.can_view_business(text) to authenticated;

create policy business_logos_select_clients on storage.objects for select to authenticated
  using (bucket_id = 'business-logos'
         and public.can_view_business((storage.foldername(name))[1]));
