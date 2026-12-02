@echo off
REM Superficie de ataque (Caso 9): escanea los puertos de esta PC con nmap y deja la
REM evidencia en metricas\nmap_puertos.txt y metricas\nmap_servicios.txt.
REM Levanta antes el sitio (mvnw spring-boot:run) y la base MySQL.
REM Uso: metricas\escaneo_puertos.bat  [puerto del sitio, por defecto 8080]
setlocal
cd /d "%~dp0"
set PUERTO=%1
if "%PUERTO%"=="" set PUERTO=8080
set NMAP=nmap
where nmap >nul 2>nul
if errorlevel 1 (
  if exist "D:\Apps\nmap\nmap.exe" (
    set NMAP="D:\Apps\nmap\nmap.exe"
  ) else (
    echo No se encontro nmap. Instalalo desde https://nmap.org/download.html ^(marca "Add to PATH"^).
    pause
    exit /b 1
  )
)
echo [1/2] Buscando puertos abiertos en localhost (1-65535). Puede tardar 1-2 minutos...
%NMAP% -p- --open -T4 localhost -oN nmap_puertos.txt
echo.
echo [2/2] Identificando los servicios del proyecto (%PUERTO% sitio, 3306 MySQL)...
%NMAP% -sV -p %PUERTO%,3306,33060 localhost -oN nmap_servicios.txt
echo.
echo Evidencia guardada en metricas\nmap_puertos.txt y metricas\nmap_servicios.txt
echo Del proyecto solo deberian aparecer %PUERTO% (sitio) y 3306 (MySQL).
echo Los demas puertos (135, 445, 49664 en adelante, etc.) son de Windows u otros programas.
pause
