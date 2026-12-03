# Master Martini · Backend

Backend de la app Android **Master Martini** (videos técnicos de pastelería, chocolatería y panadería, con perfiles de cliente y administrador).

Se construye a partir del backend de CheckPoint Store (reutilización autorizada). El avance está en [PLAN_ADAPTACION.md](PLAN_ADAPTACION.md).

> **Estado:** desplegado en AWS (una EC2 con Elastic IP por servicio, RDS for MySQL y S3) y conectado con la app Android.

## Arquitectura

Microservicios Spring Boot con Java 21 (paquete `com.mastermartini`). En AWS, **cada servicio corre en su propia instancia EC2 con Elastic IP** y los datos viven en **Amazon RDS for MySQL**.

| Módulo | Puerto | Responsabilidad |
|---|---:|---|
| `eureka-server` | 8761 | Registro y descubrimiento de servicios |
| `api-gateway` | 9090 | Única entrada de la app: valida JWT y roles, enruta |
| `identidad-service` | 9096 | Registro, login (JWT), perfil y roles `CLIENTE` / `ADMINISTRADOR` |
| `contenido-service` | 9091 | Catálogo de videos con archivos en S3 (más adelante, recetas y eventos) |

## API de identidad (a través del Gateway)

| Método y ruta | Acceso | Uso en la app |
|---|---|---|
| `POST /auth/register/cliente` | Público | Registro: `nombre`, `email`, `telefono` (`+56 9XXXXXXXX`), `tipoNegocio`, `password` (mín. 6, letra y número) |
| `POST /auth/login` | Público | Devuelve `{ "token": "..." }` (JWT de 1 hora con `role` y `userId`) |
| `GET /api/v1/usuarios/me` | Con sesión | Perfil: nombre, correo, teléfono, tipo de negocio y `role` |
| `PATCH /api/v1/usuarios/me` | Con sesión | Cambiar teléfono o tipo de negocio |
| `GET /api/v1/admin/usuarios[/{id}]` | Administrador | Listar o consultar usuarios |
| `POST /api/v1/admin/usuarios` | Administrador | Crear otro administrador |

Tipos de negocio válidos: Pastelería, Panadería, Chocolatería, Heladería, Restaurante, Casino, Otro.

## API de videos (a través del Gateway)

Los MP4 y las miniaturas están en un bucket S3 **privado**. La app nunca recibe credenciales: recibe URLs prefirmadas que vencen (`urlExpiraEn`).

| Método y ruta | Acceso | Uso en la app |
|---|---|---|
| `GET /api/videos` | Con sesión | Catálogo (más nuevos primero) con `urlVideo`, `urlMiniatura` o `miniaturaPredeterminada` (`chocolateria`, `crema`, `hojaldre`) |
| `GET /api/videos/{id}` | Con sesión | Un video con URLs nuevas (si la anterior venció) |
| `POST /api/videos/{id}/vistas` | Con sesión | Sumar una vista al empezar a reproducir |
| `POST /api/admin/videos/url-subida` | Administrador | `{ "tipo": "VIDEO", "contentType": "video/mp4" }` → `urlSubida` (PUT) y `key` |
| `POST /api/admin/videos` | Administrador | Publicar: `titulo`, `descripcion`, `categoria`, `videoKey`, `miniaturaKey` o `miniaturaPredeterminada` |
| `GET /api/admin/videos` | Administrador | Listado con keys de S3 |
| `GET /api/admin/videos/mas-visto` | Administrador | Dato real para el panel («Video más visto») |
| `PATCH /api/admin/videos/{id}` | Administrador | Editar o reemplazar el archivo (por ejemplo, «Actualizar enlace») |
| `DELETE /api/admin/videos/{id}` | Administrador | Quitar del catálogo (el archivo en S3 no se borra) |

**Publicar desde la galería:** 1) pedir `url-subida`; 2) `PUT` del archivo a `urlSubida` con la cabecera `Content-Type` indicada; 3) `POST /api/admin/videos` con la `key`. El servicio comprueba en S3 que el archivo existe, es MP4 y pesa como máximo 500 MB (miniaturas: JPG, PNG o WEBP de hasta 5 MB).

Categorías: Tortas y pasteles, Queques y bizcochos, Postres y flanes, Tartas y kuchenes, Galletas y alfajores, Chocolatería, Cremas y rellenos, Masas de hoja, Panadería, Decoración, Otro.

## Configuración

Los `application.properties` / `application.yml` de cada módulo no contienen secretos: todo lo propio del entorno llega por variables (`DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET`, `EUREKA_URL`, `EUREKA_INSTANCE_IP`, `SERVER_ADDRESS`, `SERVER_PORT`; Contenido además `S3_BUCKET` y `AWS_REGION`). Las credenciales de AWS **no** se configuran: en EC2 las da el rol `LabInstanceProfile`. Por defecto escuchan en `127.0.0.1` para desarrollo local.

## Arranque local (desarrollo)

1. JDK 21 y MySQL 8 en este PC.
2. Crear las bases y usuarios: [identidad-service/sql/README.md](identidad-service/sql/README.md) y [contenido-service/sql/README.md](contenido-service/sql/README.md).
3. Para usar S3 desde el PC: copiar las credenciales de Learner Lab (*AWS Details*) en `%USERPROFILE%\.aws\credentials`.
4. Ejecutar `iniciar_local.bat`: levanta Eureka, Identidad, Contenido y Gateway, y genera una clave JWT nueva en cada arranque.
5. Crear el primer administrador: [deploy/admin-bootstrap/README.md](deploy/admin-bootstrap/README.md).

Swagger del Gateway: http://localhost:9090/doc/swagger-ui.html · Compilar todo: `build-all.bat` · Limpiar: `clean-all.bat`

## Integrantes

Vicente Briones · Luisana Rivero · Matías González
