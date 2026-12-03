# Guía AWS · Master Martini (lo que se hace desde la consola)

Todo en **AWS Academy Learner Lab**, región **N. Virginia (`us-east-1`)**.
Las contraseñas las eliges tú y las guardas tú (gestor de contraseñas o un archivo fuera del proyecto). **Nunca en el chat ni en el repositorio.**

Tiempo estimado: 60–90 min. RDS tarda ~15 min en crearse, por eso va temprano.

---

## 0. Antes de empezar
1. Entrar a Learner Lab → **Start Lab** → esperar el punto verde → **AWS**.
2. Arriba a la derecha, confirmar región **N. Virginia**.
3. En Learner Lab, **AWS Details** → **Download PEM** → guarda `labsuser.pem` en `Descargas` (es la clave del par `vockey`).

---

## 1. Grupos de seguridad (EC2 → Security Groups → Create security group)

Todos en la **VPC por defecto**. Créalos **en este orden** (cada uno referencia a los anteriores). En cada uno, la regla SSH: *Type* `SSH`, *Source* `My IP`. Deja las reglas de salida (outbound) como vienen.

| # | Nombre | Reglas de entrada (además de SSH desde My IP) |
|---|---|---|
| 1 | `sg-mm-gateway` | Custom TCP **9090**, Source `Anywhere-IPv4` (0.0.0.0/0) |
| 2 | `sg-mm-identidad` | Custom TCP **9096**, Source → grupo `sg-mm-gateway` |
| 3 | `sg-mm-contenido` | Custom TCP **9091**, Source → grupo `sg-mm-gateway` |
| 4 | `sg-mm-eureka` | Custom TCP **8761** tres veces: Source `sg-mm-gateway`, `sg-mm-identidad`, `sg-mm-contenido` |
| 5 | `sg-mm-rds` | **MYSQL/Aurora 3306** dos veces: Source `sg-mm-identidad`, `sg-mm-contenido` (este **sin** SSH) |

> Para elegir un grupo como origen: en *Source* deja `Custom` y escribe `sg-mm-`; aparece la lista.
> **Ojo el jueves:** «My IP» es la IP de tu red actual. Si en Duoc necesitas entrar por SSH, edita la regla 22 de cada grupo con la IP de allá. La app no se ve afectada (9090 está abierto a todos).

---

## 2. Base de datos RDS (RDS → Create database)

| Campo | Valor |
|---|---|
| Creation method | **Standard create** |
| Engine | **MySQL**, versión **8.4.x** (la más reciente 8.4) |
| Templates | **Dev/Test** (o Free tier si aparece) |
| Availability | **Single-AZ DB instance** |
| DB instance identifier | `mm-rds` |
| Master username | `admin` |
| Credentials management | **Self managed** → escribe una contraseña maestra fuerte y **guárdala** |
| Instance class | Burstable → **db.t3.micro** |
| Storage | gp3 (o gp2), **20 GB**, **desmarcar** *Enable storage autoscaling* |
| Compute resource | **Don't connect to an EC2 compute resource** |
| VPC | Default VPC · DB subnet group: default |
| **Public access** | **No** |
| VPC security group | **Choose existing** → `sg-mm-rds` (quita `default`) |
| Database authentication | Password authentication |
| Monitoring | **Desactivar** Enhanced Monitoring y Performance Insights (o *Database Insights – Standard*) |
| Additional configuration → Initial database name | **vacío** (los scripts crean las bases) |
| Backup retention | 1 día (o desactivar) |
| Deletion protection | Desmarcado |

→ **Create database**. Si aparece un aviso de «add-ons» o Secrets Manager, ciérralo. Mientras se crea, sigue con S3 y EC2.

Al terminar (estado *Available*): entra a `mm-rds` → pestaña **Connectivity & security** → copia el **Endpoint** (algo como `mm-rds.xxxx.us-east-1.rds.amazonaws.com`).

---

## 3. Bucket S3 (S3 → Create bucket)

| Campo | Valor |
|---|---|
| Bucket type | General purpose |
| Name | `mastermartini-videos-<algo-único>` (ej. `mastermartini-videos-vb2026`); minúsculas y guiones |
| Region | us-east-1 |
| Object Ownership | ACLs disabled |
| **Block all public access** | **Activado** (bucket privado) |
| Versioning | Disabled |
| Encryption | SSE-S3 (por defecto) |

No hace falta política ni CORS: la app usa URLs prefirmadas y Contenido firma con el rol de la instancia.

---

## 4. Las 4 instancias EC2 (EC2 → Launch instances, una por una)

Configuración común:

