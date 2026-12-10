ALTER TABLE solicitudes
    ADD COLUMN mascota_id BIGINT NULL,
    ADD COLUMN servicio_id BIGINT NULL,
    ADD COLUMN duracion_reservada_minutos INT NULL,
    ADD COLUMN fecha_hora_fin DATETIME(6) NULL,
    ADD COLUMN precio_historico DECIMAL(12,2) NULL,
    ADD COLUMN servicio_nombre_historico VARCHAR(200) NULL;

ALTER TABLE solicitudes
    ADD CONSTRAINT fk_solicitudes_mascota FOREIGN KEY (mascota_id)
        REFERENCES mascotas (id) ON DELETE RESTRICT,
    ADD CONSTRAINT fk_solicitudes_servicio FOREIGN KEY (servicio_id)
        REFERENCES servicios (id) ON DELETE RESTRICT,
    ADD CONSTRAINT ck_solicitudes_relacion_historica CHECK (
        (mascota_id IS NULL AND servicio_id IS NULL
            AND duracion_reservada_minutos IS NULL AND fecha_hora_fin IS NULL
            AND precio_historico IS NULL AND servicio_nombre_historico IS NULL)
        OR
        (mascota_id IS NOT NULL AND servicio_id IS NOT NULL
            AND duracion_reservada_minutos IS NOT NULL
            AND fecha_hora_fin IS NOT NULL
            AND precio_historico IS NOT NULL
            AND servicio_nombre_historico IS NOT NULL
            AND duracion_reservada_minutos > 0
            AND precio_historico >= 0
            AND fecha_hora_fin > fecha_hora
            AND CHAR_LENGTH(TRIM(servicio_nombre_historico)) > 0)
    );

CREATE INDEX ix_solicitudes_mascota_fecha ON solicitudes (mascota_id, fecha_hora);
CREATE INDEX ix_solicitudes_servicio_fecha ON solicitudes (servicio_id, fecha_hora);
CREATE INDEX ix_solicitudes_estado_fecha ON solicitudes (estado, fecha_hora);
