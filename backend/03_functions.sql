-- =====================================================================================
-- Funciones del modelo SaaS: directorio, reservas en tiempo real, membresías, visitas,
-- puntos, promociones y avisos push. Todas validan quién llama (auth.uid()).
-- =====================================================================================

alter table public.business_clients add column if not exists archived boolean not null default false;

-- ---------------------------------------------------------------- Utilidades
create or replace function public._is_en(p_user uuid) returns boolean
language sql stable security definer set search_path = '' as $$
  select coalesce(public.user_language(p_user), 'es') = 'en';
$$;

/** Fecha y hora legibles en la zona del negocio y el idioma de quien recibe. */
create or replace function public._fmt_when(p_at timestamptz, p_tz text, p_en boolean) returns text
language sql stable set search_path = '' as $$
  select case when p_en then to_char(p_at at time zone p_tz, 'Mon DD, HH12:MI AM')
              else to_char(p_at at time zone p_tz, 'DD/MM/YYYY HH24:MI') end;
$$;

create or replace function public._display_name(p_user uuid) returns text
language sql stable security definer set search_path = '' as $$
  select coalesce(nullif(btrim(p.display_name), ''), split_part(p.email, '@', 1), 'Cliente')
    from public.profiles p where p.id = p_user;
$$;

/** Encola un aviso en el idioma de quien lo recibe. */
create or replace function public._notify(
  p_user uuid, p_kind public.notification_kind,
  p_title_es text, p_body_es text, p_title_en text, p_body_en text,
  p_data jsonb, p_dedupe text, p_send_after timestamptz default now()
) returns uuid
language plpgsql security definer set search_path = '' as $$
declare v_en boolean := public._is_en(p_user);
begin
  return public.enqueue_notification(
    p_user, p_kind,
    case when v_en then p_title_en else p_title_es end,
    case when v_en then p_body_en else p_body_es end,
    coalesce(p_data, '{}'::jsonb), p_dedupe, p_send_after, interval '2 days');
end $$;

/** Pide al despachador que envíe ya (sin esperar al cron de 5 minutos). */
create or replace function public._kick_dispatch() returns void
language plpgsql security definer set search_path = '' as $$
declare v_url text;
begin
  select a.push_dispatch_url into v_url from public.app_config a where a.id = 1;
  if v_url is not null and to_regprocedure('net.http_post(text,jsonb,jsonb,jsonb,integer)') is not null then
    execute 'select net.http_post(url := $1, body := ''{}''::jsonb, timeout_milliseconds := 10000)' using v_url;
  end if;
exception when others then
  raise warning '_kick_dispatch: %', sqlerrm;
end $$;

create or replace function public._require_uid() returns uuid
language plpgsql stable set search_path = '' as $$
declare v uuid := auth.uid();
begin
  if v is null then raise exception 'not_authenticated' using errcode = '28000'; end if;
  return v;
end $$;

-- ---------------------------------------------------------------- Rol
create or replace function public.set_role(p_role text) returns text
language plpgsql security definer set search_path = '' as $$
declare v_uid uuid := public._require_uid();
begin
  if p_role not in ('owner', 'client') then raise exception 'invalid_role' using errcode = 'P0001'; end if;
  update public.profiles set role = p_role where id = v_uid;
  return p_role;
end $$;

create or replace function public.get_my_role() returns text
language sql stable security definer set search_path = '' as $$
  select role from public.profiles where id = auth.uid();
$$;

-- ---------------------------------------------------------------- Negocio (vista pública)
create or replace function public._business_json(p_business uuid) returns jsonb
language sql stable security definer set search_path = '' as $$
  select jsonb_build_object(
    'id', b.user_id, 'trade_name', coalesce(b.trade_name, 'Negocio'), 'category', b.category,
    'description', b.description, 'address', b.address, 'phone', b.phone,
    'logo_path', b.logo_path, 'logo_version', b.logo_version,
    'color_primary', b.color_primary, 'color_secondary', b.color_secondary,
    'color_accent', b.color_accent, 'color_background', b.color_background,
    'timezone', b.timezone, 'hours', b.hours, 'booking_enabled', b.booking_enabled,
    'slot_minutes', b.slot_minutes, 'points_per_visit', b.points_per_visit, 'listed', b.listed)
  from public.business_profiles b where b.user_id = p_business;
$$;

create or replace function public.search_businesses(p_query text default null) returns jsonb
language plpgsql stable security definer set search_path = '' as $$
declare v_uid uuid := public._require_uid(); v_q text := nullif(btrim(coalesce(p_query, '')), '');
begin
  return coalesce((
    select jsonb_agg(public._business_json(b.user_id)
             || jsonb_build_object('is_member', exists (select 1 from public.business_clients c
                                                         where c.business_id = b.user_id and c.client_id = v_uid))
             order by b.trade_name)
      from (select * from public.business_profiles b
             where b.listed and b.trade_name is not null and b.user_id <> v_uid
               and (v_q is null or b.trade_name ilike '%' || v_q || '%' or b.category ilike '%' || v_q || '%')
             order by b.trade_name limit 40) b), '[]'::jsonb);
end $$;

create or replace function public.find_business_by_code(p_code text) returns jsonb
language plpgsql stable security definer set search_path = '' as $$
declare v_id uuid;
begin
  perform public._require_uid();
  select user_id into v_id from public.business_profiles where join_code = upper(btrim(p_code));
  if v_id is null then raise exception 'code_not_found' using errcode = 'P0001'; end if;
  return public._business_json(v_id);
end $$;

