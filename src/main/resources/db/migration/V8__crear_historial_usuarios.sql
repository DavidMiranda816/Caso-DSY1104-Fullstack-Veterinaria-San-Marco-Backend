ALTER TABLE usuarios
    ADD COLUMN eliminado BIT(1) NOT NULL DEFAULT b'0';

CREATE TABLE historial_usuarios (
    usuario_id BIGINT NOT NULL,
    nombre VARCHAR(100) NOT NULL,
    correo VARCHAR(254) NOT NULL,
    rol VARCHAR(20) NOT NULL,
    fecha_creacion DATETIME(6) NOT NULL,
    fecha_eliminacion DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),

    CONSTRAINT pk_historial_usuarios PRIMARY KEY (usuario_id),
    CONSTRAINT fk_historial_usuarios_usuario FOREIGN KEY (usuario_id)
        REFERENCES usuarios (id)
);
