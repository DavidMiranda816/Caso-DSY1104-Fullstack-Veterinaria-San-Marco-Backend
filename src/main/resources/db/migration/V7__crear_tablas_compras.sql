CREATE TABLE compras (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    usuario_id BIGINT NOT NULL,
    fecha DATETIME(6) NOT NULL,
    estado VARCHAR(20) NOT NULL,
    total DECIMAL(19,2) NOT NULL,
    CONSTRAINT fk_compra_usuario
        FOREIGN KEY (usuario_id) REFERENCES usuarios(id)
);

CREATE TABLE detalles_compra (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    compra_id BIGINT NOT NULL,
    producto_id VARCHAR(64) NOT NULL,
    nombre VARCHAR(200) NOT NULL,
    cantidad INT NOT NULL,
    precio_unitario DECIMAL(19,2) NOT NULL,
    subtotal DECIMAL(19,2) NOT NULL,
    CONSTRAINT fk_detalle_compra
        FOREIGN KEY (compra_id) REFERENCES compras(id),
    CONSTRAINT uq_detalle_producto
        UNIQUE (compra_id, producto_id),
    CONSTRAINT ck_detalle_cantidad
        CHECK (cantidad > 0)
);
