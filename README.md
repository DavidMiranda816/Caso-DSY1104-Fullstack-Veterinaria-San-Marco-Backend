# Veterinaria San Marcos — Backend

Backend del proyecto Veterinaria San Marcos, desarrollado con Spring Boot y MySQL. Permite registrar usuarios, iniciar sesión con JWT y administrar cuentas.

La aplicación se ejecuta en una instancia EC2 con Ubuntu. El [frontend](https://github.com/DavidMiranda816/Veterinaria-San-Marcos-2) se mantiene en un repositorio separado.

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

El módulo usa exclusivamente la tabla `solicitudes` de [V6](src/main/resources/db/migration/V6__crear_tabla_solicitudes.sql). No mezcla citas con compras o pedidos comerciales. La URL base de Axios termina en `/api`: cada servicio debe añadir `/v1` y su ruta correspondiente, sin duplicar `/api`.

| Método | Ruta | Acceso | Éxito |
| --- | --- | --- | --- |
| POST | `/api/v1/solicitudes` | CLIENTE; propietario obtenido de la autenticación JWT | 201 |
| GET | `/api/v1/solicitudes` | CLIENTE: propias; RECEPCIONISTA y ADMIN: todas | 200, arreglo |
| GET | `/api/v1/solicitudes/{id}` | CLIENTE: propia; RECEPCIONISTA y ADMIN: cualquiera | 200 |
| PATCH | `/api/v1/solicitudes/{id}/estado` | RECEPCIONISTA y ADMIN | 200 |
| DELETE | `/api/v1/solicitudes/{id}` | Solo ADMIN; eliminación física | 204, sin cuerpo |

Todos requieren Bearer y una cuenta activa. VENDEDOR y ENCARGADO no tienen acceso. Las fichas de pacientes siguen fuera del módulo.

Creación (no admite seleccionar el propietario ni el estado inicial):

```json
{
  "mascota": "Firulais",
  "fechaHora": "2099-11-22T10:30",
  "motivo": "Consulta general: Control anual"
}
```

`mascota` y `motivo` son obligatorios, no vacíos, con máximos de 100 y 500 caracteres. `fechaHora` es obligatoria y estrictamente futura. Se envía sin sufijo UTC ni desplazamiento y se interpreta usando la zona horaria configurada en el servidor. El servidor asigna `PENDIENTE`, el cliente autenticado y las fechas de auditoría. La creación, consulta y actualización devuelven:

```json
{
  "id": 15,
  "tipo": "CITA",
  "clienteId": 101,
  "clienteNombre": "Cuenta 101",
  "clienteCorreo": "cuenta-101@ejemplo.cl",
  "mascota": "Firulais",
  "motivo": "Consulta general: Control anual",
  "fechaHora": "2099-11-22T10:30:00",
  "fechaCreacion": "2026-11-26T10:00:00",
  "estado": "PENDIENTE"
}
```

Nombre y correo corresponden al usuario actual relacionado, no a una copia histórica. El listado se ordena por fecha de cita e ID ascendentes. No expone contraseñas, la entidad de usuario, la versión ni la fecha interna de actualización.

| Estado actual | Destinos permitidos |
| --- | --- |
| PENDIENTE | CONFIRMADA, REPROGRAMADA, CANCELADA |
| CONFIRMADA | REPROGRAMADA, COMPLETADA, CANCELADA |
| REPROGRAMADA | CONFIRMADA, CANCELADA |
| COMPLETADA | Ninguno |
| CANCELADA | Ninguno |

Para confirmar se envía `{"estado":"CONFIRMADA"}`. Para reprogramar:

```json
{"estado":"REPROGRAMADA","fechaHora":"2099-12-10T11:45"}
```

Reprogramar exige fecha futura; proporcionar `fechaHora` para otro estado devuelve **400**. No hay PUT. Completar solo es válido desde CONFIRMADA. Repetir estado o intentar otra transición incompatible devuelve **409**, también para ADMIN. No se imponen reglas de doble reserva o disponibilidad horaria.

Errores: **400** para datos inválidos; **401** sin sesión válida; **403** por rol sin permiso; **404** para solicitud inexistente o ajena a un CLIENTE; **409** para transición incompatible o conflicto de bloqueo optimista. Los errores de negocio y concurrencia mantienen el formato que lee Axios:

```json
{"mensaje":"La solicitud solo puede completarse cuando está CONFIRMADA"}
```

`@Version` usa la columna existente `version` para impedir que dos transacciones sobrescriban la misma versión. La entidad gestiona `fechaCreacion` y `fechaActualizacion` usando la zona horaria configurada en el servidor. No se reintentan automáticamente los conflictos. El frontend no envía versión: una acción de una vista antigua se valida contra el estado actual, pero no se detecta toda desactualización si la transición sigue siendo válida. No se garantiza control de versión entre la lectura del navegador y una petición posterior.

Swagger documenta los cinco endpoints con el esquema `bearerAuth`, ejemplos y respuestas HTTP. Las pruebas unitarias y HTTP usan repositorios simulados, sin BD. La prueba de persistencia está **deshabilitada por defecto** y no se ha autorizado su ejecución. Su propuesta aislada requiere MySQL local en `127.0.0.1:3307`, base `solicitudes_api_test`, usuario `solicitudes_test` limitado a esa base y contraseña en `SOLICITUDES_TEST_DB_PASSWORD`. No carga la configuración normal, no utiliza `DB_URL`, mantiene `spring.flyway.enabled=false` y `ddl-auto=validate`. Requiere preparar previamente V1–V8 en esa base local con autorización; la prueba no crea el esquema. Su activación explícita es la propiedad de JVM `solicitudes.integration.enabled=true`. No debe ejecutarse contra AWS ni una base compartida.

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
| `PUT /api/v1/usuarios/{id}` con `rol` | `ADMIN`; acepta `ADMIN`, `RECEPCIONISTA` o `CLIENTE`. Si se omite, conserva el rol. |
| `GET /api/v1/productos/criticos` | `ADMIN`; productos con stock ≤ 15, del menor al mayor |
| `GET /api/v1/reportes` | `ADMIN`; indicadores del backend, con filtro opcional de fechas |
| `GET /api/v1/productos`, `GET /api/v1/productos/{id}` | Público |
| `GET /api/v1/categorias/**` | Cualquier usuario autenticado y activo |
| `POST`, `PUT`, `DELETE` en `/api/v1/productos/**` y `/api/v1/categorias/**` | `ADMIN` |
| `POST /api/v1/solicitudes` | CLIENTE; crea una cita para sí mismo |
| `GET /api/v1/solicitudes`, `GET /api/v1/solicitudes/{id}` | CLIENTE: solo propias; RECEPCIONISTA y ADMIN: todas |
| `PATCH /api/v1/solicitudes/{id}/estado` | RECEPCIONISTA y ADMIN; sujetos a las transiciones permitidas |
| `DELETE /api/v1/solicitudes/{id}` | ADMIN |
| Fichas de pacientes | Rutas aún no implementadas; no se conceden permisos hasta que existan sus contratos |
| Rutas no declaradas en la configuración de seguridad | Denegadas por defecto |

El reporte administrativo `GET /api/v1/reportes` devuelve las solicitudes del backend separadas por estado, compras persistidas (cantidad, monto declarado, compras agrupadas en una lista `porEstado` con `estado` y `cantidad`, y hasta cinco productos más comprados) e inventario actual (productos, unidades, categorías, ítems críticos y valorización referencial por precio de catálogo). `desde` y `hasta` son filtros opcionales inclusivos (`yyyy-MM-dd`): las solicitudes se filtran por fecha de creación y las compras por fecha de compra. El inventario representa el estado actual y no se filtra por período. Los pedidos antiguos que solo existen en `localStorage` del frontend no se incluyen. Los montos de compras se declaran por el cliente y no están verificados, por lo que no deben interpretarse como ventas confirmadas.

### Roles y diferencias con el frontend

| Rol | Contrato |
| --- | --- |
| `ADMIN` | Gestiona usuarios, asigna roles y administra productos y categorías. |
| `RECEPCIONISTA` | Identificador backend para Recepcionista/Operador. Consulta citas y cambia sus estados según las reglas de negocio; no elimina citas, gestiona usuarios ni modifica el catálogo. Las fichas de pacientes aún no tienen endpoints backend. |
| `CLIENTE` | Identificador canónico del dueño/cliente; no se acepta `DUENO` como alias. Crea citas y consulta únicamente sus propias solicitudes. El historial clínico aún no tiene endpoints backend. |
| `VENDEDOR`, `ENCARGADO` | Roles heredados de otro proyecto; se conservan en la base de datos, pero no se pueden asignar mediante la edición de usuarios ni reciben permisos sobre rutas no declaradas. |

La autorización usa el estado y rol actuales de la cuenta en la base de datos, no los roles incluidos en un JWT anterior. Por eso una cuenta desactivada recibe `401` y un cambio de rol tiene efecto inmediato en las rutas protegidas. El registro público siempre crea `CLIENTE`; el endpoint administrativo crea `ADMIN`.

El frontend está en un repositorio separado y aún necesita alineación: su función `estaAutenticado()` depende de `obtenerTokenAdmin()`, que solo reconoce `ADMIN`; no existe un flujo o guard para `RECEPCIONISTA`. Su DTO de edición de usuario solo envía nombre y correo, por lo que la asignación de rol habilitada aquí requiere incorporar ese campo en el frontend. Además, las vistas actuales del catálogo son públicas, pero estos GET ahora exigen Bearer; al conectar Axios, el frontend deberá proteger esas vistas o rediseñar explícitamente la excepción.

Swagger UI y OpenAPI permanecen públicos como excepción técnica para consultar y probar la documentación. El resto de rutas de negocio requiere autenticación según la matriz.

El registro público no requiere autenticación. Si Postman conserva un token inválido o vencido, quita la autorización de esa solicitud (**No Auth**).

## Cliente móvil Kaiju Inventory

[Kaiju Inventory](https://github.com/DavidMiranda816/Caso_DSY1105_Aplicaciones_Moviles_KAIJU) usa esta misma API. Enviando el JWT de un administrador a `POST /api/v1/usuarios`, puede crear cuentas con `rol` igual a `ADMIN`, `VENDEDOR` o `ENCARGADO`. Ambas aplicaciones pueden usar `DELETE /api/v1/usuarios/{id}` para archivar el perfil original, anonimizar la cuenta y conservar compras y solicitudes; `PATCH /api/v1/usuarios/{id}/desactivar` sigue disponible para conservar el perfil y bloquear el acceso. La migración V2 habilita los dos últimos roles. El registro público de Veterinaria sigue asignando `CLIENTE`.

Kaiju usa `PUT /api/v1/usuarios/{id}` para editar el nombre y el correo y `PATCH /api/v1/usuarios/{id}/desactivar` para dar de baja la cuenta. Una cuenta desactivada sale del listado de cuentas activas de Kaiju y pierde el acceso. El borrado con `DELETE` archiva el perfil y anonimiza la cuenta, pero conserva las compras y solicitudes vinculadas.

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

En Windows también se puede iniciar con `mvn spring-boot:run`, configurando previamente las variables de entorno. Flyway crea las tablas de usuarios, categorías y productos mediante migraciones independientes (V1–V4), y V5 agrega `RECEPCIONISTA` sin retirar los roles heredados; JPA valida su estructura al iniciar.

### Swagger y OpenAPI en vivo

Con el backend en ejecución, la documentación interactiva está en `http://localhost:8080/swagger-ui/index.html` y la especificación OpenAPI JSON en `http://localhost:8080/v3/api-docs`. Swagger UI muestra los contratos, DTO, validaciones, permisos y respuestas documentadas por los controladores. Para probar rutas protegidas, selecciona **Authorize** e ingresa el JWT (sin anteponer `Bearer`); la interfaz agregará el esquema automáticamente. Para acceder desde el PC mientras se ejecuta en EC2, se puede reenviar el puerto `8080` mediante VS Code Remote SSH.

## Documentación y pruebas

Las pruebas manuales realizadas con Postman cubrieron el registro y el inicio de sesión; los datos guardados se revisaron en MySQL Workbench. La integración con el frontend se mantiene en el repositorio separado.
