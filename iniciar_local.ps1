# Invocado por iniciar_local.bat. Compatible con Windows PowerShell 5.1.
# Arranque LOCAL de desarrollo: Eureka + Identidad + Contenido + Gateway en este PC.
# (En AWS cada servicio corre en su propia EC2; ver PLAN_ADAPTACION.md.)
# Contenido usa S3 real: requiere credenciales AWS en ~/.aws (Learner Lab, AWS Details).

$ErrorActionPreference = 'Stop'
$repo = $PSScriptRoot

function Test-Port([int] $Port) {
    $client = New-Object System.Net.Sockets.TcpClient
    try {
        $pending = $client.ConnectAsync('127.0.0.1', $Port)
        return ($pending.Wait(1500) -and $client.Connected)
    } catch {
        return $false
    } finally {
        $client.Dispose()
    }
}

function Wait-Ready([string] $Label, [scriptblock] $Check) {
    $script:stage = $Label
    Write-Host "Esperando $Label (hasta 180 segundos)..."
    $deadline = [DateTime]::UtcNow.AddSeconds(180)
    do {
        try {
            if (& $Check) { return }
        } catch {
            # No imprimir respuestas ni excepciones que puedan contener configuracion.
        }
        Start-Sleep -Seconds 2
    } while ([DateTime]::UtcNow -lt $deadline)
    throw "Tiempo agotado esperando $Label. Revisa su ventana de logs."
}

function Test-Http([string] $Url) {
    $response = Invoke-WebRequest -Uri $Url -UseBasicParsing -TimeoutSec 3
    return ($response.StatusCode -eq 200)
}

