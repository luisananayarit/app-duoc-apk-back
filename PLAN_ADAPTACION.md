# Plan de adaptación: CheckPoint Store → Master Martini (backend)

Origen: `Tienda_Videojuegos_Back-main.zip` (backend de CheckPoint Store, reutilización autorizada).
Respaldo: el ZIP original queda intacto en el Escritorio; cualquier archivo eliminado se puede recuperar desde ahí.
Destino: backend de la app Android Master Martini (login con roles, catálogo de videos en S3; más adelante recetas, cursos y eventos).

> **Estado (02-12-2026):** etapas 1 a 4 terminadas. Los cuatro módulos compilan y sus tests pasan (Identidad 94,4 % de cobertura; Contenido 99 %; mínimo exigido 80 %).
> Pendiente de verificar por el equipo: ejecutar los scripts `sql/` de Identidad y Contenido en el MySQL local y en RDS (los tests los validan con H2 en modo MySQL, no contra un MySQL real), y probar S3 con credenciales reales.

## Requisito del profesor
No se permite un monolito: **cada servicio corre en su propia instancia EC2 con Elastic IP**. Se mantiene la arquitectura de microservicios y se adapta la configuración de red (sección «Despliegue en EC2»).

## Arquitectura resultante

| Módulo | Acción | Rol en Master Martini |
|---|---|---|
| `eureka-server` | Conservar | Registro de servicios |
| `api-gateway` | Adaptar | Entrada única de la app, valida JWT y roles |
| `identidad-service` | Adaptar | Login, registro, perfil, roles `CLIENTE` / `ADMINISTRADOR` |
| `catalogo-service` | Reemplazar por `contenido-service` | Videos (S3) y, después, recetas, cursos y eventos |
| `venta-service` | **Eliminar completo** | La app no vende ni tiene pedidos |

## 1. Se elimina

### Módulo completo
- `venta-service/` (checkout, pedidos, ventas, coordinación de stock con Catálogo, JWT de servicio).

### Dentro de `catalogo-service` (antes de convertirlo en `contenido-service`)
- **RAWG** (API de videojuegos): `RawgController`, `RawgService`, `RawgImportacionService`, `RawgDtos`, `RawgImportacionRequestDto`, `RawgException`.
- **Stock**: `OperacionStockController`, `OperacionStockService`, `OperacionStockRepository`, `OperacionStock`, `ConsumidorStock`, `DatosOperacionStock`, `EstadoOperacionStock`, `MovimientoStockRequestDto`, `OperacionStockResponseDto`, `StockSolicitudHttpReader`, `StockServiceSecurityConfig`, `StockHttpExceptionHandler`, `WebClientConfig`.
- **Productos**: `Producto`, `ProductoCompleto`, `ProductoImagen`, `CategoriaProducto`, `FormatoProducto`, `ProductoController`, `ProductoAdminController`, `ProductoService`, `ProductoRepository`, `ProductoModelAssembler`, DTOs `Producto*`.
- **Imágenes guardadas en disco**: `ImagenController`, `ImagenService`, `ImagenMultipartConfig`, `ImagenStorageException` (las miniaturas también irán a S3).
- `sql/` completo y `db/changelog/db.changelog.sql` (esquema de productos).
- Tests de productos (`ProductoControllerTest`, `ProductoServiceTest`).

### En `api-gateway`
- `CatalogoAdminRoutesConfig.java` y `PedidoRoutesConfig.java`.
- Reglas de `SecurityConfig` para `/api/pedidos`, `/api/admin/pedidos`, `/api/ventas`, `/api/productos`, `/api/admin/productos`.
- Rutas `venta-service` y `catalogo-service` y sus URLs de Swagger en `application.yml.example`.

### En `identidad-service`
- Rol `VENDEDOR` (en `Roles`, `AdminUsuarioRequestDto`, `AdminUsuarioService`): la app solo tiene cliente y administrador.
- Campos de despacho `direccion`, `region`, `comuna` (eran para envíos de la tienda).