create or replace function public.join_business(p_business_id uuid, p_code text default null) returns jsonb
language plpgsql security definer set search_path = '' as $$
declare v_uid uuid := public._require_uid(); b record; v_new boolean;
begin
  select * into b from public.business_profiles where user_id = p_business_id;
  if b.user_id is null then raise exception 'business_not_found' using errcode = 'P0001'; end if;
  if b.user_id = v_uid then raise exception 'own_business' using errcode = 'P0001'; end if;
  if not b.listed and (p_code is null or upper(btrim(p_code)) <> b.join_code) then
    raise exception 'code_required' using errcode = 'P0001';
  end if;
  insert into public.business_clients (business_id, client_id) values (p_business_id, v_uid)
  on conflict (business_id, client_id) do update set archived = false
  returning (xmax = 0) into v_new;
  if v_new then
    perform public._notify(p_business_id, 'appointment',
      'Nuevo cliente', public._display_name(v_uid) || ' se unió a tu negocio.',
      'New client', public._display_name(v_uid) || ' joined your business.',
      jsonb_build_object('deeplink', 'clients'), 'join:' || v_uid::text);
    perform public._kick_dispatch();
  end if;
  return public._business_json(p_business_id);
end $$;

create or replace function public.set_business_archived(p_business_id uuid, p_archived boolean) returns void
language plpgsql security definer set search_path = '' as $$
begin
  update public.business_clients set archived = p_archived
   where business_id = p_business_id and client_id = public._require_uid();
end $$;

-- ---------------------------------------------------------------- Membresía vigente
create or replace function public._active_membership(p_business uuid, p_client uuid) returns public.client_memberships
language sql stable security definer set search_path = '' as $$
  select m.* from public.client_memberships m
    join public.business_profiles b on b.user_id = m.business_id
   where m.business_id = p_business and m.client_id = p_client and m.status = 'active'
     and (now() at time zone b.timezone)::date between m.starts_on and m.ends_on
     and (m.visits_included is null or m.visits_used < m.visits_included)
   order by m.ends_on desc limit 1;
$$;

create or replace function public._membership_json(m public.client_memberships) returns jsonb
language sql stable set search_path = '' as $$
  select case when m.id is null then null else jsonb_build_object(
    'id', m.id, 'plan_name', m.plan_name, 'benefits', m.benefits, 'price_cents', m.price_cents,
    'starts_on', m.starts_on, 'ends_on', m.ends_on, 'visits_included', m.visits_included,
    'visits_used', m.visits_used, 'status', m.status) end;
$$;

create or replace function public._appointment_json(a public.appointments) returns jsonb
language sql stable security definer set search_path = '' as $$
  select jsonb_build_object(
    'id', a.id, 'business_id', a.business_id, 'client_id', a.client_id,
    'client_name', public._display_name(a.client_id),
    'service_id', a.service_id, 'service_name', a.service_name, 'price_cents', a.price_cents,
    'staff_id', a.staff_id, 'staff_name', (select s.name from public.staff s where s.id = a.staff_id),
    'starts_at', a.starts_at, 'ends_at', a.ends_at, 'status', a.status, 'note', a.note,
    'cancelled_by', a.cancelled_by);
$$;

-- ---------------------------------------------------------------- Cliente: mis negocios e inicio
create or replace function public.my_businesses() returns jsonb
language plpgsql stable security definer set search_path = '' as $$
declare v_uid uuid := public._require_uid();
begin
  return coalesce((
    select jsonb_agg(public._business_json(c.business_id) || jsonb_build_object(
      'points', c.points,
      'membership', public._membership_json(public._active_membership(c.business_id, v_uid)),
      'next_appointment', (select public._appointment_json(a) from public.appointments a
                            where a.business_id = c.business_id and a.client_id = v_uid
                              and a.status in ('pending', 'confirmed') and a.starts_at > now()
                            order by a.starts_at limit 1))
      order by c.joined_at)
      from public.business_clients c where c.client_id = v_uid and not c.archived), '[]'::jsonb);
end $$;

create or replace function public.client_home(p_business_id uuid) returns jsonb
language plpgsql stable security definer set search_path = '' as $$
declare v_uid uuid := public._require_uid(); c record;
begin
  select * into c from public.business_clients where business_id = p_business_id and client_id = v_uid;
  if c.client_id is null then raise exception 'not_a_member' using errcode = 'P0001'; end if;
  return jsonb_build_object(
    'business', public._business_json(p_business_id),
    'points', c.points,
    'membership', public._membership_json(public._active_membership(p_business_id, v_uid)),
    'memberships', coalesce((select jsonb_agg(public._membership_json(m) order by m.ends_on desc)
                               from (select * from public.client_memberships m
                                      where m.business_id = p_business_id and m.client_id = v_uid
                                      order by m.ends_on desc limit 10) m), '[]'::jsonb),
    'services', coalesce((select jsonb_agg(jsonb_build_object('id', p.id, 'name', p.name, 'description', p.description,
                                   'price_cents', p.price_cents, 'duration_minutes', p.duration_minutes) order by p.sort_order, p.name)
                            from public.products p
                           where p.user_id = p_business_id and p.kind = 'service' and p.duration_minutes is not null
                             and p.deleted_at is null and not p.hidden), '[]'::jsonb),
    'staff', coalesce((select jsonb_agg(jsonb_build_object('id', s.id, 'name', s.name, 'title', s.title,
                                'service_ids', s.service_ids) order by s.sort_order, s.name)
                         from public.staff s where s.business_id = p_business_id and s.active), '[]'::jsonb),
    'upcoming', coalesce((select jsonb_agg(public._appointment_json(a) order by a.starts_at)
                            from public.appointments a
                           where a.business_id = p_business_id and a.client_id = v_uid
                             and a.status in ('pending', 'confirmed', 'in_progress') and a.ends_at > now()), '[]'::jsonb),
    'past', coalesce((select jsonb_agg(public._appointment_json(a) order by a.starts_at desc)
                        from (select * from public.appointments a
                               where a.business_id = p_business_id and a.client_id = v_uid
                                 and (a.status in ('completed', 'cancelled', 'no_show') or a.ends_at <= now())
                               order by a.starts_at desc limit 20) a), '[]'::jsonb),
    'visits', coalesce((select jsonb_agg(jsonb_build_object('id', v.id, 'service_name', v.service_name,
                                 'points', v.points, 'visited_at', v.visited_at) order by v.visited_at desc)
                          from (select * from public.visits v where v.business_id = p_business_id and v.client_id = v_uid
                                 order by v.visited_at desc limit 20) v), '[]'::jsonb),
    'ledger', coalesce((select jsonb_agg(jsonb_build_object('delta', l.delta, 'reason', l.reason, 'note', l.note,
                                 'created_at', l.created_at) order by l.created_at desc)
                          from (select * from public.points_ledger l where l.business_id = p_business_id and l.client_id = v_uid
                                 order by l.created_at desc limit 20) l), '[]'::jsonb),
    'promotions', coalesce((select jsonb_agg(jsonb_build_object('id', p.id, 'title', p.title, 'body', p.body,
                                     'created_at', p.created_at) order by p.created_at desc)
                              from (select * from public.promotions p where p.business_id = p_business_id
                                     and p.created_at > c.joined_at - interval '30 days'
                                     order by p.created_at desc limit 5) p), '[]'::jsonb)
  );
