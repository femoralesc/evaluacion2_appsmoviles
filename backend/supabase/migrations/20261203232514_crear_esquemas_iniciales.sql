-- Estructura inicial. El acceso de negocio se realiza desde Spring Boot.
-- Los roles agrupan permisos; las credenciales se configurarán por separado.
do $$
declare nombre_rol text;
begin
    foreach nombre_rol in array array['rol_servicio_usuarios', 'rol_servicio_reservas', 'rol_servicio_finanzas'] loop
        if not exists (select 1 from pg_roles where rolname = nombre_rol) then
            execute format('create role %I nologin nosuperuser nocreatedb nocreaterole noreplication nobypassrls', nombre_rol);
        end if;
    end loop;
end;
$$;

create schema usuarios;
create schema reservas;
create schema finanzas;

create table usuarios.perfiles (
    id_usuario uuid primary key,
    nombre_usuario varchar(50) not null unique,
    nombre varchar(120) not null,
    correo_autenticacion varchar(254) not null unique,
    rol varchar(20) not null check (rol in ('VECINO', 'DIRECTIVA', 'TESORERIA')),
    activo boolean not null default true,
    creado_en timestamptz not null default now(),
    constraint nombre_usuario_normalizado check (nombre_usuario ~ '^[a-z0-9][a-z0-9._-]{2,49}$'),
    constraint nombre_perfil_valido check (nombre = btrim(nombre) and char_length(nombre) > 0),
    constraint correo_normalizado check (
        correo_autenticacion = lower(btrim(correo_autenticacion))
        and correo_autenticacion ~ '^[^[:space:]@]+@[^[:space:]@]+\.[^[:space:]@]+$'
    )
);

create table usuarios.eventos_recibidos (
    origen varchar(30) not null check (origen in ('RESERVAS', 'FINANZAS')),
    id_evento uuid not null,
    tipo_evento varchar(40) not null,
    datos jsonb not null check (jsonb_typeof(datos) = 'object'),
    recibido_en timestamptz not null default now(),
    primary key (origen, id_evento),
    constraint tipo_evento_por_origen check (
        (origen = 'RESERVAS' and tipo_evento in ('RESERVA_SOLICITADA', 'RESERVA_EDITADA', 'RESERVA_CANCELADA', 'RESERVA_APROBADA', 'RESERVA_RECHAZADA'))
        or (origen = 'FINANZAS' and tipo_evento in ('PAGO_REGISTRADO', 'MOVIMIENTO_REGISTRADO'))
    )
);

create table usuarios.avisos (
    id uuid primary key default gen_random_uuid(),
    origen varchar(30) not null,
    id_evento uuid not null,
    id_destinatario uuid not null references usuarios.perfiles(id_usuario),
    titulo varchar(120) not null check (char_length(btrim(titulo)) > 0),
    mensaje varchar(1000) not null check (char_length(btrim(mensaje)) > 0),
    creado_en timestamptz not null default now(),
    leido_en timestamptz,
    constraint evento_aviso_existente foreign key (origen, id_evento) references usuarios.eventos_recibidos(origen, id_evento),
    constraint entrega_unica unique (origen, id_evento, id_destinatario),
    constraint fecha_lectura_valida check (leido_en is null or leido_en >= creado_en)
);

create index perfiles_por_rol_activo on usuarios.perfiles(rol) where activo;
create index avisos_por_destinatario_fecha on usuarios.avisos(id_destinatario, creado_en desc, id desc);
create index avisos_no_leidos on usuarios.avisos(id_destinatario) where leido_en is null;