| Campo | Valor |
|---|---|
| AMI | **Amazon Linux 2023** (64-bit x86) |
| Instance type | **t3.micro** |
| Key pair | **vockey** |
| Network settings → Edit | VPC default · Auto-assign public IP: Enable · **Select existing security group** → el de la tabla |
| Storage | 8 GiB gp3 (lo que trae) |
| Advanced details → **IAM instance profile** | **LabInstanceProfile** |
| Advanced details → **User data** | el script de abajo |

| Name | Security group | User data |
|---|---|---|
| `mm-eureka` | `sg-mm-eureka` | Script A |
| `mm-gateway` | `sg-mm-gateway` | Script A |
| `mm-identidad` | `sg-mm-identidad` | **Script B** |
| `mm-contenido` | `sg-mm-contenido` | Script A |

**Script A** (instala Java 21, crea la carpeta de la app y 1 GB de swap para que Spring Boot quepa en t3.micro):

```bash
#!/bin/bash
dnf install -y java-21-amazon-corretto-headless
mkdir -p /opt/mastermartini && chown ec2-user:ec2-user /opt/mastermartini
dd if=/dev/zero of=/swapfile bs=1M count=1024
chmod 600 /swapfile && mkswap /swapfile && swapon /swapfile
echo '/swapfile swap swap defaults 0 0' >> /etc/fstab
```

**Script B** (igual que A + cliente MySQL para cargar el SQL y crear el primer administrador):

```bash
#!/bin/bash
dnf install -y java-21-amazon-corretto-headless mariadb105
mkdir -p /opt/mastermartini && chown ec2-user:ec2-user /opt/mastermartini
dd if=/dev/zero of=/swapfile bs=1M count=1024
chmod 600 /swapfile && mkswap /swapfile && swapon /swapfile
echo '/swapfile swap swap defaults 0 0' >> /etc/fstab
```

> Si olvidaste el *IAM instance profile*: instancia → Actions → Security → **Modify IAM role** → `LabInstanceProfile`.
> Si olvidaste el *User data*, no pasa nada: ejecuta esos comandos con `sudo` por SSH.

---

## 5. Elastic IP (EC2 → Elastic IPs), 4 veces
1. **Allocate Elastic IP address** → Allocate.
2. Selecciónala → Actions → **Associate Elastic IP address** → Instance: la que corresponda → Associate.
3. (Opcional) ponle *Name* `eip-mm-eureka`, etc., para no confundirlas.

Después, en **Instances**, anota de cada una su **Private IPv4** y su **Elastic IP**.

---

## 6. Verificación (desde PowerShell en tu PC)

Una sola vez, dejar la clave con permisos que SSH acepte:

```powershell
icacls "$env:USERPROFILE\Downloads\labsuser.pem" /inheritance:r /grant:r "$($env:USERNAME):(R)"
```

Entrar a cada instancia (cambia la IP por la Elastic IP de cada una):

```powershell
ssh -i "$env:USERPROFILE\Downloads\labsuser.pem" ec2-user@<ELASTIC_IP>
```

Dentro de cada una:

```bash
cloud-init status --wait   # debe decir: status: done
java -version              # debe decir 21
free -h                    # Swap: 1.0Gi
```

Solo en `mm-identidad`, probar que llega a RDS (pide la contraseña maestra):

```bash
mysql -h <ENDPOINT_RDS> -u admin -p --ssl -e "SELECT VERSION();"
```

Si responde `8.4.x`, los grupos de seguridad están bien. Si se queda colgado → revisa la regla 3306 de `sg-mm-rds` y que `mm-identidad` tenga el grupo `sg-mm-identidad`.

Prueba también que la instancia de Contenido tiene el rol (no debe pedir credenciales):

```bash
aws s3 ls s3://<NOMBRE_BUCKET>    # sin error (vacío está bien)
```

---

## 7. Datos que me pasas (sin contraseñas)

```text
Endpoint RDS:            mm-rds.xxxxx.us-east-1.rds.amazonaws.com
Usuario maestro RDS:     admin
Bucket S3:               mastermartini-videos-xxxx
Región:                  us-east-1
IP privada mm-eureka:    172.31.x.x
IP privada mm-gateway:   172.31.x.x
IP privada mm-identidad: 172.31.x.x
IP privada mm-contenido: 172.31.x.x
Elastic IP mm-gateway:   x.x.x.x
Elastic IP de las otras (para SSH): ...
Resultado de la verificación (paso 6): ok / qué falló
```

Con eso preparo la etapa 5 (SQL para RDS, archivos de variables y unidades `systemd`, y la guía de despliegue).

---

## Costos y cuidado del laboratorio
- Al terminar de trabajar: **End Lab** (detiene las EC2). Las Elastic IP y las IP privadas se conservan.
- RDS: si la detienes a mano, AWS la vuelve a encender sola a los 7 días.
- El jueves: entrar a Learner Lab **~30 min antes**, *Start Lab*, comprobar que las 4 EC2 y RDS estén *Running/Available*.
