-- Las cuentas existentes conservan rol, actividad e identidad y se consideran aprobadas.
alter table usuarios.perfiles
    add column estado_registro varchar(20) not null default 'APROBADA',
    add column revisado_por uuid references usuarios.perfiles(id_usuario),
    add column revisado_en timestamptz,
    add column motivo_rechazo varchar(300),
    add column version bigint not null default 0;

-- Un alta nueva nunca queda habilitada por omisión.
alter table usuarios.perfiles
    alter column estado_registro set default 'PENDIENTE',
    alter column activo set default false,
    add constraint estado_registro_valido check (estado_registro in ('PENDIENTE', 'APROBADA', 'RECHAZADA')),
    add constraint actividad_requiere_aprobacion check (not activo or estado_registro = 'APROBADA'),
    add constraint registro_solo_vecinos check (estado_registro = 'APROBADA' or rol = 'VECINO'),
    add constraint revision_registro_completa check ((revisado_por is null) = (revisado_en is null)),
    add constraint registro_sin_autorrevision check (revisado_por is null or revisado_por <> id_usuario),
    add constraint datos_revision_validos check (
        (estado_registro = 'PENDIENTE' and revisado_por is null and motivo_rechazo is null)
        or (estado_registro = 'APROBADA' and motivo_rechazo is null)
        or (estado_registro = 'RECHAZADA' and revisado_por is not null
            and motivo_rechazo is not null and char_length(btrim(motivo_rechazo)) > 0)
    ),
    add constraint version_perfil_valida check (version >= 0);

create index perfiles_registros_pendientes on usuarios.perfiles(creado_en, id_usuario)
    where estado_registro = 'PENDIENTE';
create index perfiles_revisado_por on usuarios.perfiles(revisado_por) where revisado_por is not null;

-- Se conservan RLS y los permisos existentes: solo Usuarios opera sobre perfiles.
-- No se modifica Auth, no se habilita signup remoto y no se conceden permisos a Android.
