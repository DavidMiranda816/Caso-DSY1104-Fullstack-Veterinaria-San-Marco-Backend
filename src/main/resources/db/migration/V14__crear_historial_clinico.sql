CREATE TABLE atenciones_clinicas (
    id BIGINT NOT NULL AUTO_INCREMENT,
    mascota_id BIGINT NOT NULL,
    solicitud_id BIGINT NULL,
    fecha_atencion DATETIME(6) NOT NULL,
    motivo_consulta VARCHAR(500) NOT NULL,
    diagnostico VARCHAR(4000) NOT NULL,
    tratamiento VARCHAR(4000) NULL,
    proximo_control DATE NULL,
    observaciones VARCHAR(4000) NULL,
    registrado_por_usuario_id BIGINT NOT NULL,
    actualizado_por_usuario_id BIGINT NOT NULL,
    fecha_creacion DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    fecha_actualizacion DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    version BIGINT NOT NULL DEFAULT 0,

    CONSTRAINT pk_atenciones_clinicas PRIMARY KEY (id),
    CONSTRAINT uq_atenciones_clinicas_solicitud UNIQUE (solicitud_id),

    CONSTRAINT fk_atenciones_clinicas_mascota
        FOREIGN KEY (mascota_id) REFERENCES mascotas (id) ON DELETE RESTRICT,
    CONSTRAINT fk_atenciones_clinicas_solicitud
        FOREIGN KEY (solicitud_id) REFERENCES solicitudes (id) ON DELETE RESTRICT,
    CONSTRAINT fk_atenciones_clinicas_registrado_por
        FOREIGN KEY (registrado_por_usuario_id) REFERENCES usuarios (id) ON DELETE RESTRICT,
    CONSTRAINT fk_atenciones_clinicas_actualizado_por
        FOREIGN KEY (actualizado_por_usuario_id) REFERENCES usuarios (id) ON DELETE RESTRICT,

    CONSTRAINT ck_atenciones_clinicas_motivo
        CHECK (CHAR_LENGTH(TRIM(motivo_consulta)) > 0),
    CONSTRAINT ck_atenciones_clinicas_diagnostico
        CHECK (CHAR_LENGTH(TRIM(diagnostico)) > 0),
    CONSTRAINT ck_atenciones_clinicas_proximo_control
        CHECK (proximo_control IS NULL OR proximo_control >= DATE(fecha_atencion))
) ENGINE=InnoDB
  DEFAULT CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

CREATE INDEX ix_atenciones_clinicas_mascota_fecha
    ON atenciones_clinicas (mascota_id, fecha_atencion, id);

CREATE TABLE medicamentos_indicados (
    id BIGINT NOT NULL AUTO_INCREMENT,
    atencion_id BIGINT NOT NULL,
    nombre_historico VARCHAR(200) NOT NULL,
    principio_activo VARCHAR(200) NULL,
    dosis VARCHAR(100) NULL,
    frecuencia VARCHAR(100) NULL,
    via_administracion VARCHAR(100) NULL,
    duracion VARCHAR(100) NULL,
    indicaciones VARCHAR(4000) NULL,
    vigente BOOLEAN NOT NULL DEFAULT TRUE,
    fecha_anulacion DATETIME(6) NULL,
    anulado_por_usuario_id BIGINT NULL,
    motivo_anulacion VARCHAR(500) NULL,
    referencia_original_id BIGINT NULL,
    registrado_por_usuario_id BIGINT NOT NULL,
    actualizado_por_usuario_id BIGINT NOT NULL,
    fecha_creacion DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    fecha_actualizacion DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    version BIGINT NOT NULL DEFAULT 0,

    CONSTRAINT pk_medicamentos_indicados PRIMARY KEY (id),
    CONSTRAINT uq_medicamentos_indicados_referencia UNIQUE (referencia_original_id),
    CONSTRAINT uq_medicamentos_indicados_id_atencion UNIQUE (id, atencion_id),

    CONSTRAINT fk_medicamentos_indicados_atencion
        FOREIGN KEY (atencion_id) REFERENCES atenciones_clinicas (id) ON DELETE RESTRICT,
    CONSTRAINT fk_medicamentos_indicados_anulado_por
        FOREIGN KEY (anulado_por_usuario_id) REFERENCES usuarios (id) ON DELETE RESTRICT,
    CONSTRAINT fk_medicamentos_indicados_registrado_por
        FOREIGN KEY (registrado_por_usuario_id) REFERENCES usuarios (id) ON DELETE RESTRICT,
    CONSTRAINT fk_medicamentos_indicados_actualizado_por
        FOREIGN KEY (actualizado_por_usuario_id) REFERENCES usuarios (id) ON DELETE RESTRICT,
    CONSTRAINT fk_medicamentos_indicados_referencia
        FOREIGN KEY (referencia_original_id, atencion_id)
        REFERENCES medicamentos_indicados (id, atencion_id) ON DELETE RESTRICT,

    CONSTRAINT ck_medicamentos_indicados_nombre
        CHECK (CHAR_LENGTH(TRIM(nombre_historico)) > 0),
    CONSTRAINT ck_medicamentos_indicados_anulacion
        CHECK (
            (
                vigente = TRUE
                AND fecha_anulacion IS NULL
                AND anulado_por_usuario_id IS NULL
                AND motivo_anulacion IS NULL
            )
            OR
            (
                vigente = FALSE
                AND fecha_anulacion IS NOT NULL
                AND anulado_por_usuario_id IS NOT NULL
                AND motivo_anulacion IS NOT NULL
                AND CHAR_LENGTH(TRIM(motivo_anulacion)) > 0
            )
        )
) ENGINE=InnoDB
  DEFAULT CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

