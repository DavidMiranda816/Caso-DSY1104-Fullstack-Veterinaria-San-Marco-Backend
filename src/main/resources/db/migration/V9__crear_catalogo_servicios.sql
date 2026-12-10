CREATE TABLE categorias_servicio (
    id BIGINT NOT NULL AUTO_INCREMENT,
    nombre VARCHAR(100) NOT NULL,
    CONSTRAINT pk_categorias_servicio PRIMARY KEY (id),
    CONSTRAINT uq_categorias_servicio_nombre UNIQUE (nombre)
);

CREATE TABLE especies_servicio (
    id BIGINT NOT NULL AUTO_INCREMENT,
    nombre VARCHAR(100) NOT NULL,
    CONSTRAINT pk_especies_servicio PRIMARY KEY (id),
    CONSTRAINT uq_especies_servicio_nombre UNIQUE (nombre)
);

CREATE TABLE servicios (
    id BIGINT NOT NULL AUTO_INCREMENT,
    codigo VARCHAR(10) NOT NULL,
    nombre VARCHAR(200) NOT NULL,
    categoria_id BIGINT NOT NULL,
    duracion_minutos INT NOT NULL,
    precio DECIMAL(12,2) NOT NULL,
    observaciones VARCHAR(1000),
    activo BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT pk_servicios PRIMARY KEY (id),
    CONSTRAINT uq_servicios_codigo UNIQUE (codigo),
    CONSTRAINT fk_servicios_categoria FOREIGN KEY (categoria_id) REFERENCES categorias_servicio(id),
    CONSTRAINT ck_servicios_duracion_positiva CHECK (duracion_minutos > 0),
    CONSTRAINT ck_servicios_precio_positivo CHECK (precio > 0)
);

CREATE TABLE servicio_especies (
    servicio_id BIGINT NOT NULL,
    especie_id BIGINT NOT NULL,
    CONSTRAINT pk_servicio_especies PRIMARY KEY (servicio_id, especie_id),
    CONSTRAINT fk_servicio_especies_servicio FOREIGN KEY (servicio_id) REFERENCES servicios(id),
    CONSTRAINT fk_servicio_especies_especie FOREIGN KEY (especie_id) REFERENCES especies_servicio(id)
);

INSERT INTO categorias_servicio (nombre) VALUES
('Consultas'), ('Vacunación'), ('Cirugía'), ('Desparasitación'), ('Exámenes'), ('Otros');

INSERT INTO especies_servicio (nombre) VALUES
('Perro / Gato'), ('Ave / Conejo'), ('Todas'), ('Perro'), ('Gato'), ('Perra'), ('Gata'), ('Perra / Gata');