### Raíz y despliegue
- `ERS - Manual de usuario/` (documentos de CheckPoint Store).
- `deploy/compose.yaml` y `deploy/backend/*.properties`: levantaban todo en **un solo servidor** con Docker Compose, lo que no cumple el requisito de una EC2 por servicio. Se reemplazan por la guía y los archivos de despliegue por instancia (sección «Despliegue en EC2»).
- `deploy/mysql/` y `deploy/.env.example`: preparaban MySQL dentro de Docker. Con RDS se reemplazan por scripts SQL propios de cada servicio (`sql/`) que se ejecutan una vez contra RDS. `deploy/admin-bootstrap/` se conserva hasta adaptarlo en la etapa 2.
- En `iniciar_identidad.ps1`, `iniciar_checkpoint_local.bat`, `build-all.bat`, `clean-all.bat`: referencias a catálogo, ventas, RAWG y la contraseña de ventas.

## 2. Se adapta

- **Nombres** ✅: `checkpoint_store_*` → `master_martini_*` (bases de datos), `checkpoint_app` → un usuario por servicio (`identidad_app`, `contenido_app`), títulos de Swagger y README. Paquete Java `com.ferreteria.*` → `com.mastermartini.*` (recomendado para que el proyecto sea coherente; no cambia el funcionamiento).
- **Identidad**:
  - Registro: agregar `telefono` y `tipoNegocio` (la app ya los pide).
  - Perfil `/api/v1/usuarios/me`: devolver nombre, correo, teléfono, tipo de negocio y rol.
  - **Recrear el esquema SQL de `users`**: el ZIP no incluye la carpeta `docs/` (allí estaba `ESQUEMA_IDENTIDAD.md`, que `initialize.sh` necesita).
- **Gateway**: reglas nuevas para `/api/videos` (cliente y admin) y `/api/admin/videos/**` (solo admin). CORS se puede mantener; no afecta a Android.
- **Direcciones fijas en `127.0.0.1`**: hoy todos los servicios escuchan solo en la propia máquina (`server.address`), se registran en Eureka con `127.0.0.1` y buscan Eureka y MySQL en `127.0.0.1`. En EC2 cada uno está en otra máquina, así que todo pasa a variables de entorno (`SERVER_ADDRESS`, `EUREKA_URL`, `EUREKA_INSTANCE_IP`, `DB_URL`).
- **Bootstrap del primer administrador** (`AdminBootstrapRunner`): solo se permite si Identidad escucha en `127.0.0.1` y MySQL está en `localhost`. Con la base en otra instancia hay que ajustar esa protección (por ejemplo, ejecutarlo una vez por túnel SSH o con un indicador explícito de un solo uso).
- **Scripts de arranque**: solo Eureka, Identidad, Contenido y Gateway; sin RAWG ni contraseña de ventas.

## 3. Se conserva tal cual
- Firma y validación de JWT (HS256, claims `role` y `userId`, 1 hora), BCrypt, bootstrap del primer administrador, alta de administradores, manejo de errores (`GlobalExceptionHandler`, `ApiErrorResponse`), Swagger, Eureka, estructura Docker y tests de identidad (ajustados a los cambios).

## 4. Se crea (etapas siguientes, no en la limpieza)
- `contenido-service` a partir del esqueleto de catálogo (aplicación, `SecurityConfig`, `SwaggerConfig`, `JsonConfig`, excepciones, `pom.xml`):
  - Tabla `video` (título, descripción, categoría, key del MP4 en S3, miniatura, vistas, fechas).
  - `GET /api/videos`: catálogo con URL prefirmada de reproducción.
  - `POST /api/admin/videos/url-subida`: URL prefirmada para subir desde la galería.
  - `POST /api/admin/videos`, `PATCH` y `DELETE /api/admin/videos/{id}`.
  - AWS SDK for Java v2 (`S3Presigner`) solo en el servidor; credenciales por variables de entorno o rol de EC2.

