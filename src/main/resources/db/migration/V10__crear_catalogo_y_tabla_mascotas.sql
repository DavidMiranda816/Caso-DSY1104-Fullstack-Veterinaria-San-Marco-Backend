CREATE TABLE especies_mascota (
    id BIGINT NOT NULL AUTO_INCREMENT,
    codigo VARCHAR(30) NOT NULL,

    CONSTRAINT pk_especies_mascota PRIMARY KEY (id),
    CONSTRAINT uq_especies_mascota_codigo UNIQUE (codigo)
) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

INSERT INTO especies_mascota (codigo) VALUES
    ('PERRO'),
    ('GATO'),
    ('AVE'),
    ('CONEJO');

CREATE TABLE mascotas (
    id BIGINT NOT NULL AUTO_INCREMENT,
    propietario_id BIGINT NOT NULL,
    nombre VARCHAR(100) NOT NULL,
    especie_id BIGINT NOT NULL,
    raza VARCHAR(100),
    sexo VARCHAR(20) NOT NULL DEFAULT 'DESCONOCIDO',
    fecha_nacimiento DATE,
    peso_kg DECIMAL(8,2),
    numero_microchip VARCHAR(50),
    activo BOOLEAN NOT NULL DEFAULT TRUE,
    fecha_creacion DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    fecha_actualizacion DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    version BIGINT NOT NULL DEFAULT 0,

    CONSTRAINT pk_mascotas PRIMARY KEY (id),
    CONSTRAINT fk_mascotas_propietario FOREIGN KEY (propietario_id) REFERENCES usuarios (id),
    CONSTRAINT fk_mascotas_especie FOREIGN KEY (especie_id) REFERENCES especies_mascota (id),
    CONSTRAINT uq_mascotas_microchip UNIQUE (numero_microchip),
    CONSTRAINT ck_mascotas_sexo CHECK (sexo IN ('MACHO', 'HEMBRA', 'DESCONOCIDO')),
    CONSTRAINT ck_mascotas_peso_positivo CHECK (peso_kg IS NULL OR peso_kg > 0)
) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

CREATE INDEX ix_mascotas_propietario_activo
    ON mascotas (propietario_id, activo, nombre, id);
CREATE INDEX ix_mascotas_especie
    ON mascotas (especie_id);