CREATE INDEX ix_medicamentos_indicados_atencion_vigencia
    ON medicamentos_indicados (atencion_id, vigente, id);

CREATE TABLE vacunas_administradas (
    id BIGINT NOT NULL AUTO_INCREMENT,
    atencion_id BIGINT NOT NULL,
    nombre_historico VARCHAR(200) NOT NULL,
    codigo_historico VARCHAR(100) NULL,
    fecha_administracion DATE NOT NULL,
    proxima_dosis DATE NULL,
    vencimiento_producto DATE NULL,
    lote VARCHAR(100) NULL,
    dosis VARCHAR(100) NULL,
    observaciones VARCHAR(4000) NULL,
    vigente BOOLEAN NOT NULL DEFAULT TRUE,
    fecha_anulacion DATETIME(6) NULL,
    anulado_por_usuario_id BIGINT NULL,
    motivo_anulacion VARCHAR(500) NULL,
    referencia_original_id BIGINT NULL,
    registrado_por_usuario_id BIGINT NOT NULL,
    actualizado_por_usuario_id BIGINT NOT NULL,
    fecha_creacion DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    fecha_actualizacion DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    version BIGINT NOT NULL DEFAULT 0,

    CONSTRAINT pk_vacunas_administradas PRIMARY KEY (id),
    CONSTRAINT uq_vacunas_administradas_referencia UNIQUE (referencia_original_id),
    CONSTRAINT uq_vacunas_administradas_id_atencion UNIQUE (id, atencion_id),

    CONSTRAINT fk_vacunas_administradas_atencion
        FOREIGN KEY (atencion_id) REFERENCES atenciones_clinicas (id) ON DELETE RESTRICT,
    CONSTRAINT fk_vacunas_administradas_anulado_por
        FOREIGN KEY (anulado_por_usuario_id) REFERENCES usuarios (id) ON DELETE RESTRICT,
    CONSTRAINT fk_vacunas_administradas_registrado_por
        FOREIGN KEY (registrado_por_usuario_id) REFERENCES usuarios (id) ON DELETE RESTRICT,
    CONSTRAINT fk_vacunas_administradas_actualizado_por
        FOREIGN KEY (actualizado_por_usuario_id) REFERENCES usuarios (id) ON DELETE RESTRICT,
    CONSTRAINT fk_vacunas_administradas_referencia
        FOREIGN KEY (referencia_original_id, atencion_id)
        REFERENCES vacunas_administradas (id, atencion_id) ON DELETE RESTRICT,

    CONSTRAINT ck_vacunas_administradas_nombre
        CHECK (CHAR_LENGTH(TRIM(nombre_historico)) > 0),
    CONSTRAINT ck_vacunas_administradas_fechas
        CHECK (proxima_dosis IS NULL OR proxima_dosis >= fecha_administracion),
    CONSTRAINT ck_vacunas_administradas_anulacion
        CHECK (
            (
                vigente = TRUE
                AND fecha_anulacion IS NULL
                AND anulado_por_usuario_id IS NULL
                AND motivo_anulacion IS NULL
            )
            OR
            (
                vigente = FALSE
                AND fecha_anulacion IS NOT NULL
                AND anulado_por_usuario_id IS NOT NULL
                AND motivo_anulacion IS NOT NULL
                AND CHAR_LENGTH(TRIM(motivo_anulacion)) > 0
            )
        )
) ENGINE=InnoDB
  DEFAULT CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

CREATE INDEX ix_vacunas_administradas_atencion_fecha
    ON vacunas_administradas (atencion_id, fecha_administracion, id);

CREATE INDEX ix_vacunas_administradas_atencion_vigencia
    ON vacunas_administradas (atencion_id, vigente, fecha_administracion, id);
