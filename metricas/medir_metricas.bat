@echo off
REM Mide las 7 metricas de calidad (ISO/IEC 25010) contra el sitio, que debe estar corriendo.
REM Uso: metricas\medir_metricas.bat  [url del sitio, por defecto http://localhost:8080]
REM Tarda unos 3 minutos (respeta el limite de solicitudes por minuto del sitio).
setlocal
cd /d "%~dp0.."
set BASE=%1
if "%BASE%"=="" set BASE=http://localhost:8080
java -Dbase=%BASE% metricas\MedirMetricas.java
echo.
pause
