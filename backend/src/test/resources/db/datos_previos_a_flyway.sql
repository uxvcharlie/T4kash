-- Datos que ya estaban en la base antes de aplicar V2 en adelante.
INSERT INTO usuarios (id_usuario, nombre_usuario, nombre, apellido, correo, password_hash, estado_usuario)
VALUES (801, 'cliente.previo', 'Cliente', 'Previo', 'cliente.previo@example.com', 'hash', 'ACTIVO'),
       (802, 'estudiante.previo', 'Estudiante', 'Previo', 'estudiante.previo@example.com', 'hash', 'ACTIVO');
INSERT INTO usuarios_estudiantes (id_usuario, id_carrera) VALUES (802, 1);
INSERT INTO tareas (id_tarea, titulo, descripcion, presupuesto, id_categoria, id_cliente, tipo_oportunidad)
VALUES (811, 'Con checkout', 'Previa', 100, 1, 801, 'TAREA'),
       (812, 'Sin checkout', 'Previa', 100, 1, 801, 'TAREA'),
       (813, 'Publicada', 'Previa', 250, 1, 801, 'TAREA');
INSERT INTO trabajos_asignados (id_trabajo, id_tarea, id_estudiante, estado_trabajo)
VALUES (821, 811, 802, 'PENDIENTE_PAGO'),
       (822, 812, 802, 'PENDIENTE_PAGO');
INSERT INTO pagos (id_pago, id_trabajo, id_cliente, id_estudiante, monto_estudiante,
                   monto_total_cliente, referencia_comercio, referencia_proveedor)
VALUES (831, 821, 801, 802, 100, 100, 'T4KASH-PREVIO-1', 'token-previo'),
       (832, 822, 801, 802, 100, 100, 'T4KASH-PREVIO-2', NULL);
INSERT INTO postulaciones (id_postulacion, id_tarea, id_estudiante, precio_propuesto, estado_postulacion, numero_intento)
VALUES (841, 813, 802, NULL, 'RECHAZADA', 1),
       (842, 813, 802, NULL, 'PENDIENTE', 2);
