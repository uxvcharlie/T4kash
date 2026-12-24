-- De que trata cada notificacion, para que la app abra la pantalla que corresponde.
-- Son anulables: las anteriores a este cambio no lo saben y no navegan a ningun lado.
ALTER TABLE notificaciones
    ADD COLUMN tipo varchar(30),
    ADD COLUMN id_referencia integer;

-- El API pasa a correr en America/Managua. Hasta ahora corria en UTC y guardaba sus
-- fechas en columnas sin zona, asi que las filas existentes quedarian 6 horas en el
-- futuro: codigos y sesiones durarian 6 horas de mas, los bloqueos de inicio de sesion
-- no se levantarian y los mensajes nuevos saldrian antes que los viejos.
--
-- No se tocan los plazos que eligio una persona, que la app siempre mando en hora de
-- Nicaragua. Los de las tareas rapidas si, porque los calcula el servidor.
DO $$
DECLARE
    tabla record;
BEGIN
    FOR tabla IN
        SELECT columna.table_name AS nombre,
               string_agg(
                   format(
                       '%1$I = %1$I AT TIME ZONE ''UTC'' AT TIME ZONE ''America/Managua''',
                       columna.column_name
                   ),
                   ', '
               ) AS cambios
        FROM information_schema.columns columna
        JOIN information_schema.tables base
          ON base.table_schema = columna.table_schema
         AND base.table_name = columna.table_name
        WHERE columna.table_schema = current_schema()
          AND base.table_type = 'BASE TABLE'
          AND columna.data_type = 'timestamp without time zone'
          AND columna.table_name <> 'flyway_schema_history'
          AND (columna.table_name, columna.column_name) NOT IN (
              ('tareas', 'fecha_limite_postulacion'),
              ('tareas', 'fecha_limite'),
              ('trabajos_asignados', 'fecha_entrega_esperada')
          )
        GROUP BY columna.table_name
    LOOP
        EXECUTE format('UPDATE %I SET %s', tabla.nombre, tabla.cambios);
    END LOOP;
END
$$;

UPDATE trabajos_asignados
SET fecha_entrega_esperada = fecha_entrega_esperada AT TIME ZONE 'UTC' AT TIME ZONE 'America/Managua'
FROM tareas
WHERE tareas.id_tarea = trabajos_asignados.id_tarea
  AND tareas.tipo_oportunidad = 'RAPIDA';

UPDATE tareas
SET fecha_limite_postulacion = fecha_limite_postulacion AT TIME ZONE 'UTC' AT TIME ZONE 'America/Managua',
    fecha_limite = fecha_limite AT TIME ZONE 'UTC' AT TIME ZONE 'America/Managua'
WHERE tipo_oportunidad = 'RAPIDA';