end $$;

-- ---------------------------------------------------------------- Disponibilidad
/** Profesionales activos que dan el servicio; vacío si el negocio no tiene personal. */
create or replace function public._candidate_staff(p_business uuid, p_service uuid, p_staff uuid) returns uuid[]
language sql stable security definer set search_path = '' as $$
  select coalesce(array_agg(s.id order by s.sort_order, s.name), '{}')
    from public.staff s
   where s.business_id = p_business and s.active
     and (s.service_ids is null or cardinality(s.service_ids) = 0 or p_service = any (s.service_ids))
     and (p_staff is null or s.id = p_staff);
$$;

create or replace function public._is_free(p_business uuid, p_staff uuid, p_from timestamptz, p_to timestamptz) returns boolean
language sql stable security definer set search_path = '' as $$
  select not exists (
    select 1 from public.appointments a
     where a.business_id = p_business
       and a.status in ('pending', 'confirmed', 'in_progress')
       and ((p_staff is null and a.staff_id is null) or a.staff_id = p_staff)
       and tstzrange(a.starts_at, a.ends_at) && tstzrange(p_from, p_to));
$$;

/** Minutos desde la medianoche de "HH:MM" ("24:00" = 1440). */
create or replace function public._hm(p text) returns int
language sql immutable set search_path = '' as $$
  select split_part(p, ':', 1)::int * 60 + split_part(p, ':', 2)::int;
$$;

/** Intervalos abiertos de un día de la semana (1 = lunes) en minutos; sin horario definido: 09:00–19:00. */
create or replace function public._day_intervals(p_hours jsonb, p_isodow int) returns table (open_m int, close_m int)
language sql stable set search_path = '' as $$
  select 540, 1140 where jsonb_array_length(coalesce(p_hours, '[]')) = 0
  union all
  select public._hm(i ->> 'open'), public._hm(i ->> 'close')
    from jsonb_array_elements(coalesce(p_hours, '[]')) d,
         jsonb_array_elements(coalesce(d -> 'intervals', '[]')) i
   where (d ->> 'day')::int = p_isodow and not coalesce((d ->> 'closed')::boolean, false);
$$;

/** ¿La cita cabe completa en algún intervalo del horario de ese día? */
create or replace function public._within_hours(p_business uuid, p_from timestamptz, p_to timestamptz) returns boolean
language plpgsql stable security definer set search_path = '' as $$
declare b record; v_local timestamp; v_from int; v_to int;
begin
  select * into b from public.business_profiles where user_id = p_business;
  v_local := p_from at time zone b.timezone;
  v_from := extract(hour from v_local)::int * 60 + extract(minute from v_local)::int;
  v_to := v_from + ceil(extract(epoch from (p_to - p_from)) / 60)::int;
  return exists (select 1 from public._day_intervals(b.hours, extract(isodow from v_local)::int) iv
                  where v_from >= iv.open_m and v_to <= iv.close_m);
end $$;

create or replace function public.available_slots(
  p_business_id uuid, p_service_id uuid, p_date date, p_staff_id uuid default null
) returns jsonb
language plpgsql stable security definer set search_path = '' as $$
declare
  v_uid uuid := public._require_uid();
  b record; v_dur int; v_today date; iv record; v_m int; v_cands uuid[]; v_has_staff boolean;
  v_start timestamptz; v_end timestamptz; v_free uuid[]; s uuid;
  v_out jsonb := '[]'::jsonb; v_owner boolean;
begin
  select * into b from public.business_profiles where user_id = p_business_id;
  if b.user_id is null then raise exception 'business_not_found' using errcode = 'P0001'; end if;
  v_owner := v_uid = p_business_id;
  if not v_owner and not exists (select 1 from public.business_clients c where c.business_id = p_business_id and c.client_id = v_uid) then
    raise exception 'not_a_member' using errcode = 'P0001';
  end if;
  if not b.booking_enabled and not v_owner then return '[]'::jsonb; end if;
  select duration_minutes into v_dur from public.products
   where id = p_service_id and user_id = p_business_id and kind = 'service' and deleted_at is null;
  if v_dur is null then raise exception 'service_not_bookable' using errcode = 'P0001'; end if;

  v_today := (now() at time zone b.timezone)::date;
  if p_date < v_today or (not v_owner and p_date > v_today + b.max_days_ahead) then return '[]'::jsonb; end if;

  v_has_staff := exists (select 1 from public.staff where business_id = p_business_id and active);
  v_cands := public._candidate_staff(p_business_id, p_service_id, p_staff_id);
  if v_has_staff and cardinality(v_cands) = 0 then return '[]'::jsonb; end if;

  for iv in select * from public._day_intervals(b.hours, extract(isodow from p_date)::int) order by 1 loop
    v_m := iv.open_m;
    while v_m + v_dur <= iv.close_m loop
      v_start := (p_date::timestamp + make_interval(mins => v_m)) at time zone b.timezone;
      v_end := v_start + make_interval(mins => v_dur);
      if v_start >= now() + make_interval(mins => case when v_owner then 0 else b.min_notice_minutes end) then
        v_free := '{}';
        if v_has_staff then
          foreach s in array v_cands loop
            if public._is_free(p_business_id, s, v_start, v_end) then v_free := v_free || s; end if;
          end loop;
          if cardinality(v_free) > 0 then
            v_out := v_out || jsonb_build_array(jsonb_build_object('starts_at', v_start, 'ends_at', v_end, 'staff_ids', to_jsonb(v_free)));
          end if;
        elsif public._is_free(p_business_id, null, v_start, v_end) then
          v_out := v_out || jsonb_build_array(jsonb_build_object('starts_at', v_start, 'ends_at', v_end, 'staff_ids', '[]'::jsonb));
        end if;
      end if;
      v_m := v_m + b.slot_minutes;
    end loop;
  end loop;
  return v_out;
