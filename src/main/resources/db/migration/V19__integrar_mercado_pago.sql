CREATE TABLE pagos_mercado_pago (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    compra_id BIGINT NOT NULL,
    orden_mp_id VARCHAR(100),
    clave_idempotencia VARCHAR(36) NOT NULL,
    referencia_externa VARCHAR(64) NOT NULL,
    checkout_url VARCHAR(2048),
    solicitud_json TEXT NOT NULL,
    estado VARCHAR(40) NOT NULL DEFAULT 'CREANDO',
    stock_liberado BOOLEAN NOT NULL DEFAULT FALSE,
    fecha_actualizacion DATETIME(6) NOT NULL,

    CONSTRAINT fk_pago_mp_compra
        FOREIGN KEY (compra_id) REFERENCES compras(id),

    CONSTRAINT uk_pago_mp_compra UNIQUE (compra_id),
    CONSTRAINT uk_pago_mp_orden UNIQUE (orden_mp_id),
    CONSTRAINT uk_pago_mp_clave UNIQUE (clave_idempotencia),
    CONSTRAINT uk_pago_mp_referencia UNIQUE (referencia_externa)
);
