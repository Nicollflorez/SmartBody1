# Levanta los cuatro microservicios de SmartBody (auth, planes, progreso, admin) en la PC.
#
#   -Modo produccion : valores por defecto (revision semanal, plazos de 7 y 14 dias).
#   -Modo pruebas    : horarios cortos y plazos de prueba para comprobar los agentes en minutos.
#                      No usar en produccion: decidiria con muy pocos datos.
#
# Requisitos: los JAR ya compilados (./mvnw package en services/), MySQL arriba con smartbody_db migrada,
# y la clave publica en keys/.
#
# Uso:  powershell -ExecutionPolicy Bypass -File tests\e2e\levantar-servicios.ps1 -Modo pruebas

param(
    [ValidateSet("produccion", "pruebas")]
    [string]$Modo = "produccion"
)

$raiz = Split-Path -Parent (Split-Path -Parent $PSScriptRoot)
$java = "C:\Program Files\Eclipse Adoptium\jdk-17.0.19.10-hotspot\bin\java.exe"
$temp = $env:LOCALAPPDATA + "\Temp"

# Token interno compartido: el de la variable de entorno, o el guardado en la sesion anterior, o uno nuevo.
$archivoToken = "$temp\smartbody-token.txt"
if ($env:SMARTBODY_INTERNAL_TOKEN) {
    $token = $env:SMARTBODY_INTERNAL_TOKEN
} elseif (Test-Path $archivoToken) {
    $token = (Get-Content $archivoToken -Raw).Trim()
} else {
    $token = -join ((48..57 + 97..122) | Get-Random -Count 40 | ForEach-Object { [char]$_ })
    $token | Out-File -FilePath $archivoToken -Encoding ascii -NoNewline
}

# Detiene las instancias anteriores de los servicios (solo los JAR de SmartBody).
Get-CimInstance Win32_Process -Filter "Name='java.exe'" |
    Where-Object { $_.CommandLine -like "*smartbody-*-SNAPSHOT.jar*" } |
    ForEach-Object { Stop-Process -Id $_.ProcessId -Force; "detenido pid $($_.ProcessId)" }
Start-Sleep -Seconds 2

# Variables de prueba: solo en modo pruebas. En produccion no se define ninguna y se usan los valores por defecto.
$pruebas = @{
    planes   = @{
        SMARTBODY_AGENTES_EPSILON = "0"
        SMARTBODY_AGENTES_SEMILLA = "42"
        SMARTBODY_AGENTES_CRON_MANTENIMIENTO = "*/20 * * * * *"
        SMARTBODY_AGENTES_DIAS_CADUCIDAD = "1"
        SMARTBODY_AGENTES_DIAS_ENTRE_AJUSTES = "0"
    }
    progreso = @{
        SMARTBODY_AGENTES_DIAS_MINIMOS = "0"
        SMARTBODY_AGENTES_CRON_RECOMPENSAS = "*/20 * * * * *"
        SMARTBODY_AGENTES_DIAS_RECOMPENSA = "0"
    }
}
$puertos = @{ auth = 8081; planes = 8082; progreso = 8083; admin = 8084 }

foreach ($servicio in @("auth", "planes", "progreso", "admin")) {
    $env:SMARTBODY_DB_NAME = "smartbody_db"
    $env:SMARTBODY_KEYS_DIR = "$raiz\keys"
    $env:SMARTBODY_INTERNAL_TOKEN = $token
    $env:SERVER_PORT = [string]$puertos[$servicio]
    $env:SMARTBODY_URL_AUTH = "http://localhost:8081"
    $env:SMARTBODY_URL_PLANES = "http://localhost:8082"
    $env:SMARTBODY_URL_PROGRESO = "http://localhost:8083"
    $env:SMARTBODY_URL_ADMIN = "http://localhost:8084"

    # Limpia las variables de prueba de la sesion y aplica solo las de este servicio en modo pruebas.
    foreach ($clave in @("SMARTBODY_AGENTES_EPSILON", "SMARTBODY_AGENTES_SEMILLA", "SMARTBODY_AGENTES_CRON_MANTENIMIENTO",
                         "SMARTBODY_AGENTES_DIAS_CADUCIDAD", "SMARTBODY_AGENTES_DIAS_ENTRE_AJUSTES",
                         "SMARTBODY_AGENTES_DIAS_MINIMOS", "SMARTBODY_AGENTES_CRON_RECOMPENSAS",
                         "SMARTBODY_AGENTES_DIAS_RECOMPENSA")) {
        Remove-Item "env:$clave" -ErrorAction SilentlyContinue
    }
    if ($Modo -eq "pruebas" -and $pruebas.ContainsKey($servicio)) {
        foreach ($clave in $pruebas[$servicio].Keys) {
            Set-Item -Path "env:$clave" -Value $pruebas[$servicio][$clave]
        }
    }

    $jar = "$raiz\services\$servicio\target\smartbody-$servicio-1.0.5-SNAPSHOT.jar"
    $proceso = Start-Process -FilePath $java -ArgumentList "-Xmx384m", "-jar", $jar `
        -RedirectStandardOutput "$temp\svc-$servicio.out" -RedirectStandardError "$temp\svc-$servicio.err" `
        -WindowStyle Hidden -PassThru
    "$servicio iniciado (pid $($proceso.Id), puerto $($puertos[$servicio]), modo $Modo)"
}
"Listo. Espera ~1 minuto a que los servicios respondan antes de probar."