end $$;

-- ---------------------------------------------------------------- Reservar
create or replace function public._book(
  p_business uuid, p_client uuid, p_service uuid, p_starts timestamptz, p_staff uuid, p_note text, p_by uuid
) returns jsonb
language plpgsql security definer set search_path = '' as $$
declare
  b record; p record; v_end timestamptz; v_owner boolean := p_by = p_business; v_has_staff boolean;
  v_cands uuid[]; v_staff uuid; s uuid; a public.appointments; v_tz text; v_when_es text; v_when_en text;
begin
  select * into b from public.business_profiles where user_id = p_business;
  if b.user_id is null then raise exception 'business_not_found' using errcode = 'P0001'; end if;
  if not exists (select 1 from public.business_clients c where c.business_id = p_business and c.client_id = p_client) then
    raise exception 'not_a_member' using errcode = 'P0001';
  end if;
  if not v_owner and not b.booking_enabled then raise exception 'booking_disabled' using errcode = 'P0001'; end if;
  select * into p from public.products
   where id = p_service and user_id = p_business and kind = 'service' and duration_minutes is not null and deleted_at is null;
  if p.id is null or (p.hidden and not v_owner) then raise exception 'service_not_bookable' using errcode = 'P0001'; end if;

  v_end := p_starts + make_interval(mins => p.duration_minutes);
  if not v_owner then
    if p_starts < now() + make_interval(mins => b.min_notice_minutes) then raise exception 'too_soon' using errcode = 'P0001'; end if;
    if (p_starts at time zone b.timezone)::date > (now() at time zone b.timezone)::date + b.max_days_ahead then
      raise exception 'too_far' using errcode = 'P0001';
    end if;
    if not public._within_hours(p_business, p_starts, v_end) then raise exception 'outside_hours' using errcode = 'P0001'; end if;
    if (select count(*) from public.appointments a where a.business_id = p_business and a.client_id = p_client
          and a.status in ('pending', 'confirmed') and a.starts_at > now()) >= 5 then
      raise exception 'too_many_appointments' using errcode = 'P0001';
    end if;
  elsif p_starts < now() - interval '1 day' then
    raise exception 'in_the_past' using errcode = 'P0001';
  end if;

  v_has_staff := exists (select 1 from public.staff where business_id = p_business and active);
  if v_has_staff then
    v_cands := public._candidate_staff(p_business, p_service, p_staff);
    if cardinality(v_cands) = 0 then raise exception 'staff_unavailable' using errcode = 'P0001'; end if;
    -- El primer profesional libre (el elegido, si se eligió uno).
    foreach s in array v_cands loop
      if public._is_free(p_business, s, p_starts, v_end) then v_staff := s; exit; end if;
    end loop;
    if v_staff is null then raise exception 'slot_taken' using errcode = 'P0001'; end if;
  elsif not public._is_free(p_business, null, p_starts, v_end) then
    raise exception 'slot_taken' using errcode = 'P0001';
  end if;

  begin
    insert into public.appointments (business_id, client_id, service_id, service_name, price_cents, staff_id,
                                     starts_at, ends_at, status, note, created_by)
    values (p_business, p_client, p.id, p.name, p.price_cents, v_staff, p_starts, v_end, 'confirmed',
            nullif(btrim(left(p_note, 200)), ''), p_by)
    returning * into a;
  exception when exclusion_violation then
    raise exception 'slot_taken' using errcode = 'P0001';
  end;

  v_tz := b.timezone;
  if v_owner then
    perform public._notify(p_client, 'appointment',
      'Cita agendada', coalesce(b.trade_name, 'Tu negocio') || ' te agendó ' || p.name || ' el ' || public._fmt_when(p_starts, v_tz, false) || '.',
      'Appointment booked', coalesce(b.trade_name, 'Your business') || ' booked ' || p.name || ' for ' || public._fmt_when(p_starts, v_tz, true) || '.',
      jsonb_build_object('deeplink', 'appointments', 'business_id', p_business), 'appt:' || a.id || ':new');
  else
    perform public._notify(p_client, 'appointment',
      'Cita confirmada', p.name || ' en ' || coalesce(b.trade_name, 'el negocio') || ', ' || public._fmt_when(p_starts, v_tz, false) || '.',
      'Appointment confirmed', p.name || ' at ' || coalesce(b.trade_name, 'the business') || ', ' || public._fmt_when(p_starts, v_tz, true) || '.',
      jsonb_build_object('deeplink', 'appointments', 'business_id', p_business), 'appt:' || a.id || ':new');
    perform public._notify(p_business, 'appointment',
      'Nueva cita', public._display_name(p_client) || ': ' || p.name || ', ' || public._fmt_when(p_starts, v_tz, false) || '.',
      'New appointment', public._display_name(p_client) || ': ' || p.name || ', ' || public._fmt_when(p_starts, v_tz, true) || '.',
      jsonb_build_object('deeplink', 'agenda'), 'appt:' || a.id || ':owner');
  end if;
  perform public._kick_dispatch();
  return public._appointment_json(a);
