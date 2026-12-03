# Esquema de identidad-service

Ejecutar una sola vez, en orden, con un usuario administrador de MySQL
(en local, `root`; en AWS, el usuario maestro de RDS):

1. `01_crear_base_identidad.sql`: crea la base `master_martini_identidad` (utf8mb4).
2. `02_crear_tabla_users.sql`: crea la tabla `users` (antes de ejecutarlo: `USE master_martini_identidad;`).
3. Crear el usuario de la aplicación **con una contraseña propia** (no la guardes en este repositorio):

```sql
-- Local: 'identidad_app'@'localhost'. En RDS: 'identidad_app'@'%'
-- (el grupo de seguridad de RDS ya limita el acceso a la EC2 de Identidad).
CREATE USER 'identidad_app'@'%' IDENTIFIED BY '<contraseña segura>';
GRANT SELECT, INSERT, UPDATE, DELETE ON master_martini_identidad.* TO 'identidad_app'@'%';
```

El servicio solo lee y escribe filas: no puede crear ni borrar tablas.
Con RDS, conectar con TLS: `DB_URL=jdbc:mysql://<endpoint-rds>:3306/master_martini_identidad?sslMode=REQUIRED`.

Desde consola (local):

```powershell
& "E:\MySQL\bin\mysql.exe" -u root -p -e "source 01_crear_base_identidad.sql"
& "E:\MySQL\bin\mysql.exe" -u root -p master_martini_identidad -e "source 02_crear_tabla_users.sql"
```

El test `EsquemaIdentidadTest` comprueba en cada compilación que `02_crear_tabla_users.sql`
coincide con la entidad `User` (con una base H2 en modo MySQL).