create table reservas.solicitudes (
    id uuid primary key default gen_random_uuid(),
    id_solicitante uuid not null,
    nombre_solicitante varchar(120) not null check (char_length(btrim(nombre_solicitante)) > 0),
    fecha date not null,
    hora time not null check (hora in (time '09:00', time '11:00', time '13:00', time '15:00', time '16:00', time '18:30')),
    motivo varchar(300) not null check (motivo = btrim(motivo) and char_length(motivo) > 0),
    estado varchar(20) not null default 'PENDIENTE' check (estado in ('PENDIENTE', 'APROBADA', 'RECHAZADA', 'CANCELADA')),
    creada_en timestamptz not null default now(),
    version bigint not null default 0 check (version >= 0)
);

-- PostgreSQL resuelve la carrera entre aprobaciones del mismo bloque.
create unique index bloque_aprobado_unico on reservas.solicitudes(fecha, hora) where estado = 'APROBADA';
create index solicitudes_por_solicitante_fecha on reservas.solicitudes(id_solicitante, creada_en desc, id desc);
create index solicitudes_por_fecha_creacion on reservas.solicitudes(creada_en desc, id desc);

create function reservas.validar_transicion_solicitud()
returns trigger language plpgsql security invoker
set search_path = pg_catalog
as $$
begin
    if tg_op = 'INSERT' then
        if new.estado <> 'PENDIENTE' or new.version <> 0 then
            raise exception 'Una solicitud debe comenzar pendiente y con versión cero.' using errcode = '23514';
        end if;
    else
        if old.estado <> 'PENDIENTE' then
            raise exception 'Una solicitud finalizada no se puede modificar.' using errcode = '23514';
        end if;
        if (new.id, new.id_solicitante, new.nombre_solicitante, new.creada_en)
            is distinct from (old.id, old.id_solicitante, old.nombre_solicitante, old.creada_en) then
            raise exception 'La identidad y el solicitante no se pueden cambiar.' using errcode = '23514';
        end if;
        if new.estado <> 'PENDIENTE' and (new.fecha, new.hora, new.motivo) is distinct from (old.fecha, old.hora, old.motivo) then
            raise exception 'Una decisión no puede cambiar los datos de la solicitud.' using errcode = '23514';
        end if;
        new.version := old.version + 1;
    end if;
    -- Se valida al escribir: un CHECK dependiente del día invalidaría datos históricos.
    if (tg_op = 'INSERT' or new.estado in ('PENDIENTE', 'APROBADA'))
        and new.fecha < (current_timestamp at time zone 'America/Santiago')::date then
        raise exception 'La fecha de la reserva no puede estar en el pasado.' using errcode = '23514';
    end if;
    return new;
end;
$$;

create trigger validar_solicitud_antes_de_escribir
before insert or update on reservas.solicitudes
for each row execute function reservas.validar_transicion_solicitud();

create table reservas.eventos_pendientes (
    id_evento uuid primary key default gen_random_uuid(),
    tipo varchar(40) not null check (tipo in ('RESERVA_SOLICITADA', 'RESERVA_EDITADA', 'RESERVA_CANCELADA', 'RESERVA_APROBADA', 'RESERVA_RECHAZADA')),
    datos jsonb not null check (jsonb_typeof(datos) = 'object'),
    creado_en timestamptz not null default now(),
    intentos integer not null default 0 check (intentos >= 0),
    proximo_intento_en timestamptz not null default now(),
    entregado_en timestamptz
);

create index eventos_reservas_por_entregar on reservas.eventos_pendientes(proximo_intento_en, id_evento) where entregado_en is null;

create table finanzas.movimientos (
    id uuid primary key default gen_random_uuid(),
    titulo varchar(120) not null check (titulo = btrim(titulo) and char_length(titulo) > 0),
    categoria varchar(80) not null check (categoria = btrim(categoria) and char_length(categoria) > 0),
    monto_en_pesos bigint not null check (monto_en_pesos > 0),
    fecha date not null default ((now() at time zone 'America/Santiago')::date),
    tipo varchar(10) not null check (tipo in ('INGRESO', 'GASTO')),
    id_reserva uuid,
    id_registrador uuid not null,
    clave_idempotencia uuid not null,
    huella_solicitud varchar(64) not null check (huella_solicitud ~ '^[0-9a-f]{64}$'),
    creado_en timestamptz not null default now(),
    constraint pago_es_ingreso check (id_reserva is null or tipo = 'INGRESO'),
    constraint clave_por_registrador_unica unique (id_registrador, clave_idempotencia)
);