## Alcance futuro del administrador (pedido el 02-12-2026)
- **Crear recetas y eventos**: irán en `contenido-service` (tablas `receta` y `evento` junto a `video`), no en servicios nuevos. Cada servicio nuevo exigiría otra EC2 y otra Elastic IP (quedaría 1 libre de 5). Se define cuando llegue el ZIP de la Persona 1 con sus pantallas y modelos.
- **Cursos**: fuera de alcance por ahora (inscripciones y avance lo hacen complejo). Se mantienen como estén en la app.
- Prioridad para el jueves: videos + despliegue en AWS + app conectada. Recetas y eventos, después.

## 5. Despliegue en EC2 (una instancia por servicio)

| Instancia | Puerto | ¿Abierto a Internet? | Acceso permitido desde |
|---|---|---|---|
| `mm-eureka` | 8761 | No | Las demás instancias (red privada de la VPC) |
| `mm-gateway` | 9090 | **Sí** (la app entra por aquí) | Internet |
| `mm-identidad` | 9096 | No | Gateway |
| `mm-contenido` | 9091 | No | Gateway |
| RDS MySQL (no es EC2) | 3306 | No | Identidad y Contenido |

- **Elastic IP**: una por instancia, como pide el profesor. La app solo usa la IP del Gateway. Entre servicios se usan las **IP privadas**, que no cambian al detener e iniciar la instancia. Así el tráfico no sale a Internet y los grupos de seguridad pueden cerrar todo salvo el Gateway.
- **Cuota**: AWS permite por defecto 5 Elastic IP por región; se usan 4 (una por servicio).
- **Grupos de seguridad**: uno por rol, con reglas que referencian al grupo de origen (por ejemplo, Identidad solo acepta 9096 desde el grupo del Gateway). SSH (22) solo desde tu IP.
- **Base de datos: Amazon RDS for MySQL (confirmado por el profesor; la lógica vive en las EC2)**: una sola instancia RDS pequeña, sin acceso público, con un esquema por servicio (`master_martini_identidad`, `master_martini_contenido`) y un usuario de base de datos distinto para cada uno. Se conecta por su endpoint (nombre DNS), así que no usa Elastic IP: quedan 4 Elastic IP, una por servicio.
  - Ojo: una base RDS detenida se vuelve a encender sola a los 7 días y sigue consumiendo presupuesto.
- **Ejecución en cada instancia**: Java 21 (Amazon Corretto) + el `.jar` del servicio como servicio `systemd`, con sus variables en un archivo de entorno protegido. Alternativa: Docker con el `Dockerfile` de cada módulo.
- **S3 sin claves**: la instancia de Contenido usa el rol del laboratorio (instance profile) para firmar las URLs; no se copian credenciales al servidor.
- **Secretos**: `JWT_SECRET` igual en Gateway, Identidad y Contenido; contraseñas de MySQL solo en sus servicios.
- **Orden de arranque**: RDS → Eureka → Identidad y Contenido → Gateway.
- **Costos del laboratorio**: cada IPv4 pública y cada instancia encendida consumen presupuesto. Detener las instancias al terminar; las Elastic IP y las IP privadas se conservan.
- **App Android**: apunta a `http://<Elastic IP del Gateway>:9090`. Sin dominio ni certificado no hay HTTPS, por lo que en debug se permite tráfico HTTP solo hacia esa IP.

## Orden de trabajo
1. ✅ **Limpieza**: eliminar lo de la sección 1 y compilar Eureka, Gateway e Identidad.
2. ✅ **Renombrar y adaptar identidad** (sección 2), recrear el esquema de `users` y pasar direcciones fijas a variables de entorno.
3. ✅ **Crear `contenido-service`** con la tabla `video`.
4. ✅ **Integrar S3** (URLs prefirmadas de subida y reproducción).
5. **Desplegar en EC2** (sección 5) y probar desde el emulador y el teléfono.
6. **Conectar la app** (login real, catálogo desde el backend, subida desde la galería).