INSERT INTO servicios (codigo, nombre, categoria_id, duracion_minutos, precio, observaciones)
SELECT 'SV001', 'Consulta general', id, 30, 15000, NULL FROM categorias_servicio WHERE nombre = 'Consultas'
UNION ALL SELECT 'SV002', 'Consulta urgencia', id, 30, 25000, 'Fuera de horario +$10.000' FROM categorias_servicio WHERE nombre = 'Consultas'
UNION ALL SELECT 'SV003', 'Control postoperatorio', id, 20, 10000, NULL FROM categorias_servicio WHERE nombre = 'Consultas'
UNION ALL SELECT 'SV004', 'Consulta ave / conejo', id, 30, 18000, NULL FROM categorias_servicio WHERE nombre = 'Consultas'
UNION ALL SELECT 'SV005', 'Segunda opinión médica', id, 40, 20000, 'Requiere ficha previa' FROM categorias_servicio WHERE nombre = 'Consultas'
UNION ALL SELECT 'VA001', 'Vacuna antirrábica canina', id, 10, 12000, 'Obligatoria por ley' FROM categorias_servicio WHERE nombre = 'Vacunación'
UNION ALL SELECT 'VA002', 'Vacuna sextuple canina', id, 10, 18000, 'Refuerzo anual' FROM categorias_servicio WHERE nombre = 'Vacunación'
UNION ALL SELECT 'VA003', 'Vacuna bivalente felina', id, 10, 15000, 'Refuerzo anual' FROM categorias_servicio WHERE nombre = 'Vacunación'
UNION ALL SELECT 'VA004', 'Vacuna triple felina', id, 10, 17000, 'Refuerzo anual' FROM categorias_servicio WHERE nombre = 'Vacunación'
UNION ALL SELECT 'VA005', 'Vacuna Bordetella canina', id, 10, 14000, 'Tos de las perreras' FROM categorias_servicio WHERE nombre = 'Vacunación'
UNION ALL SELECT 'VA006', 'Vacuna antirrábica felina', id, 10, 12000, NULL FROM categorias_servicio WHERE nombre = 'Vacunación'
UNION ALL SELECT 'CI001', 'Esterilización hembra canina', id, 90, 80000, 'Incluye anestesia y hospitalización 24h' FROM categorias_servicio WHERE nombre = 'Cirugía'
UNION ALL SELECT 'CI002', 'Esterilización macho canino', id, 60, 60000, 'Incluye anestesia' FROM categorias_servicio WHERE nombre = 'Cirugía'
UNION ALL SELECT 'CI003', 'Esterilización hembra felina', id, 60, 65000, 'Incluye anestesia y hospitalización 12h' FROM categorias_servicio WHERE nombre = 'Cirugía'
UNION ALL SELECT 'CI004', 'Esterilización macho felino', id, 45, 50000, 'Incluye anestesia' FROM categorias_servicio WHERE nombre = 'Cirugía'
UNION ALL SELECT 'CI005', 'Extirpación de tumor cutáneo', id, 60, 120000, 'Precio referencial; varía según tamaño' FROM categorias_servicio WHERE nombre = 'Cirugía'
UNION ALL SELECT 'CI006', 'Cesárea de urgencia', id, 120, 180000, NULL FROM categorias_servicio WHERE nombre = 'Cirugía'
UNION ALL SELECT 'DE001', 'Desparasitación interna pequeños (<10 kg)', id, 5, 8000, NULL FROM categorias_servicio WHERE nombre = 'Desparasitación'
UNION ALL SELECT 'DE002', 'Desparasitación interna medianos (10-25 kg)', id, 5, 9500, NULL FROM categorias_servicio WHERE nombre = 'Desparasitación'
UNION ALL SELECT 'DE003', 'Desparasitación interna grandes (>25 kg)', id, 5, 11000, NULL FROM categorias_servicio WHERE nombre = 'Desparasitación'
UNION ALL SELECT 'DE004', 'Desparasitación interna felina', id, 5, 8000, NULL FROM categorias_servicio WHERE nombre = 'Desparasitación'
UNION ALL SELECT 'DE005', 'Antiparasitario externo (pipeta)', id, 5, 7500, 'Incluye aplicación' FROM categorias_servicio WHERE nombre = 'Desparasitación'
UNION ALL SELECT 'EX001', 'Hemograma completo', id, 30, 22000, 'Resultado en 24-48 h' FROM categorias_servicio WHERE nombre = 'Exámenes'
UNION ALL SELECT 'EX002', 'Perfil bioquímico completo', id, 30, 35000, 'Resultado en 24-48 h' FROM categorias_servicio WHERE nombre = 'Exámenes'
UNION ALL SELECT 'EX003', 'Radiografía (1 proyección)', id, 20, 28000, NULL FROM categorias_servicio WHERE nombre = 'Exámenes'
UNION ALL SELECT 'EX004', 'Ecografía abdominal', id, 30, 45000, NULL FROM categorias_servicio WHERE nombre = 'Exámenes'
UNION ALL SELECT 'EX005', 'Test de leishmaniasis', id, 20, 18000, NULL FROM categorias_servicio WHERE nombre = 'Exámenes'
UNION ALL SELECT 'OT001', 'Corte de uñas', id, 15, 5000, NULL FROM categorias_servicio WHERE nombre = 'Otros'
UNION ALL SELECT 'OT002', 'Limpieza dental', id, 45, 55000, 'Requiere anestesia' FROM categorias_servicio WHERE nombre = 'Otros'
UNION ALL SELECT 'OT003', 'Microchip identificación', id, 10, 15000, 'Incluye registro' FROM categorias_servicio WHERE nombre = 'Otros'
UNION ALL SELECT 'OT004', 'Hospitalización (por día)', id, 1440, 30000, 'Incluye monitoreo y alimentación básica' FROM categorias_servicio WHERE nombre = 'Otros';

INSERT INTO servicio_especies (servicio_id, especie_id)
SELECT s.id, e.id FROM servicios s JOIN especies_servicio e ON
    (s.codigo IN ('SV001','SV002','SV003','CI005','EX001','EX002','EX003','EX004','OT001','OT002','OT003','OT004') AND e.nombre = 'Perro / Gato')
 OR (s.codigo IN ('SV004') AND e.nombre = 'Ave / Conejo')
 OR (s.codigo IN ('SV005') AND e.nombre = 'Todas')
 OR (s.codigo IN ('VA001','VA002','DE001','DE002','DE003','EX005') AND e.nombre = 'Perro')
 OR (s.codigo IN ('VA003','VA004','VA006','DE004') AND e.nombre = 'Gato')
 OR (s.codigo IN ('CI001') AND e.nombre = 'Perra')
 OR (s.codigo IN ('CI002') AND e.nombre = 'Perro')
 OR (s.codigo IN ('CI003') AND e.nombre = 'Gata')
 OR (s.codigo IN ('CI004') AND e.nombre = 'Gato')
 OR (s.codigo IN ('CI006') AND e.nombre = 'Perra / Gata')
 OR (s.codigo IN ('VA005') AND e.nombre = 'Perro')
 OR (s.codigo IN ('DE005') AND e.nombre = 'Perro / Gato');
