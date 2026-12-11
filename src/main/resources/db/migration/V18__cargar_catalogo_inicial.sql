-- Catalogo inicial de prueba. No modifica registros existentes.
-- Stock de prueba: 20 unidades cuando el JSON no lo define.

INSERT INTO categorias (nombre, descripcion)
SELECT 'Antibióticos', 'Antimicrobianos veterinarios para infecciones'
WHERE NOT EXISTS (SELECT 1 FROM categorias WHERE nombre = 'Antibióticos');


INSERT INTO categorias (nombre, descripcion)
SELECT 'Antiparasitarios', 'Control de parásitos internos y externos'
WHERE NOT EXISTS (SELECT 1 FROM categorias WHERE nombre = 'Antiparasitarios');


INSERT INTO categorias (nombre, descripcion)
SELECT 'Antiinflamatorios', 'Manejo de inflamación y dolor agudo o crónico'
WHERE NOT EXISTS (SELECT 1 FROM categorias WHERE nombre = 'Antiinflamatorios');


INSERT INTO categorias (nombre, descripcion)
SELECT 'Dermatología', 'Shampoos medicados y cuidado dérmico'
WHERE NOT EXISTS (SELECT 1 FROM categorias WHERE nombre = 'Dermatología');


INSERT INTO categorias (nombre, descripcion)
SELECT 'Digestivo', 'Probióticos y protectores gástricos veterinarios'
WHERE NOT EXISTS (SELECT 1 FROM categorias WHERE nombre = 'Digestivo');


INSERT INTO categorias (nombre, descripcion)
SELECT 'Cardíaco', 'Tratamiento cardiovascular especializado'
WHERE NOT EXISTS (SELECT 1 FROM categorias WHERE nombre = 'Cardíaco');


INSERT INTO categorias (nombre, descripcion)
SELECT 'Analgésicos', 'Control del dolor moderado a severo'
WHERE NOT EXISTS (SELECT 1 FROM categorias WHERE nombre = 'Analgésicos');


INSERT INTO categorias (nombre, descripcion)
SELECT 'Vacunas', 'Inmunización preventiva para perros y gatos'
WHERE NOT EXISTS (SELECT 1 FROM categorias WHERE nombre = 'Vacunas');


INSERT INTO categorias (nombre, descripcion)
SELECT 'Suplementos', 'Ácidos grasos y soporte articular'
WHERE NOT EXISTS (SELECT 1 FROM categorias WHERE nombre = 'Suplementos');


INSERT INTO productos (nombre, categoria, descripcion, precio, imagen, stock)
SELECT 'Amoxibay 250mg', 'Antibióticos', 'Amoxicilina • Blíster 10 comp. • Perro / Gato', 4200, 'me001.jpg', 20
WHERE NOT EXISTS (SELECT 1 FROM productos WHERE nombre = 'Amoxibay 250mg' AND categoria = 'Antibióticos');


INSERT INTO productos (nombre, categoria, descripcion, precio, imagen, stock)
SELECT 'Enrox 50mg', 'Antibióticos', 'Enrofloxacino • Blíster 10 comp. • Perro / Gato', 6800, 'me002.jpg', 20
WHERE NOT EXISTS (SELECT 1 FROM productos WHERE nombre = 'Enrox 50mg' AND categoria = 'Antibióticos');


INSERT INTO productos (nombre, categoria, descripcion, precio, imagen, stock)
SELECT 'Metrobay 250mg', 'Antibióticos', 'Metronidazol • Blíster 10 comp. • Perro / Gato', 3900, 'me003.jpg', 20
WHERE NOT EXISTS (SELECT 1 FROM productos WHERE nombre = 'Metrobay 250mg' AND categoria = 'Antibióticos');


INSERT INTO productos (nombre, categoria, descripcion, precio, imagen, stock)
SELECT 'Nexgard', 'Antiparasitarios', 'Afoxolaner • Masticable 1 unid. • Perro', 9500, 'me004.jpg', 20
WHERE NOT EXISTS (SELECT 1 FROM productos WHERE nombre = 'Nexgard' AND categoria = 'Antiparasitarios');


INSERT INTO productos (nombre, categoria, descripcion, precio, imagen, stock)
SELECT 'Bravecto', 'Antiparasitarios', 'Fluralaner • Masticable 1 unid. • Perro', 18900, 'me005.jpg', 20
WHERE NOT EXISTS (SELECT 1 FROM productos WHERE nombre = 'Bravecto' AND categoria = 'Antiparasitarios');


INSERT INTO productos (nombre, categoria, descripcion, precio, imagen, stock)
SELECT 'Revolution Plus', 'Antiparasitarios', 'Selamectina+Sarolaner • Pipeta 1 unid. • Gato', 14500, 'me006.jpg', 20
WHERE NOT EXISTS (SELECT 1 FROM productos WHERE nombre = 'Revolution Plus' AND categoria = 'Antiparasitarios');


INSERT INTO productos (nombre, categoria, descripcion, precio, imagen, stock)
SELECT 'Drontal Plus', 'Antiparasitarios', 'Praziquantel+Pamoato • Comprimido 1 unid. • Perro', 3200, 'me007.jpg', 20
WHERE NOT EXISTS (SELECT 1 FROM productos WHERE nombre = 'Drontal Plus' AND categoria = 'Antiparasitarios');


INSERT INTO productos (nombre, categoria, descripcion, precio, imagen, stock)
SELECT 'Milbemax Gato', 'Antiparasitarios', 'Milbemicina+Praziq. • Comprimido 2 unid. • Gato', 6800, 'me008.jpg', 20
WHERE NOT EXISTS (SELECT 1 FROM productos WHERE nombre = 'Milbemax Gato' AND categoria = 'Antiparasitarios');


