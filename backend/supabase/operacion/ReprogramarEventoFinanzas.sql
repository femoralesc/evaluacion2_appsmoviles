-- Reemplaza exclusivamente este UUID por el del evento pendiente revisado.
-- Este archivo es una operación manual, no una migración.
do $$
declare
    id_objetivo uuid := '00000000-0000-0000-0000-000000000000';
    filas integer;
begin
    if id_objetivo = '00000000-0000-0000-0000-000000000000' then
        raise exception 'Debes indicar el UUID del evento de Finanzas que deseas reprogramar.';
    end if;
    update finanzas.eventos_pendientes
    set intentos = 0, proximo_intento_en = now()
    where id_evento = id_objetivo and entregado_en is null;
    get diagnostics filas = row_count;
    if filas <> 1 then
        raise exception 'No se encontró un evento pendiente de Finanzas con ese UUID.';
    end if;
end;
$$;
