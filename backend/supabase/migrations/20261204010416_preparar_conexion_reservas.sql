-- La conexión de Reservas se activa de forma privada, fuera de Git.
do $$
begin
    if not exists (select 1 from pg_roles where rolname = 'conexion_reservas') then
        create role conexion_reservas nologin inherit nosuperuser nocreatedb
            nocreaterole noreplication nobypassrls connection limit 3;
    end if;
end;
$$;
grant rol_servicio_reservas to conexion_reservas;
grant connect on database postgres to conexion_reservas;
alter role conexion_reservas set search_path = reservas, pg_catalog;
comment on role conexion_reservas is 'Conexión privada del servicio de Reservas; contraseña fuera de Git.';
