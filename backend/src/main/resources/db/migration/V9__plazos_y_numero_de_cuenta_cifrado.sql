-- Plazos: una entrega sin respuesta se aprueba sola y un trabajo sin pagar se cancela.
-- Se guarda cuando se aviso, porque el plazo nunca vence sin un margen despues del aviso.
ALTER TABLE entregas ADD COLUMN fecha_aviso_aprobacion timestamp;
ALTER TABLE trabajos_asignados ADD COLUMN fecha_aviso_pago timestamp;

CREATE INDEX idx_entregas_enviadas_fecha
    ON entregas (fecha_entrega) WHERE estado_entrega = 'ENVIADA';
CREATE INDEX idx_trabajos_asignados_pendiente_pago_fecha
    ON trabajos_asignados (fecha_inicio) WHERE estado_trabajo = 'PENDIENTE_PAGO';

-- Sin persona: la entrega se aprobo por tiempo.
ALTER TABLE revisiones_entrega ALTER COLUMN id_usuario_revisa DROP NOT NULL;

-- El numero de cuenta se guarda cifrado por el backend, asi que la base ya no puede revisar sus digitos.
ALTER TABLE metodos_cobro_usuario DROP CONSTRAINT ck_metodos_cobro_cuenta_completa;
ALTER TABLE metodos_cobro_usuario ALTER COLUMN numero_cuenta TYPE varchar(120);
ALTER TABLE metodos_cobro_usuario
    ADD CONSTRAINT ck_metodos_cobro_cuenta_completa CHECK (
        numero_cuenta IS NULL
        OR (
            banco IS NOT NULL
            AND tipo_cuenta IS NOT NULL
            AND titular IS NOT NULL
            AND ultimos_cuatro IS NOT NULL
        )
    ),
    -- NOT VALID: los numeros que ya estaban los cifra el backend al arrancar, porque la clave no
    -- esta en la base. Para todo lo que se escriba desde ahora la regla ya vale.
    ADD CONSTRAINT ck_metodos_cobro_numero_cifrado CHECK (numero_cuenta LIKE 'v1.%') NOT VALID;
