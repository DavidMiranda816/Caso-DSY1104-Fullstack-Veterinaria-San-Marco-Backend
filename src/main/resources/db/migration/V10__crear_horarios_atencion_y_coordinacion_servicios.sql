CREATE TABLE horarios_atencion (
    id BIGINT NOT NULL AUTO_INCREMENT,
    dia_semana TINYINT NOT NULL,
    hora_apertura TIME NULL,
    hora_cierre TIME NULL,
    activo BOOLEAN NOT NULL DEFAULT TRUE,

    CONSTRAINT pk_horarios_atencion PRIMARY KEY (id),
    CONSTRAINT uq_horarios_atencion_dia UNIQUE (dia_semana),
    CONSTRAINT ck_horarios_atencion_dia CHECK (dia_semana BETWEEN 1 AND 7),
    CONSTRAINT ck_horarios_atencion_coherencia CHECK (
        (activo = TRUE AND hora_apertura IS NOT NULL AND hora_cierre IS NOT NULL AND hora_apertura < hora_cierre)
        OR (activo = FALSE AND hora_apertura IS NULL AND hora_cierre IS NULL)
    )
);

INSERT INTO horarios_atencion (dia_semana, hora_apertura, hora_cierre, activo) VALUES
    (1, '09:00:00', '18:00:00', TRUE),
    (2, '09:00:00', '18:00:00', TRUE),
    (3, '09:00:00', '18:00:00', TRUE),
    (4, '09:00:00', '18:00:00', TRUE),
    (5, '09:00:00', '18:00:00', TRUE),
    (6, '09:00:00', '18:00:00', TRUE),
    (7, NULL, NULL, FALSE);

ALTER TABLE servicios
    ADD COLUMN requiere_coordinacion BOOLEAN NOT NULL DEFAULT FALSE;

UPDATE servicios
SET requiere_coordinacion = TRUE
WHERE codigo IN ('SV002', 'CI006', 'OT004', 'CI001', 'CI003');

CREATE INDEX ix_servicios_activo_coordinacion
    ON servicios (activo, requiere_coordinacion);
