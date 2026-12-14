# Veterinaria San Marcos — Backend

Backend del proyecto Veterinaria San Marcos, desarrollado con Spring Boot y MySQL. Permite registrar usuarios, iniciar sesión con JWT y administrar cuentas.

El repositorio conserva instrucciones de despliegue para EC2 con Ubuntu. Para validar EFT en el equipo local, sigue la sección [Ejecución local para EFT](#ejecución-local-para-eft). El [frontend](https://github.com/Charlieisd34d/Veterinaria-San-Marcos-2) se mantiene en un repositorio separado.

## Conexión con el frontend

El frontend y el backend pueden ejecutarse en instancias distintas. En el repositorio del frontend, configura Axios con una URL que el navegador pueda alcanzar:

```dotenv
VITE_API_URL=http://<IP_O_DOMINIO_DEL_BACKEND>:8080/api
```

No uses `localhost` en `VITE_API_URL` cuando el navegador abre el frontend desde otra máquina: `localhost` apuntaría a la máquina del usuario. La API escucha en el puerto `8080`.

El backend permite por defecto solicitudes desde `http://localhost:5173`. Para conectarlo desde otra dirección, configura `CORS_ALLOWED_ORIGINS` con el origen exacto del frontend, incluyendo esquema y puerto cuando corresponda, pero sin `/api` ni otras rutas. Para permitir más de uno, sepáralos por comas. También asegúrate de que las reglas de red de las instancias permitan que el navegador llegue al puerto `8080` del backend.

La API permite `GET`, `POST`, `PUT`, `PATCH`, `DELETE` y `OPTIONS`, y las cabeceras `Authorization` y `Content-Type`.

Esta API implementa autenticación (`/api/v1/auth`), administración de usuarios (`/api/v1/usuarios`) y CRUD de productos y categorías (`/api/v1/productos`, `/api/v1/categorias`). Las solicitudes de citas tienen su contrato en la sección [Solicitudes de citas](#solicitudes-de-citas).

## Solicitudes de citas

Las citas se guardan en `solicitudes`, creada en [V6](src/main/resources/db/migration/V6__crear_tabla_solicitudes.sql) y ampliada en [V12](src/main/resources/db/migration/V12__relacionar_solicitudes_con_mascotas_y_servicios.sql). Las compras conservan su contrato independiente. El cliente y el estado inicial `PENDIENTE` se determinan en el servidor. Para reservar, se envían los identificadores de una mascota propia activa y un servicio activo compatible, junto con el motivo y una fecha/hora futura.

| Método | Ruta | Acceso | Éxito |
| --- | --- | --- | --- |
| POST | `/api/v1/solicitudes` | CLIENTE | 201 |
| GET | `/api/v1/solicitudes` y `/api/v1/solicitudes/{id}` | CLIENTE: propias; RECEPCIONISTA y ADMIN: todas | 200 |
| PATCH | `/api/v1/solicitudes/{id}/estado` | RECEPCIONISTA y ADMIN | 200 |
| DELETE | `/api/v1/solicitudes/{id}` | ADMIN; cancelación lógica, conserva la fila | 204 |

```json
{
  "mascotaId": 10,
  "servicioId": 1,
  "fechaHora": "2099-11-23T10:30",
  "motivo": "Control anual"
}
```

Consulta un horario real antes de enviar ese formato de ejemplo. Las fechas de la agenda se interpretan en `America/Santiago`. El servidor calcula el fin según la duración del servicio y conserva su nombre, precio y duración como datos históricos. El comprobante usa esos datos. Las solicitudes anteriores a V12 pueden tener origen `HISTORICA` y conservar el nombre de la mascota sin una relación nueva.

| Estado actual | Destinos permitidos |
| --- | --- |
| PENDIENTE | CONFIRMADA, REPROGRAMADA, CANCELADA |
| CONFIRMADA | REPROGRAMADA, COMPLETADA, CANCELADA |
| REPROGRAMADA | CONFIRMADA, CANCELADA |
| COMPLETADA | Ninguno |
| CANCELADA | Ninguno |

Para reprogramar se envía `{"estado":"REPROGRAMADA","fechaHora":"2099-12-10T11:45"}`. `fechaHora` corresponde solo a reprogramación. Cancelar conserva el comprobante y libera el horario. Repetir la cancelación sobre una cita ya cancelada conserva el estado; completar exige una cita confirmada.

`GET /api/v1/servicios/{id}/disponibilidad?fecha=AAAA-MM-DD` calcula inicios en intervalos de 15 minutos según la duración y los horarios de atención. La disponibilidad puede cambiar entre la consulta y el envío. Crear o reprogramar vuelve a comprobar solapamientos bajo el bloqueo de agenda de V13. `@Version` controla escrituras concurrentes de la entidad; el cliente no envía una versión de la cita.

Las respuestas incluyen `400` para entradas inválidas, `401` para una sesión inválida o ausente, `403` para rol sin permiso, `404` para una solicitud inexistente o ajena al cliente y `409` para conflictos de agenda o de estado. Los errores de negocio incluyen un campo `mensaje`.

## Tecnologías

- Java 21 y Spring Boot 4.1.2
- Spring Web MVC, Spring Data JPA y MySQL 8.4
- Spring Security, BCrypt y JWT Bearer
- Flyway para las migraciones
- Jakarta Validation y Lombok
- Swagger / OpenAPI
- Maven 3.9+

## Funcionalidades

Se comprobó con Postman el registro y el inicio de sesión; los datos guardados se revisaron en MySQL Workbench. Las contraseñas se almacenan con hash BCrypt y las credenciales incorrectas devuelven un mensaje genérico.

El registro público asigna siempre el rol `CLIENTE`. El catálogo general de productos es público; las categorías requieren una sesión vigente. Crear, modificar y eliminar productos y categorías requiere `ADMIN`. La consulta de productos con stock crítico también está reservada a `ADMIN`.

## Endpoints

| Método | Ruta | Función | Acceso |
| --- | --- | --- | --- |
| POST | `/api/v1/auth/registro` | Registrar usuario | Público |
| POST | `/api/v1/auth/login` | Iniciar sesión y obtener JWT | Público |
| GET | `/api/v1/auth/me` | Revalidar la sesión y consultar el usuario actual | Cualquier usuario autenticado |
| POST | `/api/v1/auth/admin/registro` | Registrar administrador | ADMIN |
| POST | `/api/v1/usuarios` | Crear una cuenta de Kaiju con nombre, correo, contraseña y rol | ADMIN |
| GET | `/api/v1/usuarios` | Listar usuarios | ADMIN |
| GET | `/api/v1/usuarios/{id}` | Consultar usuario para ficha y edición | ADMIN |
| PUT | `/api/v1/usuarios/{id}` | Modificar nombre, correo y opcionalmente rol | ADMIN |
| DELETE | `/api/v1/usuarios/{id}` | Archivar y anonimizar la cuenta; conserva sus compras y solicitudes | ADMIN |
| PATCH | `/api/v1/usuarios/{id}/desactivar` | Desactivar una cuenta | ADMIN |
| GET | `/api/v1/productos` | Listar productos del catálogo | Público |
| GET | `/api/v1/productos/{id}` | Consultar producto | Público |
| GET | `/api/v1/productos/criticos` | Listar productos con stock ≤ 15, ordenados por stock ascendente | ADMIN |
| GET | `/api/v1/reportes` | Indicadores administrativos de solicitudes, compras e inventario; fechas opcionales `desde` y `hasta` (`yyyy-MM-dd`) | ADMIN |
| POST | `/api/v1/productos` | Crear producto | ADMIN |
| PUT | `/api/v1/productos/{id}` | Actualizar producto | ADMIN |
| DELETE | `/api/v1/productos/{id}` | Eliminar producto | ADMIN |
| GET | `/api/v1/categorias` | Listar categorías | Usuario autenticado |
| GET | `/api/v1/categorias/{id}` | Consultar categoría | Usuario autenticado |
| POST | `/api/v1/categorias` | Crear categoría | ADMIN |
| PUT | `/api/v1/categorias/{id}` | Actualizar categoría | ADMIN |
| DELETE | `/api/v1/categorias/{id}` | Eliminar categoría | ADMIN |

Los cuerpos coinciden con los formularios administrativos del frontend: un producto recibe `nombre`, `categoria`, `precio` y `stock`; `descripcion` e `imagen` son opcionales para la ficha pública. `categoria` es el nombre en texto que usa actualmente el formulario, no un ID. Una categoría recibe `nombre` y `descripcion`. Las respuestas agregan el `id` numérico generado por el backend.

Las rutas protegidas reciben el token en la cabecera `Authorization`:

```http
Authorization: Bearer <token>
```

### Matriz de permisos

| Operación | Acceso |
| --- | --- |
| `POST /api/v1/auth/registro` | Público; el servidor asigna `CLIENTE` |
| `POST /api/v1/auth/login` | Público |
| `GET /api/v1/auth/me` | Cualquier usuario autenticado y activo |
| `POST /api/v1/auth/admin/registro` | `ADMIN` |
| `POST /api/v1/usuarios`, `GET /api/v1/usuarios`, `GET /api/v1/usuarios/{id}` | `ADMIN` |
| `DELETE /api/v1/usuarios/{id}` | `ADMIN`; archiva el perfil y anonimiza la cuenta sin borrar su historial |
| `PUT /api/v1/usuarios/{id}`, `PATCH /api/v1/usuarios/{id}/desactivar` | `ADMIN` |
| `PUT /api/v1/usuarios/{id}` con `rol` | `ADMIN`; acepta `ADMIN`, `VENDEDOR`, `ENCARGADO`, `CLIENTE` y `RECEPCIONISTA`. Si se omite, conserva el rol. |
| `GET /api/v1/productos/criticos` | `ADMIN`; productos con stock ≤ 15, del menor al mayor |
| `GET /api/v1/reportes` | `ADMIN`; indicadores del backend, con filtro opcional de fechas |
| `GET /api/v1/productos`, `GET /api/v1/productos/{id}` | Público |
| `GET /api/v1/categorias/**` | Cualquier usuario autenticado y activo |
| `POST`, `PUT`, `DELETE` en `/api/v1/productos/**` y `/api/v1/categorias/**` | `ADMIN` |
| `POST /api/v1/solicitudes` | CLIENTE; crea una cita para sí mismo |
| `GET /api/v1/solicitudes`, `GET /api/v1/solicitudes/{id}` | CLIENTE: solo propias; RECEPCIONISTA y ADMIN: todas |
| `PATCH /api/v1/solicitudes/{id}/estado` | RECEPCIONISTA y ADMIN; sujetos a las transiciones permitidas |
| `DELETE /api/v1/solicitudes/{id}` | ADMIN; cancelación lógica |
| Historial clínico y avisos | CLIENTE sobre sus propios registros; RECEPCIONISTA y ADMIN. Escritura clínica solo para el personal. |
| Rutas no declaradas en la configuración de seguridad | Denegadas por defecto |

El reporte administrativo `GET /api/v1/reportes` devuelve las solicitudes del backend separadas por estado, compras persistidas (cantidad, monto declarado, compras agrupadas en una lista `porEstado` con `estado` y `cantidad`, y hasta cinco productos más comprados) e inventario actual (productos, unidades, categorías, ítems críticos y valorización referencial por precio de catálogo). `desde` y `hasta` son filtros opcionales inclusivos (`yyyy-MM-dd`): las solicitudes se filtran por fecha de creación y las compras por fecha de compra. El inventario representa el estado actual y no se filtra por período. Los pedidos antiguos que solo existen en `localStorage` del frontend no se incluyen. Las compras nuevas calculan sus precios en el servidor; el estado del pedido no equivale a un pago confirmado.

### Roles y diferencias con el frontend

| Rol | Contrato |
| --- | --- |
| `ADMIN` | Gestiona usuarios, asigna roles y administra productos y categorías. |
| `RECEPCIONISTA` | Identificador backend para Recepcionista/Operador. Gestiona estados de citas y atenciones clínicas; carece de acceso a la administración de usuarios y a la escritura del catálogo. |
| `CLIENTE` | Identificador canónico del dueño/cliente. Crea citas y consulta sus propias solicitudes, mascotas e historial clínico. |
| `VENDEDOR`, `ENCARGADO` | Perfiles de Kaiju asignables por un administrador. Pueden consultar su sesión y acceder a las rutas públicas y a las que solo requieren autenticación. |

La autorización usa el estado y rol actuales de la cuenta en la base de datos, no los roles incluidos en un JWT anterior. Por eso una cuenta desactivada recibe `401` y un cambio de rol tiene efecto inmediato en las rutas protegidas. El registro público siempre crea `CLIENTE`; el endpoint administrativo crea `ADMIN`.

El frontend separado incluye flujos para CLIENTE, RECEPCIONISTA y ADMIN. La consulta pública de servicios se mantiene disponible y el servidor valida permisos y propiedad en las operaciones protegidas.

Swagger UI y OpenAPI son públicos. La matriz distingue las rutas públicas de registro, inicio de sesión y consulta de catálogos de las operaciones que requieren autenticación y permisos.

El registro público no requiere autenticación. Si Postman conserva un token inválido o vencido, quita la autorización de esa solicitud (**No Auth**).

## Cliente móvil Kaiju Inventory

[Kaiju Inventory](https://github.com/DavidMiranda816/Caso_DSY1105_Aplicaciones_Moviles_KAIJU) usa esta misma API. Enviando el JWT de un administrador a `POST /api/v1/usuarios`, puede crear cuentas con `rol` igual a `ADMIN`, `VENDEDOR` o `ENCARGADO`. Ambas aplicaciones pueden usar `DELETE /api/v1/usuarios/{id}` para archivar el perfil original, anonimizar la cuenta y conservar compras y solicitudes; `PATCH /api/v1/usuarios/{id}/desactivar` sigue disponible para conservar el perfil y bloquear el acceso. La migración V2 habilita los dos últimos roles. El registro público de Veterinaria sigue asignando `CLIENTE`.

Kaiju usa `PUT /api/v1/usuarios/{id}` para editar nombre, correo y, opcionalmente, rol. Usa `PATCH /api/v1/usuarios/{id}/desactivar` para dar de baja la cuenta. La cuenta desactivada pierde el acceso y `GET /api/v1/usuarios` sigue devolviéndola con `activo: false` para que el cliente pueda filtrar el listado. El borrado con `DELETE` archiva el perfil y anonimiza la cuenta, pero conserva las compras y solicitudes vinculadas.

## Primer administrador

El primer administrador se habilita manualmente para evitar que el registro público permita asignar privilegios. Primero registra una cuenta de confianza mediante `POST /api/v1/auth/registro`. Un operador autorizado con acceso a la base de datos debe asignarle el rol:

```sql
UPDATE usuarios SET rol = 'ADMIN' WHERE correo = 'correo-de-confianza';
```

Luego inicia sesión nuevamente con esa cuenta para obtener un token que incluya el rol `ADMIN`. Los administradores existentes pueden crear otros con `POST /api/v1/auth/admin/registro` o asignar roles canónicos al editar una cuenta.

## Configuración y ejecución

Se necesita Java 21, Maven 3.9+ y una base MySQL llamada `veterinaria`, con un usuario que tenga permisos para crear tablas y gestionar sus datos. La aplicación usa MySQL en `127.0.0.1:3306` y la API escucha en el puerto `8080`. Para una base de datos en otra instancia, define `DB_URL` como `jdbc:mysql://<IP_O_DOMINIO_MYSQL>:3306/veterinaria` y permite el acceso de red desde el backend.

Crear un archivo `.env` en la raíz del proyecto:

```dotenv
DB_USERNAME=veterinaria_app
DB_PASSWORD='CONTRASENA_MYSQL'
JWT_SECRET='CLAVE_BASE64'
```

Para generar la clave JWT Base64 (de al menos 32 bytes una vez decodificada):

```bash
openssl rand -base64 32
```

Copiar el resultado en `JWT_SECRET`. El archivo `.env` está excluido del repositorio.

Desde la raíz del proyecto, ejecutar en Bash:

```bash
set -a
source .env
set +a
mvn spring-boot:run
```

En Windows también se puede iniciar con `mvn spring-boot:run`, configurando previamente las variables de entorno. Flyway aplica las migraciones V1–V19 y JPA valida la estructura al iniciar. V1–V8 cubren las tablas y cambios previos, incluidas las solicitudes, y V9–V14 agregan catálogo de servicios, agenda e historial clínico.

### Swagger y OpenAPI en vivo

Con el backend en ejecución, la documentación interactiva está en `http://localhost:8080/swagger-ui/index.html` y la especificación OpenAPI JSON en `http://localhost:8080/v3/api-docs`. Swagger UI muestra los contratos, DTO, validaciones, permisos y respuestas documentadas por los controladores. Para probar rutas protegidas, selecciona **Authorize** e ingresa el JWT (sin anteponer `Bearer`); la interfaz agregará el esquema automáticamente. Para acceder desde el PC mientras se ejecuta en EC2, se puede reenviar el puerto `8080` mediante VS Code Remote SSH.

## Documentación y pruebas

Las pruebas manuales realizadas con Postman cubrieron el registro y el inicio de sesión; los datos guardados se revisaron en MySQL Workbench. La integración con el frontend se mantiene en el repositorio separado.

## Alcance EFT de la API

| Función | Rutas bajo `/api/v1` | Permisos |
| --- | --- | --- |
| Catálogo de servicios | `GET /servicios` y `GET /servicios/{id}`; altas y cambios mediante `POST /servicios`, `PUT /servicios/{id}` y `DELETE /servicios/{id}` | Lectura pública de servicios activos; escritura ADMIN |
| Disponibilidad | `GET /servicios/{id}/disponibilidad?fecha=AAAA-MM-DD` | CLIENTE, RECEPCIONISTA y ADMIN; `409` si requiere coordinación |
| Mascotas | `GET /mascotas`, `GET /mascotas/{id}`, `GET /mascotas/especies`, `POST /mascotas`, `PUT /mascotas/{id}` y `PATCH /mascotas/{id}/desactivar` | CLIENTE sobre sus mascotas; personal según operación. La desactivación corresponde a CLIENTE o ADMIN |
| Historial clínico | `GET /mascotas/{id}/historial`, `GET /mascotas/{id}/vacunas` y `GET /atenciones/{id}` | CLIENTE sobre sus mascotas; RECEPCIONISTA y ADMIN |
| Atención clínica | `POST /mascotas/{id}/atenciones` y `PUT /atenciones/{id}` | RECEPCIONISTA y ADMIN |
| Medicamentos y vacunas | `POST /atenciones/{id}/medicamentos` y `POST /atenciones/{id}/vacunas`; para cada línea, `PATCH …/{lineaId}/anular` y `POST …/{lineaId}/correcciones` | RECEPCIONISTA y ADMIN |
| Avisos | `GET /vacunas/avisos` | CLIENTE sobre sus mascotas activas; RECEPCIONISTA y ADMIN para pacientes activos |

La atención admite registro directo o vínculo con una cita completada de la misma mascota. Incluye diagnóstico, tratamiento y próximo control cuando corresponda. La corrección de medicamentos o vacunas conserva el original anulado y crea un reemplazo vinculado. La anulación conserva el motivo y el registro; las operaciones de corrección y anulación controlan versión. Los avisos utilizan la próxima dosis registrada y excluyen vacunas anuladas. Recepción carece de permisos de administración de usuarios.

Contacto, mapa y blogs son funciones del frontend. El formulario de contacto conserva el mensaje en el almacenamiento local del navegador y no envía correos. La API clínica es independiente de las fichas de clientes y pedidos históricos descritos en el frontend.

## Migraciones EFT

| Versión | Cambio |
| --- | --- |
| [V9](src/main/resources/db/migration/V9__crear_catalogo_servicios.sql) | Crea el catálogo de 31 servicios, categorías y especies, con sus relaciones. |
| [V10](src/main/resources/db/migration/V10__crear_catalogo_y_tabla_mascotas.sql) | Crea las mascotas, sus especies y la relación con el propietario. |
| [V11](src/main/resources/db/migration/V11__crear_horarios_atencion_y_coordinacion_servicios.sql) | Configura horarios de atención y marca los servicios que requieren coordinación. |
| [V12](src/main/resources/db/migration/V12__relacionar_solicitudes_con_mascotas_y_servicios.sql) | Relaciona citas con mascotas y servicios y conserva la información histórica de la reserva. |
| [V13](src/main/resources/db/migration/V13__crear_bloqueo_agenda.sql) | Crea `agenda_bloqueo` con la fila `id=1` para coordinar transacciones de agenda. |
| [V14](src/main/resources/db/migration/V14__crear_historial_clinico.sql) | Crea las tres tablas clínicas y protege la trazabilidad mediante claves foráneas, incluidas las referencias compuestas. |

En MySQL 8.4.7 se validaron la instalación V1–V14 desde cero y, en una instancia aislada, la actualización V13 → V14. En la actualización se conservaron los checksums de V1–V13 y los datos de las 15 tablas previas mediante comparación de `mysqldump`. Las dos rutas superaron Hibernate `validate` y el arranque. Para evolucionar el esquema, reserva la siguiente versión libre tras coordinar ambas ramas y conserva los archivos ya aplicados.

## Ejecución local para EFT

Para una base local ya migrada, usa Java 21, Maven 3.9+ y MySQL 8.4 con el esquema `solicitudes_api_test` en `127.0.0.1:3307`. Desde la raíz del backend, en una sesión PowerShell dedicada con Java y Maven en `PATH`:

```powershell
$env:DB_URL = 'jdbc:mysql://127.0.0.1:3307/solicitudes_api_test?allowPublicKeyRetrieval=true&useSSL=false'
$env:DB_USERNAME = 'solicitudes_test'
$env:CORS_ALLOWED_ORIGINS = 'http://127.0.0.1:5173'
$env:SERVER_ADDRESS = '127.0.0.1'
$env:SERVER_PORT = '8080'
$env:SPRING_FLYWAY_ENABLED = 'false'
$env:SPRING_JPA_HIBERNATE_DDL_AUTO = 'validate'
$mysqlPassword = Read-Host 'Contraseña MySQL local' -AsSecureString
$env:DB_PASSWORD = [System.Net.NetworkCredential]::new('', $mysqlPassword).Password
$jwtBytes = New-Object byte[] 32
$rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
$rng.GetBytes($jwtBytes)
$rng.Dispose()
$env:JWT_SECRET = [Convert]::ToBase64String($jwtBytes)

try {
    mvn -o spring-boot:run
} finally {
    Remove-Item Env:DB_PASSWORD, Env:JWT_SECRET
    $mysqlPassword.Dispose()
}
```

Para aprovisionar por primera vez una base de pruebas vacía, ejecuta Flyway V1–V14 con una cuenta de migraciones limitada a esa base y `SPRING_FLYWAY_ENABLED=true`. Cambia a la cuenta de ejecución después del aprovisionamiento. Las dependencias deben estar en la caché de Maven para el modo `-o`. Los secretos se entregan al proceso y el JWT obtenido antes de un reinicio con otra clave deja de ser válido. Swagger UI está en `http://127.0.0.1:8080/swagger-ui/index.html` y OpenAPI en `/v3/api-docs`.

## Pruebas EFT

Las pruebas unitarias y HTTP comprueban lógica y autorización con dependencias simuladas. Las de metadatos comprueban mapeos Hibernate sin JDBC. Las suites reales se activan individualmente por propiedad de JVM:

| Suite | Propiedad |
| --- | --- |
| `SolicitudPersistenciaIntegrationTest` | `solicitudes.integration.enabled=true` |
| `SolicitudConcurrenciaIntegrationTest` | `solicitudes.concurrency.integration.enabled=true` |
| `HistorialClinicoPersistenciaIntegrationTest` | `historial.clinico.integration.enabled=true` |

`LocalMySqlIntegrationSafety` fija `127.0.0.1:3307/solicitudes_api_test`, el usuario `solicitudes_test`, Hibernate `validate` y Flyway deshabilitado. Utiliza una base dedicada con V1–V14 y permisos SELECT, INSERT, UPDATE y DELETE acotados a esa base. Tras ingresar la contraseña de forma oculta y exponerla únicamente como `SOLICITUDES_TEST_DB_PASSWORD` en la sesión de pruebas, ejecuta secuencialmente:

```powershell
mvn -o '-Dtest=SolicitudPersistenciaIntegrationTest' '-Dsolicitudes.integration.enabled=true' test
mvn -o '-Dtest=SolicitudConcurrenciaIntegrationTest' '-Dsolicitudes.concurrency.integration.enabled=true' test
mvn -o '-Dtest=HistorialClinicoPersistenciaIntegrationTest' '-Dhistorial.clinico.integration.enabled=true' test
Remove-Item Env:SOLICITUDES_TEST_DB_PASSWORD
```

Los informes de Surefire de la ejecución local registran 18 pruebas aprobadas, sin fallos, errores ni omisiones: 3 de persistencia de solicitudes, 4 de concurrencia y 11 de persistencia clínica. El E2E comprobó los flujos de citas y clínica con el frontend mediante navegador y API. La matriz E2E se limita a los casos ejecutados con datos sintéticos. La entrega de correo y la validación de funciones comerciales quedan fuera de ese resultado.


## Mercado Pago — pruebas EFT

Usa exclusivamente una base MySQL aislada de pruebas con migraciones V1–V19 revisadas. Flyway puede aplicar migraciones incluso con Mercado Pago deshabilitado. Configura DB_URL, DB_USERNAME, DB_PASSWORD y JWT_SECRET en el .env de pruebas y CORS_ALLOWED_ORIGINS con el origen exacto del frontend. Verifica la base y el puerto antes de iniciar.

En Bash, desde la raíz del backend:

```bash
set -a
source .env
set +a
read -rsp "Access Token de prueba: " MERCADO_PAGO_ACCESS_TOKEN
echo
export MERCADO_PAGO_ACCESS_TOKEN
read -rp "ID del vendedor de prueba: " MERCADO_PAGO_TEST_USER_ID
export MERCADO_PAGO_TEST_USER_ID
mvn spring-boot:run -Dspring-boot.run.arguments="--mercado-pago.enabled=true --mercado-pago.sincronizacion.enabled=true"
```

Solicita el token y el ID del vendedor de prueba por privado. El comprador es otra cuenta de prueba. El token debe ingresarse nuevamente en otra sesión. No subir credenciales a Git ni usar pagos reales. En el frontend habilita VITE_MERCADO_PAGO_ENABLED=true.

### Arquitectura y Swagger

MercadoPagoController recibe solicitudes autenticadas; MercadoPagoService coordina MercadoPagoClient y MercadoPagoPersistenciaService, que gestiona reservas y transacciones mediante CompraService y repositorios JPA. La sincronización consulta periódicamente órdenes pendientes.

Abre /swagger-ui/index.html, inicia sesión mediante POST /api/v1/auth/login y autoriza con el JWT de CLIENTE. Con Mercado Pago habilitado:

| Método | Ruta | Operación |
| --- | --- | --- |
| POST | /api/v1/compras/mercado-pago | Crear orden (201) |
| GET | /api/v1/compras/mercado-pago/{compraId} | Consultar estado |
| POST | /api/v1/compras/mercado-pago/{compraId}/cancelar | Cancelar orden pendiente |

Ejemplo (usa un producto disponible y un UUID nuevo por compra distinta):

```json
{"medioPago":"MERCADO_PAGO","claveSolicitud":"550e8400-e29b-41d4-a716-446655440000","detalles":[{"productoId":"5","cantidad":1}]}
```

Abre checkoutUrl con el comprador de prueba y consulta el estado tras pagar. Se valida propiedad, cantidades, stock, idempotencia y total oficial en CLP. El pago confirmado deja pagos_mercado_pago en PAGADA y compras.estado_pago en PAGADO; el pedido puede seguir PENDIENTE de entrega. El stock se reserva al crear y no se descuenta nuevamente al pagar. La cancelación confirmada libera la reserva una sola vez.

Pruebas unitarias:

```bash
mvn test -Dtest='MercadoPago*Test,CompraServiceTest' -Dmercado-pago.enabled=false -Dmercado-pago.sincronizacion.enabled=false
```

Antes del merge se aprobaron 49 pruebas de esta selección y 294 de la suite completa, con 18 omitidas y sin fallos ni errores. Se confirmó una compra simulada de $7.800. Revalidar main antes del despliegue. La sincronización usa consultas periódicas, no webhooks; las órdenes sin identificador remoto requieren reintento con la misma clave. No habilitar pagos reales sin revisar estos límites.

### Documentación técnica del proyecto

- Video presentación del proyecto por cada integrante: https://drive.google.com/drive/folders/1cAyYLTVNwv6xSEQ1n-VxNnQa6wR9nnEY?usp=drive_link
- Documentacion y carpeta del proyecto: https://drive.google.com/drive/folders/1oSNjotZyatbSU6T7p3fspve0Uem-BSEX?usp=drive_link