function Test-Registration([string] $Name) {
    $registration = Invoke-RestMethod -Uri "http://127.0.0.1:8761/eureka/apps/$Name" `
        -Headers @{ Accept = 'application/json' } -TimeoutSec 3
    return (@($registration.application.instance | Where-Object { $_.status -eq 'UP' }).Count -gt 0)
}

function Start-ServiceWindow([string] $Module, [int] $Port) {
    $script:stage = "$Module ($Port)"
    $env:SERVER_PORT = [string] $Port
    $env:SERVER_ADDRESS = '127.0.0.1'
    $env:SPRING_APPLICATION_NAME = $Module
    # Cada modulo usa su propio application.properties/yml (solo marcadores de variables).
    # Solo argumentos publicos. cmd hereda el entorno del proceso PowerShell.
    $command = "title $Module - $Port & mvnw.cmd `"-Dmaven.test.skip=true`" spring-boot:run"
    Start-Process -FilePath $env:ComSpec -WorkingDirectory (Join-Path $repo $Module) `
        -ArgumentList @('/d', '/k', $command) -WindowStyle Normal | Out-Null
}

$names = @('DB_URL', 'DB_USERNAME', 'DB_PASSWORD', 'JWT_SECRET',
    'BOOTSTRAP_ADMIN_ENABLED', 'EUREKA_URL',
    'SPRING_CONFIG_LOCATION', 'SPRING_CONFIG_ADDITIONAL_LOCATION', 'SPRING_CONFIG_IMPORT',
    'SPRING_PROFILES_ACTIVE', 'SPRING_PROFILES_INCLUDE', 'SPRING_APPLICATION_JSON',
    'SPRING_DATASOURCE_URL', 'SPRING_DATASOURCE_USERNAME', 'SPRING_DATASOURCE_PASSWORD',
    'SPRING_JPA_HIBERNATE_DDL_AUTO', 'SPRING_SQL_INIT_MODE',
    'SPRING_LIQUIBASE_ENABLED', 'SPRING_FLYWAY_ENABLED',
    'EUREKA_CLIENT_ENABLED', 'EUREKA_CLIENT_REGISTERWITHEUREKA', 'EUREKA_CLIENT_FETCHREGISTRY',
    'EUREKA_CLIENT_SERVICEURL_DEFAULTZONE',
    'SERVER_PORT', 'SERVER_ADDRESS', 'SPRING_APPLICATION_NAME',
    'SPRING_SECURITY_OAUTH2_RESOURCESERVER_JWT_SECRETKEY', 'S3_BUCKET', 'AWS_REGION')
$previous = @{}
foreach ($name in $names) {
    $previous[$name] = [Environment]::GetEnvironmentVariable($name, 'Process')
}
$password = $null
$passwordContenido = $null
$stage = 'comprobaciones iniciales'
$rng = $null
$exitCode = 0
try {
    Write-Host 'Master Martini (local): Eureka + Identidad + Contenido + Gateway'
    Write-Host 'Detener: Ctrl+C en Gateway, Contenido, Identidad y Eureka, en ese orden.'
    # Neutralizar overrides de otra sesion; restaurarlos al terminar.
    foreach ($name in $names) {
        [Environment]::SetEnvironmentVariable($name, $null, 'Process')
    }
    $env:SPRING_JPA_HIBERNATE_DDL_AUTO = 'validate'
    $env:SPRING_SQL_INIT_MODE = 'never'
    $env:SPRING_LIQUIBASE_ENABLED = 'false'
    $env:SPRING_FLYWAY_ENABLED = 'false'
    $env:EUREKA_CLIENT_ENABLED = 'true'
    $env:EUREKA_CLIENT_SERVICEURL_DEFAULTZONE = 'http://127.0.0.1:8761/eureka/'
    Write-Host 'Si cmd pide terminar el trabajo por lotes, confirmar; despues cerrar las ventanas.'
    Write-Host 'Cerrar este lanzador NO detiene los servicios. Los logs quedan en cada terminal.'

    $modules = @('eureka-server', 'identidad-service', 'contenido-service', 'api-gateway')
    foreach ($module in $modules) {
        if (!(Test-Path (Join-Path $repo "$module\mvnw.cmd"))) {
            throw "No se encuentra el wrapper Maven de $module."
        }
    }
    $configs = @('eureka-server\src\main\resources\application.properties',
        'identidad-service\src\main\resources\application.properties',
        'contenido-service\src\main\resources\application.properties',
        'api-gateway\src\main\resources\application.yml')
    foreach ($config in $configs) {
        if (!(Test-Path (Join-Path $repo $config))) {
            throw "Falta $config."
        }
    }
    foreach ($port in @(8761, 9096, 9091, 9090)) {
        $listening = @([System.Net.NetworkInformation.IPGlobalProperties]::GetIPGlobalProperties().
            GetActiveTcpListeners() | Where-Object { $_.Port -eq $port }).Count -gt 0
        if ($listening -or (Test-Port $port)) {
            throw "El puerto $port ya esta ocupado. Deten el entorno anterior antes de reintentar."
        }
    }
    if (!(Test-Port 3306)) {
        throw 'MySQL no acepta conexiones TCP en 127.0.0.1:3306. Inicia MySQL y reintenta.'
    }
    Write-Host 'MySQL accesible por TCP; Identidad validara credenciales y esquema durante el arranque.'
    $password = Read-Host 'Contrasena MySQL de identidad_app (entrada oculta)' -AsSecureString
    if ($password.Length -eq 0) {
        throw 'La contrasena no puede estar vacia.'
    }
    $passwordContenido = Read-Host 'Contrasena MySQL de contenido_app (entrada oculta)' -AsSecureString
    if ($passwordContenido.Length -eq 0) {
        throw 'La contrasena no puede estar vacia.'
    }
    $bucket = Read-Host 'Nombre del bucket S3 de videos'
    if ([string]::IsNullOrWhiteSpace($bucket)) {
        throw 'El nombre del bucket no puede estar vacio.'
    }

    # Eureka no necesita credenciales de la base ni la clave JWT,
    # y como servidor no debe registrarse ni consultar su propio registro.
    $env:BOOTSTRAP_ADMIN_ENABLED = 'false'
    $env:EUREKA_URL = 'http://127.0.0.1:8761/eureka/'
    $env:EUREKA_CLIENT_REGISTERWITHEUREKA = 'false'
    $env:EUREKA_CLIENT_FETCHREGISTRY = 'false'
    Start-ServiceWindow 'eureka-server' 8761
    Wait-Ready 'Eureka' { Test-Http 'http://127.0.0.1:8761/' }
    $env:EUREKA_CLIENT_REGISTERWITHEUREKA = 'true'
    $env:EUREKA_CLIENT_FETCHREGISTRY = 'true'

    $env:DB_URL = 'jdbc:mysql://127.0.0.1:3306/master_martini_identidad'
    $env:DB_USERNAME = 'identidad_app'
    # Una sola clave por ejecucion: Identidad y Gateway heredan el mismo texto.
    $bytes = New-Object byte[] 64
    $rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
    $rng.GetBytes($bytes)
    $env:JWT_SECRET = [Convert]::ToBase64String($bytes)
    [Array]::Clear($bytes, 0, $bytes.Length)
    $pointer = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($password)
    try {
        $env:DB_PASSWORD = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($pointer)
    } finally {
        [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($pointer)
    }
    Start-ServiceWindow 'identidad-service' 9096
    # Identidad ya heredo su copia; Gateway no necesita credenciales MySQL.
    foreach ($name in @('DB_URL', 'DB_USERNAME', 'DB_PASSWORD')) {
        [Environment]::SetEnvironmentVariable($name, $null, 'Process')
    }
    Wait-Ready 'Identidad HTTP' { Test-Http 'http://127.0.0.1:9096/auth/v3/api-docs' }
    Wait-Ready 'registro de Identidad en Eureka' { Test-Registration 'IDENTIDAD-SERVICE' }

    # Contenido: su propia base y el bucket S3 (credenciales AWS desde ~/.aws).
    $env:DB_URL = 'jdbc:mysql://127.0.0.1:3306/master_martini_contenido'
    $env:DB_USERNAME = 'contenido_app'
    $env:S3_BUCKET = $bucket.Trim()
    $env:AWS_REGION = 'us-east-1'
    $pointer = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($passwordContenido)
    try {
        $env:DB_PASSWORD = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($pointer)
    } finally {
        [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($pointer)
    }
    Start-ServiceWindow 'contenido-service' 9091
    foreach ($name in @('DB_URL', 'DB_USERNAME', 'DB_PASSWORD', 'S3_BUCKET', 'AWS_REGION')) {
        [Environment]::SetEnvironmentVariable($name, $null, 'Process')
    }
    Wait-Ready 'Contenido HTTP' { Test-Http 'http://127.0.0.1:9091/api/videos/v3/api-docs' }
    Wait-Ready 'registro de Contenido en Eureka' { Test-Registration 'CONTENIDO-SERVICE' }

    Start-ServiceWindow 'api-gateway' 9090
    Wait-Ready 'Gateway y su ruta hacia Identidad' { Test-Http 'http://127.0.0.1:9090/auth/v3/api-docs' }
    Wait-Ready 'registro de Gateway en Eureka' { Test-Registration 'API-GATEWAY' }
    Write-Host 'Entorno disponible. Gateway: http://127.0.0.1:9090'
    Write-Host 'Clave JWT nueva: vuelve a iniciar sesion; los tokens anteriores ya no sirven.'
} catch {
    # Solo nuestros mensajes controlados; no volcar excepciones de librerias.
    if ($_.Exception -is [System.Management.Automation.RuntimeException] -and
        $_.CategoryInfo.Category -eq 'OperationStopped') {
        Write-Host $_.Exception.Message -ForegroundColor Red
    } else {
        Write-Host "No se pudo completar el arranque en: $stage. Revisa su ventana y las rutas locales." -ForegroundColor Red
    }
    Write-Host 'Los servicios ya abiertos permanecen visibles. Detenlos con Ctrl+C antes de reintentar.'
    $exitCode = 1
} finally {
    foreach ($name in $names) {
        [Environment]::SetEnvironmentVariable($name, $previous[$name], 'Process')
    }
    if ($null -ne $password) { $password.Dispose() }
    if ($null -ne $passwordContenido) { $passwordContenido.Dispose() }
    if ($null -ne $rng) { $rng.Dispose() }
}
exit $exitCode