end $$;

create or replace function public.book_appointment(
  p_business_id uuid, p_service_id uuid, p_starts_at timestamptz, p_staff_id uuid default null, p_note text default null
) returns jsonb
language plpgsql security definer set search_path = '' as $$
declare v_uid uuid := public._require_uid();
begin
  return public._book(p_business_id, v_uid, p_service_id, p_starts_at, p_staff_id, p_note, v_uid);
end $$;

create or replace function public.owner_book(
  p_client_id uuid, p_service_id uuid, p_starts_at timestamptz, p_staff_id uuid default null, p_note text default null
) returns jsonb
language plpgsql security definer set search_path = '' as $$
declare v_uid uuid := public._require_uid();
begin
  return public._book(v_uid, p_client_id, p_service_id, p_starts_at, p_staff_id, p_note, v_uid);
end $$;

-- ---------------------------------------------------------------- Visitas y puntos
create or replace function public._record_visit(p_business uuid, p_client uuid, p_appointment uuid, p_service text) returns uuid
language plpgsql security definer set search_path = '' as $$
declare m public.client_memberships; v_points int; v_id uuid;
begin
  m := public._active_membership(p_business, p_client);
  select points_per_visit into v_points from public.business_profiles where user_id = p_business;
  insert into public.visits (business_id, client_id, appointment_id, membership_id, service_name, points)
  values (p_business, p_client, p_appointment, m.id, p_service, coalesce(v_points, 0))
  on conflict (appointment_id) do nothing
  returning id into v_id;
  if v_id is not null and m.id is not null then
    update public.client_memberships set visits_used = visits_used + 1 where id = m.id;
  end if;
  if v_id is not null and coalesce(v_points, 0) > 0 then
    insert into public.points_ledger (business_id, client_id, delta, reason, visit_id)
    values (p_business, p_client, v_points, 'visit', v_id);
    update public.business_clients set points = points + v_points where business_id = p_business and client_id = p_client;
  end if;
  return v_id;
end $$;

create or replace function public.record_visit(p_client_id uuid, p_service_name text default null) returns uuid
language plpgsql security definer set search_path = '' as $$
declare v_uid uuid := public._require_uid();
begin
  if not exists (select 1 from public.business_clients where business_id = v_uid and client_id = p_client_id) then
    raise exception 'not_a_member' using errcode = 'P0001';
  end if;
  return public._record_visit(v_uid, p_client_id, null, nullif(btrim(left(p_service_name, 60)), ''));
end $$;

create or replace function public.adjust_points(p_client_id uuid, p_delta int, p_note text default null) returns int
language plpgsql security definer set search_path = '' as $$
declare v_uid uuid := public._require_uid(); v_now int;
begin
  if p_delta = 0 then raise exception 'invalid_amount' using errcode = 'P0001'; end if;
  select points into v_now from public.business_clients where business_id = v_uid and client_id = p_client_id for update;
  if v_now is null then raise exception 'not_a_member' using errcode = 'P0001'; end if;
  if v_now + p_delta < 0 then raise exception 'not_enough_points' using errcode = 'P0001'; end if;
  insert into public.points_ledger (business_id, client_id, delta, reason, note)
  values (v_uid, p_client_id, p_delta, case when p_delta < 0 then 'redeem' else 'adjust' end, nullif(btrim(left(p_note, 120)), ''));
  update public.business_clients set points = v_now + p_delta where business_id = v_uid and client_id = p_client_id;
  return v_now + p_delta;
end $$;

-- ---------------------------------------------------------------- Estado de las citas
create or replace function public.set_appointment_status(p_id uuid, p_status text) returns jsonb
language plpgsql security definer set search_path = '' as $$
declare v_uid uuid := public._require_uid(); a public.appointments; b record;
begin
  select * into a from public.appointments where id = p_id for update;
  if a.id is null then raise exception 'not_found' using errcode = 'P0001'; end if;
  select * into b from public.business_profiles where user_id = a.business_id;

  if v_uid = a.client_id and v_uid <> a.business_id then
    -- El cliente solo puede cancelar una cita que no ha empezado.
    if p_status <> 'cancelled' or a.status not in ('pending', 'confirmed') or a.starts_at <= now() then
      raise exception 'not_allowed' using errcode = 'P0001';
    end if;
    update public.appointments set status = 'cancelled', cancelled_by = 'client' where id = p_id returning * into a;
    perform public._notify(a.business_id, 'appointment',
      'Cita cancelada', public._display_name(a.client_id) || ' canceló ' || a.service_name || ' del ' || public._fmt_when(a.starts_at, b.timezone, false) || '.',
      'Appointment canceled', public._display_name(a.client_id) || ' canceled ' || a.service_name || ' on ' || public._fmt_when(a.starts_at, b.timezone, true) || '.',
      jsonb_build_object('deeplink', 'agenda'), 'appt:' || a.id || ':cancel');
    perform public._kick_dispatch();
    return public._appointment_json(a);
  end if;

  if v_uid <> a.business_id then raise exception 'not_allowed' using errcode = 'P0001'; end if;
  if p_status not in ('pending', 'confirmed', 'in_progress', 'completed', 'cancelled', 'no_show') then
    raise exception 'invalid_status' using errcode = 'P0001';
  end if;
  if a.status in ('completed', 'cancelled') and p_status <> a.status then
    raise exception 'already_closed' using errcode = 'P0001';
  end if;
  begin
    update public.appointments
       set status = p_status, cancelled_by = case when p_status = 'cancelled' then 'business' else null end
     where id = p_id returning * into a;
  exception when exclusion_violation then
    raise exception 'slot_taken' using errcode = 'P0001';
  end;
  if p_status = 'completed' then
    perform public._record_visit(a.business_id, a.client_id, a.id, a.service_name);
  elsif p_status = 'cancelled' then
    perform public._notify(a.client_id, 'appointment',
      'Tu cita fue cancelada', coalesce(b.trade_name, 'El negocio') || ' canceló ' || a.service_name || ' del ' || public._fmt_when(a.starts_at, b.timezone, false) || '. Puedes reservar otro horario.',
      'Your appointment was canceled', coalesce(b.trade_name, 'The business') || ' canceled ' || a.service_name || ' on ' || public._fmt_when(a.starts_at, b.timezone, true) || '. You can book another time.',
      jsonb_build_object('deeplink', 'appointments', 'business_id', a.business_id), 'appt:' || a.id || ':cancel');
    perform public._kick_dispatch();
  end if;
  return public._appointment_json(a);
