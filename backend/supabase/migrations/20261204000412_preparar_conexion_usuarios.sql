-- Identidad de conexión del servicio. Permanece bloqueada hasta asignar
-- una contraseña privada y habilitar LOGIN desde la administración.
do $$
begin
    if not exists (select 1 from pg_roles where rolname = 'conexion_usuarios') then
        create role conexion_usuarios nologin inherit nosuperuser nocreatedb
            nocreaterole noreplication nobypassrls connection limit 3;
    end if;
end;
$$;

grant rol_servicio_usuarios to conexion_usuarios;
grant connect on database postgres to conexion_usuarios;
alter role conexion_usuarios set search_path = usuarios, pg_catalog;
comment on role conexion_usuarios is 'Conexión privada del servicio de Usuarios; la contraseña se configura fuera de Git.';
