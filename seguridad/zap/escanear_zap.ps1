# OWASP ZAP - escaneo de seguridad del Caso 9 con Docker (pasivo + activo), una vez por rol.
# Cada rol ve pantallas distintas, asi que se escanea con la sesion de:
#   - Secretario          (graduados, carga masiva, titulos)       -> zap-reporte-secretario.*
#   - Administrador Local (universidad, facultades, carreras,
#                          usuarios, auditoria)                    -> zap-reporte-admin-local.*
# Usa las cuentas de ejemplo de database/titulos.sql (clave 1234556aA.).
#
# Uso (con el sitio corriendo y Docker Desktop abierto), desde la carpeta "proyecto":
#   powershell -ExecutionPolicy Bypass -File seguridad\zap\escanear_zap.ps1             (sitio en el puerto 8080)
#   powershell -ExecutionPolicy Bypass -File seguridad\zap\escanear_zap.ps1 -Puerto 8099
#
# IMPORTANTE: el escaneo activo envia datos de ataque a los formularios y deja registros basura.
# Correrlo contra una base de prueba, nunca contra datos reales.
# El limite de 10 logins y 60 consultas por minuto frena parte del escaneo (responde 429); para
# un escaneo completo, levantar el sitio con:
#   .\mvnw.cmd spring-boot:run "-Dspring-boot.run.arguments=--app.seguridad.limite-portal-por-minuto=100000 --app.seguridad.limite-login-por-minuto=100000"
param(
    [int]$Puerto = 8080,
    [string]$Clave = "1234556aA.",
    [System.Collections.IDictionary]$Roles = [ordered]@{ "secretario@gmail.com" = "zap-reporte-secretario"; "local@gmail.com" = "zap-reporte-admin-local" }
)
$ErrorActionPreference = "Stop"
$carpeta = $PSScriptRoot
$sitioLocal = "http://localhost:$Puerto"
$sitioDocker = "http://host.docker.internal:$Puerto"

foreach ($correo in $Roles.Keys) {
    $reporte = $Roles[$correo]
    Write-Host "=== Escaneo con la sesion de $correo -> $reporte ===" -ForegroundColor Cyan

    # 1) Iniciar sesion con el rol y tomar la cookie JSESSIONID
    $sesion = New-Object Microsoft.PowerShell.Commands.WebRequestSession
    Invoke-WebRequest -Uri "$sitioLocal/login" -Method Post -Body @{ correo = $correo; password = $Clave } `
        -WebSession $sesion -MaximumRedirection 0 -UseBasicParsing -ErrorAction SilentlyContinue | Out-Null
    $jsid = ($sesion.Cookies.GetCookies($sitioLocal) | Where-Object Name -eq "JSESSIONID").Value
    if (-not $jsid) { Write-Host "No se pudo iniciar sesion como $correo en $sitioLocal" -ForegroundColor Red; exit 1 }

    # 2) Plan con los valores reemplazados (ZAP no reemplaza variables dentro de las reglas)
    $plan = (Get-Content "$carpeta\plan-zap.yaml" -Raw).Replace('${SITIO}', $sitioDocker).Replace('${SESION}', $jsid).Replace('${REPORTE}', $reporte)
    [IO.File]::WriteAllText("$carpeta\plan-generado.yaml", $plan)

    # 3) Correr ZAP
    docker run --rm -v "${carpeta}:/zap/wrk:rw" ghcr.io/zaproxy/zaproxy:stable zap.sh -cmd -autorun /zap/wrk/plan-generado.yaml
    Remove-Item "$carpeta\plan-generado.yaml" -ErrorAction SilentlyContinue
    Write-Host "Reporte en $carpeta\$reporte.html"
}
