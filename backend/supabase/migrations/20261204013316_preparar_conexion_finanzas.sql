-- Finanzas se conecta con una identidad propia y sin credenciales en Git.
do $$
begin
    if not exists (select 1 from pg_roles where rolname = 'conexion_finanzas') then
        create role conexion_finanzas nologin inherit nosuperuser nocreatedb
            nocreaterole noreplication nobypassrls connection limit 3;
    end if;
end;
$$;
grant rol_servicio_finanzas to conexion_finanzas;
grant connect on database postgres to conexion_finanzas;
alter role conexion_finanzas set search_path = finanzas, pg_catalog;
comment on role conexion_finanzas is 'Conexión privada del servicio de Finanzas; contraseña fuera de Git.';