end $$;

-- ---------------------------------------------------------------- Membresías
create or replace function public.assign_membership(p_client_id uuid, p_plan_id uuid, p_starts_on date default null) returns jsonb
language plpgsql security definer set search_path = '' as $$
declare v_uid uuid := public._require_uid(); pl record; b record; v_start date; v_last date; m public.client_memberships;
begin
  if not exists (select 1 from public.business_clients where business_id = v_uid and client_id = p_client_id) then
    raise exception 'not_a_member' using errcode = 'P0001';
  end if;
  select * into pl from public.membership_plans where id = p_plan_id and business_id = v_uid and active;
  if pl.id is null then raise exception 'plan_not_found' using errcode = 'P0001'; end if;
  select * into b from public.business_profiles where user_id = v_uid;
  -- Renovación: empieza el día siguiente a la última membresía vigente.
  select max(ends_on) into v_last from public.client_memberships
   where business_id = v_uid and client_id = p_client_id and status = 'active'
     and ends_on >= (now() at time zone b.timezone)::date;
  v_start := coalesce(p_starts_on, greatest((now() at time zone b.timezone)::date, coalesce(v_last + 1, '-infinity'::date)));
  insert into public.client_memberships (business_id, client_id, plan_id, plan_name, benefits, price_cents,
                                         starts_on, ends_on, visits_included)
  values (v_uid, p_client_id, pl.id, pl.name, pl.benefits, pl.price_cents, v_start, v_start + pl.duration_days - 1, pl.visits_included)
  returning * into m;
  perform public._notify(p_client_id, 'membership',
    'Membresía activa', pl.name || ' en ' || coalesce(b.trade_name, 'tu negocio') || ', vigente hasta el ' || to_char(m.ends_on, 'DD/MM/YYYY') || '.',
    'Membership active', pl.name || ' at ' || coalesce(b.trade_name, 'your business') || ', valid until ' || to_char(m.ends_on, 'Mon DD, YYYY') || '.',
    jsonb_build_object('deeplink', 'membership', 'business_id', v_uid), 'mem:' || m.id || ':new');
  perform public._kick_dispatch();
  return public._membership_json(m);
end $$;

create or replace function public.cancel_membership(p_membership_id uuid) returns void
language plpgsql security definer set search_path = '' as $$
begin
  update public.client_memberships set status = 'cancelled'
   where id = p_membership_id and business_id = public._require_uid();
  if not found then raise exception 'not_found' using errcode = 'P0001'; end if;
end $$;

-- ---------------------------------------------------------------- Dueño: clientes y agenda
create or replace function public.owner_clients(p_query text default null) returns jsonb
language plpgsql stable security definer set search_path = '' as $$
declare v_uid uuid := public._require_uid(); v_q text := nullif(btrim(coalesce(p_query, '')), '');
begin
  return coalesce((
    select jsonb_agg(x.j order by x.name)
      from (select public._display_name(c.client_id) as name, jsonb_build_object(
                     'client_id', c.client_id, 'name', public._display_name(c.client_id), 'email', pr.email,
                     'avatar_url', pr.avatar_url, 'points', c.points, 'joined_at', c.joined_at, 'notes', c.notes,
                     'membership', public._membership_json(public._active_membership(v_uid, c.client_id)),
                     'last_visit_at', (select max(v.visited_at) from public.visits v where v.business_id = v_uid and v.client_id = c.client_id),
                     'upcoming', (select count(*) from public.appointments a where a.business_id = v_uid and a.client_id = c.client_id
                                     and a.status in ('pending', 'confirmed') and a.starts_at > now())) as j
              from public.business_clients c join public.profiles pr on pr.id = c.client_id
             where c.business_id = v_uid
               and (v_q is null or pr.display_name ilike '%' || v_q || '%' or pr.email ilike '%' || v_q || '%')) x),
    '[]'::jsonb);
end $$;

create or replace function public.owner_client_detail(p_client_id uuid) returns jsonb
language plpgsql stable security definer set search_path = '' as $$
declare v_uid uuid := public._require_uid(); c record; pr record;
begin
  select * into c from public.business_clients where business_id = v_uid and client_id = p_client_id;
  if c.client_id is null then raise exception 'not_a_member' using errcode = 'P0001'; end if;
  select * into pr from public.profiles where id = p_client_id;
  return jsonb_build_object(
    'client_id', c.client_id, 'name', public._display_name(c.client_id), 'email', pr.email, 'avatar_url', pr.avatar_url,
    'points', c.points, 'notes', c.notes, 'joined_at', c.joined_at,
    'membership', public._membership_json(public._active_membership(v_uid, p_client_id)),
    'memberships', coalesce((select jsonb_agg(public._membership_json(m) order by m.ends_on desc)
                               from public.client_memberships m where m.business_id = v_uid and m.client_id = p_client_id), '[]'::jsonb),
    'appointments', coalesce((select jsonb_agg(public._appointment_json(a) order by a.starts_at desc)
                                from (select * from public.appointments a where a.business_id = v_uid and a.client_id = p_client_id
                                       order by a.starts_at desc limit 30) a), '[]'::jsonb),
    'visits', coalesce((select jsonb_agg(jsonb_build_object('id', v.id, 'service_name', v.service_name, 'points', v.points,
                                 'visited_at', v.visited_at) order by v.visited_at desc)
                          from (select * from public.visits v where v.business_id = v_uid and v.client_id = p_client_id
                                 order by v.visited_at desc limit 30) v), '[]'::jsonb),
    'ledger', coalesce((select jsonb_agg(jsonb_build_object('delta', l.delta, 'reason', l.reason, 'note', l.note,
                                 'created_at', l.created_at) order by l.created_at desc)
                          from (select * from public.points_ledger l where l.business_id = v_uid and l.client_id = p_client_id
                                 order by l.created_at desc limit 30) l), '[]'::jsonb));
