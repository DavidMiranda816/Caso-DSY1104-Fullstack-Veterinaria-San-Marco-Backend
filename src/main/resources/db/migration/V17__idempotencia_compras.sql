ALTER TABLE compras ADD COLUMN clave_solicitud VARCHAR(36);
ALTER TABLE compras ADD CONSTRAINT uk_compra_usuario_clave UNIQUE (usuario_id, clave_solicitud);
