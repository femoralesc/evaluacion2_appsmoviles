-- Evidencia de examen: consultas de solo lectura sobre datos ficticios.

-- perfil
SELECT p.id_usuario, p.nombre_usuario, p.nombre, p.rol,
 p.estado_registro, p.activo, r.nombre AS revisado_por, p.revisado_en, p.version
FROM usuarios.perfiles p
LEFT JOIN usuarios.perfiles r ON r.id_usuario = p.revisado_por
WHERE p.nombre_usuario = 'examen.vecino.202612142309';

-- reserva
SELECT id, id_solicitante, nombre_solicitante, fecha, hora,
 motivo, estado, version, creada_en
FROM reservas.solicitudes WHERE motivo = 'Examen final - Taller vecinal 202612142309';

-- pago
SELECT id, id_reserva, id_registrador, titulo, categoria,
 monto_en_pesos, tipo, fecha, creado_en
FROM finanzas.movimientos WHERE id_reserva = '1550ca9f-696a-4bea-8959-251d3487d6cf';

-- avisos
SELECT a.id, a.titulo, a.mensaje, a.creado_en, a.leido_en
FROM usuarios.avisos a
JOIN usuarios.perfiles p ON p.id_usuario = a.id_destinatario
WHERE p.nombre_usuario = 'examen.vecino.202612142309' ORDER BY a.creado_en;
