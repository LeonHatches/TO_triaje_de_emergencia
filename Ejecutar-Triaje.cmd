@echo off
setlocal EnableExtensions DisableDelayedExpansion

set "triajeJar=%~dp0target\sistema-triaje-1.0.0-app.jar"
if not exist "%triajeJar%" goto :faltaJar

set "triajeJava="
if defined JAVA_HOME call :probarJava "%JAVA_HOME%\bin\java.exe"
if not defined triajeJava call :buscarJavaRegistrado
if not defined triajeJava (
    for /f "delims=" %%J in ('"%SystemRoot%\System32\where.exe" $PATH:java.exe 2^>nul') do (
        if not defined triajeJava call :probarJava "%%J"
    )
)
if not defined triajeJava goto :faltaJava

"%triajeJava%" -jar "%triajeJar%"
if errorlevel 1 goto :errorInicio
exit /b 0

:buscarJavaRegistrado
set "triajeVersion="
for /f "tokens=2,*" %%A in ('reg.exe query "HKLM\SOFTWARE\JavaSoft\JDK" /v CurrentVersion 2^>nul') do (
    if "%%A"=="REG_SZ" set "triajeVersion=%%B"
)
if not defined triajeVersion exit /b
for /f "tokens=2,*" %%A in ('reg.exe query "HKLM\SOFTWARE\JavaSoft\JDK\%triajeVersion%" /v JavaHome 2^>nul') do (
    if "%%A"=="REG_SZ" call :probarJava "%%B\bin\java.exe"
)
exit /b

:probarJava
if not exist "%~1" exit /b
for /f "tokens=2 delims==" %%V in ('call "%~1" -XshowSettings:properties -version 2^>^&1 ^| findstr.exe /C:"java.specification.version ="') do (
    for /f "tokens=1 delims=. " %%M in ("%%V") do (
        if %%M GEQ 22 set "triajeJava=%~1"
    )
)
exit /b

:faltaJar
echo Falta el JAR de la aplicacion. Compila el proyecto con "mvn clean verify".
goto :error

:faltaJava
echo El Sistema de Triaje requiere Java 22 o posterior.
echo Configura JAVA_HOME con la carpeta de un JDK compatible o agrega su bin al PATH.
goto :error

:errorInicio
echo No se pudo iniciar el Sistema de Triaje. Revisa el error mostrado arriba.

:error
pause
exit /b 1
