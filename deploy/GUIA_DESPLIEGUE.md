# Guía de despliegue · Master Martini en EC2 (etapa 5)

Orden: **RDS → Eureka → Identidad → Contenido → Gateway → primer administrador → pruebas**.
Todo lo secreto se escribe en la terminal de la EC2 cuando un script lo pide: **nunca en el chat ni en archivos del proyecto**.

| Instancia | IP privada | Elastic IP | Puerto |
|---|---|---|---:|
| `mm-eureka` | 172.31.40.62 | 54.86.12.15 | 8761 |
| `mm-gateway` | 172.31.40.46 | 54.157.67.233 | 9090 (pública) |
| `mm-identidad` | 172.31.45.88 | 184.193.186.126 | 9096 |
| `mm-contenido` | 172.31.47.157 | 3.214.138.36 | 9091 |

RDS: `mm-rds.clckwm24i52h.us-east-1.rds.amazonaws.com` · Bucket: `video-vb2026`.

Secretos que vas a crear (guárdalos en tu gestor de contraseñas):
1. Contraseña de `identidad_app` y de `contenido_app` (paso 3).
2. `JWT_SECRET` (se genera solo en el paso 5 y se pega en los pasos 6 y 7).
3. Correo y contraseña del administrador (paso 8).

---

## 1. Subir los archivos (PowerShell en tu PC)

Define la clave una vez por ventana de PowerShell:

```powershell
$k = "$env:USERPROFILE\Downloads\labsuser.pem"
```

Scripts (carpeta `deploy\ec2`, pesa poco) a las 4 instancias:

```powershell
foreach ($ip in "54.86.12.15","184.193.186.126","3.214.138.36","54.157.67.233") { scp -r -i $k "D:\Master-Martini-Backend\deploy\ec2" "ec2-user@${ip}:~/" }
```

Los `.jar` (solo si aún no los subiste; el instalador acepta tanto `eureka-server.jar` como `mm-eureka.jar`):

```powershell
scp -i $k "D:\Master-Martini-Backend\deploy\jars\eureka-server.jar" ec2-user@54.86.12.15:/opt/mastermartini/
scp -i $k "D:\Master-Martini-Backend\deploy\jars\identidad-service.jar" ec2-user@184.193.186.126:/opt/mastermartini/
scp -i $k "D:\Master-Martini-Backend\deploy\jars\contenido-service.jar" ec2-user@3.214.138.36:/opt/mastermartini/
scp -i $k "D:\Master-Martini-Backend\deploy\jars\api-gateway.jar" ec2-user@54.157.67.233:/opt/mastermartini/
```

> Si ya habías subido los jar con el nombre `mm-*.jar` **antes** de hoy, súbelos otra vez: los de esta carpeta son los compilados hoy.

---

## 2. Limpiar la configuración anterior (en CADA instancia)

Entra por SSH (`ssh -i $k ec2-user@<ELASTIC_IP>`) y revisa:

```bash
ls -la /opt/mastermartini
systemctl list-unit-files 'mm-*' --no-pager
sudo ss -ltnp | grep -E ':(8761|9090|9091|9096) ' || echo "puertos libres"
```

- Si existe `/opt/mastermartini/.env` (de la configuración anterior): **bórralo**, tiene el JWT_SECRET que quedó expuesto y ya no se usa.
  ```bash
  sudo rm /opt/mastermartini/.env
  ```
- Si aparece algún servicio `mm-*` antiguo, no pasa nada: el instalador lo reemplaza.
- Si un puerto está ocupado por un `java` que no es un servicio `mm-*`, detenlo (`sudo kill <PID>`) antes de instalar.

---

## 3. Bases y usuarios en RDS (solo en `mm-identidad`)

```bash
bash ~/ec2/crear-bases-rds.sh
```

Pide: la contraseña maestra de `admin` y luego **dos contraseñas nuevas** (12 a 64 caracteres; letras, números y `. _ @ % + = : , -`) para `identidad_app` y `contenido_app`.
Al final muestra las tablas `users` y `video` y los permisos (solo `SELECT, INSERT, UPDATE, DELETE`).

---

## 4. Eureka (en `mm-eureka`)

```bash
sudo bash ~/ec2/instalar-servicio.sh eureka
```

Debe terminar con `OK: mm-eureka escucha en el puerto 8761.`

## 5. Identidad (en `mm-identidad`)

```bash
sudo bash ~/ec2/instalar-servicio.sh identidad
```

- `JWT_SECRET`: **deja vacío y presiona Enter**: se genera uno y se muestra **una vez**. Cópialo (selecciónalo en la terminal) para los pasos 6 y 7.
- Anota la **huella** que imprime (12 caracteres): en los pasos 6 y 7 debe salir la misma.
- Contraseña de `identidad_app`: la del paso 3.
- Debe terminar con `OK: IDENTIDAD-SERVICE registrado en Eureka`.

## 6. Contenido (en `mm-contenido`)