-- Incluso con claves de reintento distintas, una reserva solo recibe un pago.
create unique index pago_por_reserva_unico on finanzas.movimientos(id_reserva) where id_reserva is not null;
create index movimientos_por_fecha on finanzas.movimientos(fecha desc, creado_en desc, id desc);

create table finanzas.eventos_pendientes (
    id_evento uuid primary key default gen_random_uuid(),
    tipo varchar(40) not null check (tipo in ('PAGO_REGISTRADO', 'MOVIMIENTO_REGISTRADO')),
    datos jsonb not null check (jsonb_typeof(datos) = 'object'),
    creado_en timestamptz not null default now(),
    intentos integer not null default 0 check (intentos >= 0),
    proximo_intento_en timestamptz not null default now(),
    entregado_en timestamptz
);

create index eventos_finanzas_por_entregar on finanzas.eventos_pendientes(proximo_intento_en, id_evento) where entregado_en is null;

-- RLS separa servicios; Spring Boot comprobará permisos por persona.
-- No se otorga acceso a las tablas a clientes de la Data API.
do $$
declare
    nombre_esquema text;
    nombre_tabla text;
    nombre_rol text;
begin
    foreach nombre_esquema in array array['usuarios', 'reservas', 'finanzas'] loop
        nombre_rol := 'rol_servicio_' || nombre_esquema;
        execute format('revoke all on schema %I from public, anon, authenticated, service_role', nombre_esquema);
        execute format('grant usage on schema %I to %I', nombre_esquema, nombre_rol);
        execute format('alter default privileges in schema %I revoke all on tables from public, anon, authenticated, service_role', nombre_esquema);
        execute format('alter default privileges in schema %I revoke execute on functions from public, anon, authenticated, service_role', nombre_esquema);
        for nombre_tabla in select tablename from pg_tables where schemaname = nombre_esquema loop
            execute format('alter table %I.%I enable row level security', nombre_esquema, nombre_tabla);
            execute format('revoke all on table %I.%I from public, anon, authenticated, service_role', nombre_esquema, nombre_tabla);
            execute format('grant select, insert on table %I.%I to %I', nombre_esquema, nombre_tabla, nombre_rol);
            execute format('create policy acceso_del_servicio on %I.%I for all to %I using (true) with check (true)', nombre_esquema, nombre_tabla, nombre_rol);
        end loop;
    end loop;
end;
$$;

grant update on usuarios.perfiles, usuarios.avisos to rol_servicio_usuarios;
grant update on reservas.solicitudes, reservas.eventos_pendientes to rol_servicio_reservas;
grant update on finanzas.eventos_pendientes to rol_servicio_finanzas;
-- Movimientos y eventos recibidos son inmutables para los servicios.
revoke all on function reservas.validar_transicion_solicitud() from public, anon, authenticated, service_role;

comment on schema usuarios is 'Perfiles y avisos administrados por el servicio de Usuarios.';
comment on schema reservas is 'Solicitudes y disponibilidad administradas por el servicio de Reservas.';
comment on schema finanzas is 'Movimientos y pagos administrados por el servicio de Finanzas.';
comment on column usuarios.perfiles.id_usuario is 'UUID de Supabase Auth, comprobado al provisionar el perfil.';
comment on column reservas.solicitudes.id_solicitante is 'Referencia externa a Usuarios, validada por API.';
comment on column finanzas.movimientos.id_reserva is 'Referencia externa a Reservas, validada por API antes de registrar un pago.';
comment on column finanzas.movimientos.huella_solicitud is 'SHA-256 del contenido canónico de la solicitud para comprobar reintentos.';