end $$;

create or replace function public.owner_agenda(p_from date, p_to date) returns jsonb
language plpgsql stable security definer set search_path = '' as $$
declare v_uid uuid := public._require_uid(); v_tz text;
begin
  select timezone into v_tz from public.business_profiles where user_id = v_uid;
  return coalesce((
    select jsonb_agg(public._appointment_json(a) order by a.starts_at)
      from public.appointments a
     where a.business_id = v_uid
       and a.starts_at >= (p_from::timestamp at time zone v_tz)
       and a.starts_at <  ((p_to + 1)::timestamp at time zone v_tz)), '[]'::jsonb);
end $$;

-- ---------------------------------------------------------------- Promociones
create or replace function public.send_promotion(p_title text, p_body text) returns jsonb
language plpgsql security definer set search_path = '' as $$
declare v_uid uuid := public._require_uid(); v_id uuid; v_n int := 0; c record; b record;
begin
  if (select count(*) from public.promotions where business_id = v_uid and created_at > now() - interval '1 day') >= 3 then
    raise exception 'promotion_limit' using errcode = 'P0001';
  end if;
  select * into b from public.business_profiles where user_id = v_uid;
  insert into public.promotions (business_id, title, body) values (v_uid, btrim(p_title), btrim(p_body)) returning id into v_id;
  for c in select bc.client_id from public.business_clients bc
            left join public.settings st on st.user_id = bc.client_id
           where bc.business_id = v_uid and not bc.archived and coalesce(st.push_announcements, true) loop
    if public.enqueue_notification(c.client_id, 'promotion',
         left(coalesce(b.trade_name, 'Promoción') || ': ' || btrim(p_title), 80), btrim(p_body),
         jsonb_build_object('deeplink', 'home', 'business_id', v_uid), 'promo:' || v_id, now(), interval '2 days') is not null then
      v_n := v_n + 1;
    end if;
  end loop;
  update public.promotions set recipients = v_n where id = v_id;
  perform public._kick_dispatch();
  return jsonb_build_object('id', v_id, 'recipients', v_n);
end $$;

-- ---------------------------------------------------------------- Recordatorios automáticos
create or replace function public.enqueue_appointment_reminders(p_now timestamptz default now()) returns integer
language plpgsql security definer set search_path = '' as $$
declare a record; v_n int := 0;
begin
  for a in select ap.*, b.timezone, b.trade_name from public.appointments ap
             join public.business_profiles b on b.user_id = ap.business_id
            where ap.status in ('pending', 'confirmed')
              and ap.starts_at > p_now + interval '1 hour' and ap.starts_at <= p_now + interval '24 hours' loop
    if public._notify(a.client_id, 'reminder',
         'Recordatorio de tu cita', a.service_name || ' en ' || coalesce(a.trade_name, 'el negocio') || ', ' || public._fmt_when(a.starts_at, a.timezone, false) || '.',
         'Appointment reminder', a.service_name || ' at ' || coalesce(a.trade_name, 'the business') || ', ' || public._fmt_when(a.starts_at, a.timezone, true) || '.',
         jsonb_build_object('deeplink', 'appointments', 'business_id', a.business_id), 'rem24:' || a.id) is not null then
      v_n := v_n + 1;
    end if;
  end loop;
  for a in select ap.*, b.timezone, b.trade_name from public.appointments ap
             join public.business_profiles b on b.user_id = ap.business_id
            where ap.status in ('pending', 'confirmed')
              and ap.starts_at > p_now and ap.starts_at <= p_now + interval '1 hour' loop
    if public._notify(a.client_id, 'reminder',
         'Tu cita es pronto', a.service_name || ' a las ' || to_char(a.starts_at at time zone a.timezone, 'HH24:MI') || '.',
         'Your appointment is soon', a.service_name || ' at ' || to_char(a.starts_at at time zone a.timezone, 'HH12:MI AM') || '.',
         jsonb_build_object('deeplink', 'appointments', 'business_id', a.business_id), 'rem1:' || a.id) is not null then
      v_n := v_n + 1;
    end if;
  end loop;
  -- Membresías que vencen en 3 días.
  for a in select m.*, b.timezone, b.trade_name from public.client_memberships m
             join public.business_profiles b on b.user_id = m.business_id
            where m.status = 'active' and m.ends_on = (p_now at time zone b.timezone)::date + 3 loop
    if public._notify(a.client_id, 'membership',
         'Tu membresía vence pronto', a.plan_name || ' en ' || coalesce(a.trade_name, 'tu negocio') || ' vence el ' || to_char(a.ends_on, 'DD/MM/YYYY') || '.',
         'Your membership ends soon', a.plan_name || ' at ' || coalesce(a.trade_name, 'your business') || ' ends on ' || to_char(a.ends_on, 'Mon DD, YYYY') || '.',
         jsonb_build_object('deeplink', 'membership', 'business_id', a.business_id), 'memexp:' || a.id) is not null then
      v_n := v_n + 1;
    end if;
  end loop;
  return v_n;
