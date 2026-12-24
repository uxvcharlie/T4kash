-- Cuentas, seguridad y notificaciones push.

-- El bloqueo de inicio de sesion busca por correo sin distinguir mayusculas (Hibernate
-- genera upper(correo)) y recorria la tabla completa en cada intento.
CREATE INDEX idx_intentos_login_correo
    ON intentos_login (upper(correo), exitoso, fecha_intento DESC);

-- Para la limpieza periodica, que borra lo vencido por fecha.
CREATE INDEX idx_intentos_login_fecha ON intentos_login (fecha_intento);
CREATE INDEX idx_sesiones_usuario_expiracion ON sesiones_usuario (fecha_expiracion);
CREATE INDEX idx_sesiones_usuario_usuario ON sesiones_usuario (id_usuario);

-- El enlace de la sesion de Didit, para devolver la vigente en lugar de abrir otra.
ALTER TABLE verificaciones_identidad
    ADD COLUMN url_verificacion varchar(1000);

-- Un token de push identifica un telefono. Si quedo repetido, lo conserva la cuenta que
-- inicio sesion de ultima; a partir de ahora la base no deja repetirlo.
UPDATE usuarios
SET fcm_token = NULL
WHERE fcm_token IS NOT NULL
  AND id_usuario NOT IN (
      SELECT DISTINCT ON (usuario.fcm_token) usuario.id_usuario
      FROM usuarios usuario
      LEFT JOIN sesiones_usuario sesion ON sesion.id_usuario = usuario.id_usuario
      WHERE usuario.fcm_token IS NOT NULL
      ORDER BY usuario.fcm_token, sesion.fecha_inicio DESC NULLS LAST, usuario.id_usuario DESC
  );

CREATE UNIQUE INDEX uq_usuarios_fcm_token
    ON usuarios (fcm_token)
    WHERE fcm_token IS NOT NULL;

-- Un solo reporte pendiente por persona reportada, tambien con dos toques seguidos.
CREATE UNIQUE INDEX uq_reportes_usuario_pendiente
    ON reportes (id_usuario_reporta, id_usuario_reportado)
    WHERE tipo_reporte = 'USUARIO' AND estado_reporte = 'PENDIENTE';
