-- Pruebas de integración sobre un entorno de desarrollo.
-- Los permisos se inspeccionan por catálogo; el conector no permite SET ROLE.
-- Los datos de prueba son temporales: toda la transacción termina en ROLLBACK.
begin;
do $$
declare
    usuario uuid := gen_random_uuid();
    reserva uuid := gen_random_uuid();
    segunda_reserva uuid := gen_random_uuid();
    evento uuid := gen_random_uuid();
    clave uuid := gen_random_uuid();
    fecha_prueba date := (now() at time zone 'America/Santiago')::date + 30;
    total_pruebas integer := 0;
    version_obtenida bigint;
begin
    insert into usuarios.perfiles(id_usuario, nombre_usuario, nombre, correo_autenticacion, rol)
    values (usuario, 'prueba_' || left(replace(usuario::text, '-', ''), 20),
            'Usuario de prueba', usuario::text || '@example.invalid', 'VECINO');
    total_pruebas := total_pruebas + 1;

    begin
        insert into usuarios.perfiles(id_usuario, nombre_usuario, nombre, correo_autenticacion, rol)
        values (gen_random_uuid(), 'PruebaMayuscula', 'Prueba', 'otra@example.invalid', 'VECINO');
        raise exception 'Fallo: se aceptó un nombre de usuario sin normalizar.';
    exception when check_violation then total_pruebas := total_pruebas + 1;
    end;
    begin
        insert into usuarios.perfiles(id_usuario, nombre_usuario, nombre, correo_autenticacion, rol)
        values (gen_random_uuid(), 'prueba_rol', 'Prueba', 'rol@example.invalid', 'ADMINISTRADOR');
        raise exception 'Fallo: se aceptó un rol inexistente.';
    exception when check_violation then total_pruebas := total_pruebas + 1;
    end;

    insert into usuarios.eventos_recibidos(origen, id_evento, tipo_evento, datos)
    values ('RESERVAS', evento, 'RESERVA_SOLICITADA', '{}'::jsonb);
    insert into usuarios.avisos(origen, id_evento, id_destinatario, titulo, mensaje)
    values ('RESERVAS', evento, usuario, 'Prueba', 'Aviso temporal.');
    total_pruebas := total_pruebas + 1;
    begin
        insert into usuarios.avisos(origen, id_evento, id_destinatario, titulo, mensaje)
        values ('RESERVAS', evento, usuario, 'Prueba', 'Aviso repetido.');
        raise exception 'Fallo: se duplicó un aviso del mismo evento.';
    exception when unique_violation then total_pruebas := total_pruebas + 1;
    end;
    if has_schema_privilege('rol_servicio_usuarios', 'reservas', 'USAGE')
        or has_table_privilege('rol_servicio_usuarios', 'reservas.solicitudes', 'SELECT') then
        raise exception 'Fallo: Usuarios tiene permisos sobre Reservas.';
    end if;
    total_pruebas := total_pruebas + 1;

    insert into reservas.solicitudes(id, id_solicitante, nombre_solicitante, fecha, hora, motivo)
    values (reserva, usuario, 'Usuario de prueba', fecha_prueba, '09:00', 'Prueba de reserva'),
           (segunda_reserva, usuario, 'Usuario de prueba', fecha_prueba, '09:00', 'Solicitud alternativa');
    total_pruebas := total_pruebas + 1;
    begin
        insert into reservas.solicitudes(id_solicitante, nombre_solicitante, fecha, hora, motivo)
        values (usuario, 'Prueba', fecha_prueba, '10:00', 'Bloque inválido');
        raise exception 'Fallo: se aceptó un bloque no permitido.';
    exception when check_violation then total_pruebas := total_pruebas + 1;
    end;
    begin
        insert into reservas.solicitudes(id_solicitante, nombre_solicitante, fecha, hora, motivo)
        values (usuario, 'Prueba', fecha_prueba - 31, '09:00', 'Fecha pasada');
        raise exception 'Fallo: se aceptó una fecha pasada.';
    exception when check_violation then total_pruebas := total_pruebas + 1;
    end;

    update reservas.solicitudes set estado = 'APROBADA' where id = reserva;
    select version into version_obtenida from reservas.solicitudes where id = reserva;
    if version_obtenida <> 1 then raise exception 'Fallo: no se incrementó la versión.'; end if;
    total_pruebas := total_pruebas + 1;
    begin
        update reservas.solicitudes set estado = 'APROBADA' where id = segunda_reserva;
        raise exception 'Fallo: se aprobaron dos reservas del mismo bloque.';
    exception when unique_violation then total_pruebas := total_pruebas + 1;
    end;
    begin
        update reservas.solicitudes set estado = 'CANCELADA' where id = reserva;
        raise exception 'Fallo: se modificó una reserva finalizada.';
    exception when check_violation then total_pruebas := total_pruebas + 1;
    end;
    begin
        update reservas.solicitudes set id_solicitante = gen_random_uuid() where id = segunda_reserva;
        raise exception 'Fallo: se cambió el propietario de una solicitud.';
    exception when check_violation then total_pruebas := total_pruebas + 1;
    end;

    insert into finanzas.movimientos(titulo, categoria, monto_en_pesos, tipo, id_reserva, id_registrador, clave_idempotencia, huella_solicitud)
    values ('Pago de prueba', 'Arriendo', 15000, 'INGRESO', reserva, usuario, clave, repeat('a', 64));
    total_pruebas := total_pruebas + 1;
    begin
        insert into finanzas.movimientos(titulo, categoria, monto_en_pesos, tipo, id_registrador, clave_idempotencia, huella_solicitud)
        values ('Importe inválido', 'Prueba', 0, 'INGRESO', usuario, gen_random_uuid(), repeat('b', 64));
        raise exception 'Fallo: se aceptó un importe cero.';
    exception when check_violation then total_pruebas := total_pruebas + 1;
    end;
    begin
        insert into finanzas.movimientos(titulo, categoria, monto_en_pesos, tipo, id_reserva, id_registrador, clave_idempotencia, huella_solicitud)
        values ('Pago repetido', 'Arriendo', 15000, 'INGRESO', reserva, usuario, gen_random_uuid(), repeat('b', 64));
        raise exception 'Fallo: se pagó dos veces la misma reserva.';
    exception when unique_violation then total_pruebas := total_pruebas + 1;
    end;
    begin
        insert into finanzas.movimientos(titulo, categoria, monto_en_pesos, tipo, id_registrador, clave_idempotencia, huella_solicitud)
        values ('Reintento repetido', 'Prueba', 15000, 'INGRESO', usuario, clave, repeat('b', 64));
        raise exception 'Fallo: se reutilizó una clave del mismo registrador.';
    exception when unique_violation then total_pruebas := total_pruebas + 1;
    end;
    begin
        insert into finanzas.movimientos(titulo, categoria, monto_en_pesos, tipo, id_reserva, id_registrador, clave_idempotencia, huella_solicitud)
        values ('Pago como gasto', 'Prueba', 15000, 'GASTO', segunda_reserva, usuario, gen_random_uuid(), repeat('b', 64));
        raise exception 'Fallo: un pago quedó registrado como gasto.';
    exception when check_violation then total_pruebas := total_pruebas + 1;
    end;
    if has_table_privilege('rol_servicio_finanzas', 'finanzas.movimientos', 'UPDATE')
        or has_table_privilege('rol_servicio_finanzas', 'finanzas.movimientos', 'DELETE') then
        raise exception 'Fallo: Finanzas puede alterar movimientos registrados.';
    end if;
    total_pruebas := total_pruebas + 1;
    if has_schema_privilege('rol_servicio_finanzas', 'usuarios', 'USAGE')
        or has_table_privilege('rol_servicio_finanzas', 'usuarios.perfiles', 'SELECT') then
        raise exception 'Fallo: Finanzas tiene permisos sobre perfiles.';
    end if;
    total_pruebas := total_pruebas + 1;

    if has_schema_privilege('anon', 'usuarios', 'USAGE')
        or has_table_privilege('anon', 'usuarios.perfiles', 'SELECT') then
        raise exception 'Fallo: anon tiene permisos sobre perfiles.';
    end if;
    total_pruebas := total_pruebas + 1;
    if has_schema_privilege('authenticated', 'reservas', 'USAGE')
        or has_table_privilege('authenticated', 'reservas.solicitudes', 'SELECT') then
        raise exception 'Fallo: authenticated tiene permisos sobre reservas.';
    end if;
    total_pruebas := total_pruebas + 1;
    if exists (
        select 1 from pg_class c join pg_namespace n on n.oid = c.relnamespace
        where n.nspname in ('usuarios', 'reservas', 'finanzas') and c.relkind = 'r' and not c.relrowsecurity
    ) then raise exception 'Fallo: hay tablas de negocio sin RLS.'; end if;
    total_pruebas := total_pruebas + 1;
    if total_pruebas <> 23 then raise exception 'Cantidad inesperada de comprobaciones: %', total_pruebas; end if;
end;
$$;
rollback;
select '23 comprobaciones correctas; datos de prueba revertidos.' as resultado;
