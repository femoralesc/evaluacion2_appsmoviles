-- Aprovisionamiento de cuentas de evaluación, separado de las migraciones.
-- Ejecutar en una transacción con estos parámetros locales ya definidos:
-- evaluacion.correo_vecino, evaluacion.correo_directiva, evaluacion.correo_tesoreria.
-- No guarda contraseñas ni UUID específicos del entorno en Git.
do $$
declare
    cantidad integer;
begin
    with cuentas(nombre_usuario, correo, rol) as (
        values
            ('vecino', current_setting('evaluacion.correo_vecino', true), 'VECINO'),
            ('directiva', current_setting('evaluacion.correo_directiva', true), 'DIRECTIVA'),
            ('tesoreria', current_setting('evaluacion.correo_tesoreria', true), 'TESORERIA')
    )
    select count(distinct a.id) into cantidad
    from cuentas c join auth.users a on lower(a.email) = lower(c.correo)
    where a.email_confirmed_at is not null;

    if cantidad <> 3 then
        raise exception 'Se requieren tres cuentas distintas de Auth con correo confirmado.';
    end if;

    insert into usuarios.perfiles(id_usuario, nombre_usuario, nombre, correo_autenticacion, rol, activo, estado_registro)
    select a.id, c.nombre_usuario, c.nombre, lower(a.email), c.rol, true, 'APROBADA'
    from (
        values
            ('vecino', current_setting('evaluacion.correo_vecino', true), 'Vecino de evaluación', 'VECINO'),
            ('directiva', current_setting('evaluacion.correo_directiva', true), 'Directiva de evaluación', 'DIRECTIVA'),
            ('tesoreria', current_setting('evaluacion.correo_tesoreria', true), 'Tesorería de evaluación', 'TESORERIA')
    ) c(nombre_usuario, correo, nombre, rol)
    join auth.users a on lower(a.email) = lower(c.correo)
    on conflict (id_usuario) do nothing;

    -- Al repetir no se cambia el rol ni se reactiva silenciosamente un perfil.
    with cuentas(nombre_usuario, correo, rol) as (
        values
            ('vecino', current_setting('evaluacion.correo_vecino', true), 'VECINO'),
            ('directiva', current_setting('evaluacion.correo_directiva', true), 'DIRECTIVA'),
            ('tesoreria', current_setting('evaluacion.correo_tesoreria', true), 'TESORERIA')
    )
    select count(*) into cantidad
    from cuentas c
    join auth.users a on lower(a.email) = lower(c.correo)
    join usuarios.perfiles p on p.id_usuario = a.id
    where p.nombre_usuario = c.nombre_usuario and p.rol = c.rol
        and p.correo_autenticacion = lower(a.email) and p.activo;

    if cantidad <> 3 then
        raise exception 'Hay perfiles existentes que no coinciden; revisar sin sobrescribir permisos.';
    end if;
end;
$$;
