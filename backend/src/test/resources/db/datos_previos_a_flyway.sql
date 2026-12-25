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
-- El servidor corria en UTC: escribia sus fechas en UTC, pero los plazos los manda la app en
-- hora de Nicaragua. La tarea rapida es la excepcion: sus plazos los calcula el servidor.
UPDATE tareas
SET fecha_publicacion = '2026-12-01 18:00', fecha_limite_postulacion = '2026-12-10 20:00', fecha_limite = '2026-12-12 20:00'
WHERE id_tarea = 811;
UPDATE trabajos_asignados
SET fecha_inicio = '2026-12-02 02:00', fecha_entrega_esperada = '2026-12-12 20:00'
WHERE id_trabajo = 821;
INSERT INTO tareas (id_tarea, titulo, descripcion, presupuesto, estado_tarea, id_categoria, id_cliente,
                    tipo_oportunidad, fecha_publicacion, fecha_limite_postulacion, fecha_limite)
VALUES (814, 'Rapida', 'Previa', 100, 'ASIGNADA', 1, 801, 'RAPIDA',
        '2026-12-01 18:00', '2026-12-02 18:00', '2026-12-02 21:00');
INSERT INTO trabajos_asignados (id_trabajo, id_tarea, id_estudiante, fecha_inicio, fecha_entrega_esperada)
VALUES (824, 814, 802, '2026-12-01 19:00', '2026-12-01 22:00');
INSERT INTO sesiones_usuario (id_usuario, token_hash, fecha_inicio, fecha_expiracion)
VALUES (801, 'hash-previo', '2026-12-01 18:00', '2026-12-31 18:00');

-- Una categoria renombrada a mano y un token de push repetido en dos cuentas (la 801 tiene la sesion).
UPDATE categorias_tarea SET nombre_categoria = 'Clases particulares' WHERE id_categoria = 1;
UPDATE usuarios SET fcm_token = 'token-repetido' WHERE id_usuario IN (801, 802);

-- Un metodo de cobro de cuando la tabla no guardaba la cuenta bancaria.
INSERT INTO metodos_cobro_usuario (id_usuario, proveedor, alias_metodo, referencia_tokenizada, predeterminado, estado_metodo)
VALUES (802, 'SANDBOX', 'Billetera', 'previa', true, 'ACTIVO');
