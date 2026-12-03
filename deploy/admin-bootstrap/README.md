# Primer administrador

Las cuentas de administrador **no** se pueden registrar desde la app. La primera se crea
una sola vez con `crear-admin.sh`; las siguientes, desde la API (`POST /api/v1/admin/usuarios`)
con la sesión de un administrador.

## Requisitos
- Base `master_martini_identidad` creada con `identidad-service/sql/` y el usuario `identidad_app`.
- El `.jar` de Identidad (`identidad-service/target/identidad-service-*.jar`).
- El servicio normal de Identidad **detenido** (el procedimiento usa el puerto 9096 en `127.0.0.1`).
- Java 21.

## Ejecución en la EC2 de Identidad (Amazon Linux)

Escribe las variables solo en la sesión (`read -s` no muestra lo que escribes):

```bash
(
  set +x
  export JAR=/opt/mastermartini/identidad-service.jar
  export DB_URL='jdbc:mysql://<endpoint-rds>:3306/master_martini_identidad?sslMode=REQUIRED'
  export DB_USERNAME=identidad_app
  read -rsp 'Contraseña de identidad_app: ' DB_PASSWORD; echo; export DB_PASSWORD
  read -rsp 'JWT_SECRET: ' JWT_SECRET; echo; export JWT_SECRET
  read -rp  'Correo del administrador: ' BOOTSTRAP_ADMIN_EMAIL; export BOOTSTRAP_ADMIN_EMAIL
  read -rp  'Nombre del administrador: ' BOOTSTRAP_ADMIN_NOMBRE; export BOOTSTRAP_ADMIN_NOMBRE
  read -rsp 'Contraseña del administrador: ' BOOTSTRAP_ADMIN_PASSWORD; echo; export BOOTSTRAP_ADMIN_PASSWORD
  bash crear-admin.sh
)
```

Resultado: `0` creado · `2` omitido (ya había un administrador o ese correo existe; no se modifica nada) · `1` error.

## Protecciones
- Solo se ejecuta con el perfil `bootstrap-admin`, escuchando en `127.0.0.1`, sin registrarse en
  Eureka y contra la base `master_martini_identidad` con el esquema validado (nunca lo crea).
- Nunca sobrescribe una cuenta ni convierte un cliente en administrador.
- Si ya existe cualquier administrador, no crea otro.
- La contraseña debe tener de 6 a 72 bytes, con al menos una letra y un número.