INSERT INTO productos (nombre, categoria, descripcion, precio, imagen, stock)
SELECT 'Meloxicam 1mg', 'Antiinflamatorios', 'Meloxicam • Blíster 10 comp. • Perro / Gato', 4500, 'me009.jpg', 20
WHERE NOT EXISTS (SELECT 1 FROM productos WHERE nombre = 'Meloxicam 1mg' AND categoria = 'Antiinflamatorios');


INSERT INTO productos (nombre, categoria, descripcion, precio, imagen, stock)
SELECT 'Carprofen 50mg', 'Antiinflamatorios', 'Carprofeno • Blíster 10 comp. • Perro', 9800, 'me010.jpg', 20
WHERE NOT EXISTS (SELECT 1 FROM productos WHERE nombre = 'Carprofen 50mg' AND categoria = 'Antiinflamatorios');


INSERT INTO productos (nombre, categoria, descripcion, precio, imagen, stock)
SELECT 'Clorhexidina shampoo', 'Dermatología', 'Clorhexidina 2% • Frasco 250ml • Perro / Gato', 8900, 'me011.jpg', 20
WHERE NOT EXISTS (SELECT 1 FROM productos WHERE nombre = 'Clorhexidina shampoo' AND categoria = 'Dermatología');


INSERT INTO productos (nombre, categoria, descripcion, precio, imagen, stock)
SELECT 'Malaseb shampoo', 'Dermatología', 'Miconazol+Clorhex. • Frasco 250ml • Perro / Gato', 12500, 'me012.jpg', 20
WHERE NOT EXISTS (SELECT 1 FROM productos WHERE nombre = 'Malaseb shampoo' AND categoria = 'Dermatología');


INSERT INTO productos (nombre, categoria, descripcion, precio, imagen, stock)
SELECT 'Apoquel 16mg', 'Dermatología', 'Oclacitinib • Blíster 10 comp. • Perro', 22000, 'me013.jpg', 20
WHERE NOT EXISTS (SELECT 1 FROM productos WHERE nombre = 'Apoquel 16mg' AND categoria = 'Dermatología');


INSERT INTO productos (nombre, categoria, descripcion, precio, imagen, stock)
SELECT 'Probifor', 'Digestivo', 'Bacillus clausii • Sobre 5ml x10 • Perro / Gato', 5600, 'me014.jpg', 20
WHERE NOT EXISTS (SELECT 1 FROM productos WHERE nombre = 'Probifor' AND categoria = 'Digestivo');


INSERT INTO productos (nombre, categoria, descripcion, precio, imagen, stock)
SELECT 'Omeprazol 10mg vet', 'Digestivo', 'Omeprazol • Blíster 10 comp. • Perro / Gato', 3800, 'me015.jpg', 20
WHERE NOT EXISTS (SELECT 1 FROM productos WHERE nombre = 'Omeprazol 10mg vet' AND categoria = 'Digestivo');


INSERT INTO productos (nombre, categoria, descripcion, precio, imagen, stock)
SELECT 'Vetmedin 2.5mg', 'Cardíaco', 'Pimobendan • Blíster 10 comp. • Perro', 28000, 'me016.jpg', 20
WHERE NOT EXISTS (SELECT 1 FROM productos WHERE nombre = 'Vetmedin 2.5mg' AND categoria = 'Cardíaco');


INSERT INTO productos (nombre, categoria, descripcion, precio, imagen, stock)
SELECT 'Tramadol 50mg vet', 'Analgésicos', 'Tramadol • Blíster 10 comp. • Perro', 5200, 'me017.jpg', 20
WHERE NOT EXISTS (SELECT 1 FROM productos WHERE nombre = 'Tramadol 50mg vet' AND categoria = 'Analgésicos');


INSERT INTO productos (nombre, categoria, descripcion, precio, imagen, stock)
SELECT 'Nobivac DHPPi', 'Vacunas', 'Vacuna polivalente • Vial 1 dosis • Perro', 8500, 'me018.jpg', 20
WHERE NOT EXISTS (SELECT 1 FROM productos WHERE nombre = 'Nobivac DHPPi' AND categoria = 'Vacunas');


INSERT INTO productos (nombre, categoria, descripcion, precio, imagen, stock)
SELECT 'Nobivac Rabies', 'Vacunas', 'Vacuna antirrábica • Vial 1 dosis • Perro / Gato', 5800, 'me019.jpg', 20
WHERE NOT EXISTS (SELECT 1 FROM productos WHERE nombre = 'Nobivac Rabies' AND categoria = 'Vacunas');


INSERT INTO productos (nombre, categoria, descripcion, precio, imagen, stock)
SELECT 'Felocell CVR', 'Vacunas', 'Vacuna triple felina • Vial 1 dosis • Gato', 7200, 'me020.jpg', 20
WHERE NOT EXISTS (SELECT 1 FROM productos WHERE nombre = 'Felocell CVR' AND categoria = 'Vacunas');


INSERT INTO productos (nombre, categoria, descripcion, precio, imagen, stock)
SELECT 'Omega vet 3-6-9', 'Suplementos', 'Ácidos grasos omega • Frasco 100ml • Perro / Gato', 9900, 'me021.jpg', 20
WHERE NOT EXISTS (SELECT 1 FROM productos WHERE nombre = 'Omega vet 3-6-9' AND categoria = 'Suplementos');


INSERT INTO productos (nombre, categoria, descripcion, precio, imagen, stock)
SELECT 'Condrovet forte', 'Suplementos', 'Condroitín+Glucos. • Blíster 30 comp. • Perro', 14500, 'me022.jpg', 20
WHERE NOT EXISTS (SELECT 1 FROM productos WHERE nombre = 'Condrovet forte' AND categoria = 'Suplementos');