```bash
sudo bash ~/ec2/instalar-servicio.sh contenido
```

Pega el mismo `JWT_SECRET` (no se ve al pegar; con clic derecho en la terminal), comprueba la huella y escribe la contraseña de `contenido_app`.

## 7. Gateway (en `mm-gateway`)

```bash
sudo bash ~/ec2/instalar-servicio.sh gateway
```

Pega el mismo `JWT_SECRET` y comprueba la huella.

---

## 8. Primer administrador (en `mm-identidad`)

```bash
sudo bash ~/ec2/crear-admin-ec2.sh
```

Pide correo, nombre y contraseña (6 a 72 caracteres, con letra y número). Resultado: `Administrador creado.`
Detiene Identidad unos segundos y la vuelve a iniciar sola.

---

## 9. Pruebas desde tu PC (PowerShell)

```powershell
$api = "http://54.157.67.233:9090"
```

Ayuda para enviar JSON con tildes en UTF-8 (Windows PowerShell 5.1 los estropea si no):

```powershell
function J($o) { [Text.Encoding]::UTF8.GetBytes(($o | ConvertTo-Json)) }
```

Registrar un cliente de prueba:

```powershell
Invoke-RestMethod -Method Post "$api/auth/register/cliente" -ContentType "application/json; charset=utf-8" -Body (J @{ nombre="Cliente Prueba"; email="cliente1@mastermartini.cl"; telefono="+56 912345678"; tipoNegocio="Pastelería"; password="<contraseña de la cuenta de prueba>" })
```

Login y perfil:

```powershell
$t = (Invoke-RestMethod -Method Post "$api/auth/login" -ContentType "application/json" -Body (@{ email="cliente1@mastermartini.cl"; password="<contraseña de la cuenta de prueba>" } | ConvertTo-Json)).token
Invoke-RestMethod "$api/api/v1/usuarios/me" -Headers @{ Authorization = "Bearer $t" }
Invoke-RestMethod "$api/api/videos" -Headers @{ Authorization = "Bearer $t" }
```

Esperado: el perfil con `role` = `CLIENTE` y una lista de videos vacía.

Administrador (escribe tu correo; la contraseña se pide sin mostrarse):

```powershell
$cred = Get-Credential -Message "Administrador de Master Martini"
$ta = (Invoke-RestMethod -Method Post "$api/auth/login" -ContentType "application/json" -Body (@{ email=$cred.UserName; password=$cred.GetNetworkCredential().Password } | ConvertTo-Json)).token
Invoke-RestMethod "$api/api/v1/usuarios/me" -Headers @{ Authorization = "Bearer $ta" }
```

Esperado: `role` = `ADMINISTRADOR`.

Subida de prueba a S3 (con cualquier `.mp4` pequeño de tu PC):

```powershell
$s = Invoke-RestMethod -Method Post "$api/api/admin/videos/url-subida" -Headers @{ Authorization = "Bearer $ta" } -ContentType "application/json" -Body '{"tipo":"VIDEO","contentType":"video/mp4"}'
Invoke-WebRequest -Method Put -Uri $s.urlSubida -InFile "C:\ruta\a\prueba.mp4" -ContentType "video/mp4" -UseBasicParsing | Select-Object StatusCode
Invoke-RestMethod -Method Post "$api/api/admin/videos" -Headers @{ Authorization = "Bearer $ta" } -ContentType "application/json; charset=utf-8" -Body (J @{ titulo="Video de prueba"; descripcion="Prueba de despliegue"; categoria="Tortas y pasteles"; videoKey=$s.key; miniaturaPredeterminada="crema" })
Invoke-RestMethod "$api/api/videos" -Headers @{ Authorization = "Bearer $t" }
```

Esperado: `StatusCode 200` en el PUT y el video en la lista con su `urlVideo` (ábrela en el navegador: debe reproducirse).

---

## Si algo falla

| Síntoma | Dónde mirar |
|---|---|
| Un servicio no arranca | `sudo journalctl -u mm-<servicio> -n 80 --no-pager` |
| `Access denied for user 'identidad_app'` | Contraseña distinta a la del paso 3: repite el instalador de ese servicio |
| `Schema-validation` | Las tablas no son las de `deploy/ec2/sql`: repite el paso 3 |
| `401` en todo lo que lleva token | El `JWT_SECRET` no es igual en los tres (compara las huellas) |
| `503` en el Gateway | Identidad o Contenido no registrados: `curl -s http://172.31.40.62:8761/eureka/apps` desde el Gateway |
| Error de S3 al publicar | `aws s3 ls s3://video-vb2026` desde `mm-contenido` (rol `LabInstanceProfile`) |

Comandos útiles: `sudo systemctl status|restart|stop mm-<servicio>` · registro en vivo: `sudo journalctl -u mm-<servicio> -f`.

Después de *End Lab* / *Start Lab*, los servicios arrancan solos con la instancia (pueden tardar 2–3 minutos).