end $$;

create or replace function public.run_notification_jobs()
 returns jsonb language plpgsql security definer set search_path to '' as $function$
declare
  v_summaries integer;
  v_reminders integer;
  v_appts     integer;
  v_pending   integer;
  v_url       text;
  v_called    boolean := false;
begin
  v_summaries := public.enqueue_daily_summaries();
  v_reminders := public.enqueue_subscription_reminders();
  v_appts     := public.enqueue_appointment_reminders();

  delete from public.notifications where created_at < now() - interval '30 days';
  delete from public.push_devices  where last_seen_at < now() - interval '90 days';

  select count(*) into v_pending from public.notifications where status = 'pending' and send_after <= now();
  select a.push_dispatch_url into v_url from public.app_config a where a.id = 1;

  if v_pending > 0 and v_url is not null
     and to_regprocedure('net.http_post(text,jsonb,jsonb,jsonb,integer)') is not null then
    execute 'select net.http_post(url := $1, body := ''{}''::jsonb, timeout_milliseconds := 10000)' using v_url;
    v_called := true;
  end if;

  return jsonb_build_object('summaries', v_summaries, 'reminders', v_reminders, 'appointments', v_appts,
                            'pending', v_pending, 'dispatch_called', v_called);
end $function$;

-- ---------------------------------------------------------------- Permisos
do $$
declare f text;
begin
  foreach f in array array[
    'set_role(text)', 'get_my_role()', 'search_businesses(text)', 'find_business_by_code(text)',
    'join_business(uuid,text)', 'set_business_archived(uuid,boolean)', 'my_businesses()', 'client_home(uuid)',
    'available_slots(uuid,uuid,date,uuid)', 'book_appointment(uuid,uuid,timestamptz,uuid,text)',
    'owner_book(uuid,uuid,timestamptz,uuid,text)', 'record_visit(uuid,text)', 'adjust_points(uuid,integer,text)',
    'set_appointment_status(uuid,text)', 'assign_membership(uuid,uuid,date)', 'cancel_membership(uuid)',
    'owner_clients(text)', 'owner_client_detail(uuid)', 'owner_agenda(date,date)', 'send_promotion(text,text)']
  loop
    execute format('revoke all on function public.%s from public, anon', f);
    execute format('grant execute on function public.%s to authenticated', f);
  end loop;
  foreach f in array array[
    '_is_en(uuid)', '_fmt_when(timestamptz,text,boolean)', '_display_name(uuid)',
    '_notify(uuid,notification_kind,text,text,text,text,jsonb,text,timestamptz)', '_kick_dispatch()',
    '_business_json(uuid)', '_active_membership(uuid,uuid)', '_membership_json(client_memberships)',
    '_appointment_json(appointments)', '_candidate_staff(uuid,uuid,uuid)', '_is_free(uuid,uuid,timestamptz,timestamptz)',
    '_within_hours(uuid,timestamptz,timestamptz)', '_hm(text)', '_day_intervals(jsonb,integer)', '_book(uuid,uuid,uuid,timestamptz,uuid,text,uuid)',
    '_record_visit(uuid,uuid,uuid,text)', 'enqueue_appointment_reminders(timestamptz)', 'gen_join_code()']
  loop
    execute format('revoke all on function public.%s from public, anon, authenticated', f);
  end loop;
end $$;

-- ---------------------------------------------------------------- Sincronización: duración de servicios
do $$
declare d text; n int;
begin
  d := pg_get_functiondef('public.push_changes(jsonb)'::regprocedure);
  if position('duration_minutes' in d) > 0 then return; end if;
  n := (length(d) - length(replace(d, 'kind, description, track_stock, low_stock_threshold, created_at, deleted_at)', ''))) /
       length('kind, description, track_stock, low_stock_threshold, created_at, deleted_at)');
  if n <> 1 then raise exception 'push_changes: columnas no encontradas'; end if;
  d := replace(d, 'kind, description, track_stock, low_stock_threshold, created_at, deleted_at)',
                  'kind, description, track_stock, low_stock_threshold, duration_minutes, created_at, deleted_at)');
  d := replace(d, E'nullif(v_d ->> ''low_stock_threshold'', '''')::integer,\n',
                  E'nullif(v_d ->> ''low_stock_threshold'', '''')::integer,\n          nullif(v_d ->> ''duration_minutes'', '''')::smallint,\n');
  d := replace(d, E'low_stock_threshold = case when v_d ? ''low_stock_threshold'' then excluded.low_stock_threshold else p.low_stock_threshold end,\n',
                  E'low_stock_threshold = case when v_d ? ''low_stock_threshold'' then excluded.low_stock_threshold else p.low_stock_threshold end,\n          duration_minutes    = case when v_d ? ''duration_minutes'' then excluded.duration_minutes else p.duration_minutes end,\n');
  if (length(d) - length(replace(d, 'duration_minutes', ''))) / length('duration_minutes') <> 6 then
    raise exception 'push_changes: reemplazo incompleto';
  end if;
  execute d;
end $$;

-- ---------------------------------------------------------------- Avisos de suscripción sin Google Play
do $$
declare d text;
begin
  d := pg_get_functiondef('public.tg_subscriptions_notify()'::regprocedure);
  d := replace(d, 'Update your payment method on Google Play to keep your access.', 'Update your payment method in Subscription to keep your access.');
  d := replace(d, 'Actualiza tu método de pago en Google Play para no perder el acceso.', 'Actualiza tu método de pago en Suscripción para no perder el acceso.');
  d := replace(d, 'The payment failed. Update your payment method on Google Play to get it back.', 'The payment failed. Update your payment method in Subscription to get it back.');
  d := replace(d, 'No se pudo cobrar. Actualiza tu método de pago en Google Play para recuperarla.', 'No se pudo cobrar. Actualiza tu método de pago en Suscripción para recuperarla.');
  execute d;
end $$;
