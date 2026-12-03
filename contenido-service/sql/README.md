# Esquema de contenido-service

Ejecutar una sola vez, en orden, con un usuario administrador de MySQL
(en local, `root`; en AWS, el usuario maestro de RDS):

1. `01_crear_base_contenido.sql`: crea la base `master_martini_contenido` (utf8mb4).
2. `02_crear_tabla_video.sql`: crea la tabla `video` (antes de ejecutarlo: `USE master_martini_contenido;`).
3. Crear el usuario de la aplicación **con una contraseña propia** (no la guardes en este repositorio):

```sql
-- Local: 'contenido_app'@'localhost'. En RDS: 'contenido_app'@'%'
-- (el grupo de seguridad de RDS ya limita el acceso a la EC2 de Contenido).
CREATE USER 'contenido_app'@'%' IDENTIFIED BY '<contraseña segura>';
GRANT SELECT, INSERT, UPDATE, DELETE ON master_martini_contenido.* TO 'contenido_app'@'%';
```

El servicio solo lee y escribe filas: no puede crear ni borrar tablas.
Con RDS, conectar con TLS: `DB_URL=jdbc:mysql://<endpoint-rds>:3306/master_martini_contenido?sslMode=REQUIRED`.

El test `EsquemaContenidoTest` comprueba en cada compilación que `02_crear_tabla_video.sql`
coincide con la entidad `Video` (con una base H2 en modo MySQL).
