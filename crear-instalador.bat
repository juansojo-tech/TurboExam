@echo off
setlocal
cd /d "%~dp0"
echo ==============================================
echo   TurboExam - creacion del instalador (.exe)
echo ==============================================

if not defined JAVA_HOME goto :sinjava
set "JPACKAGE=%JAVA_HOME%\bin\jpackage.exe"
if not exist "%JPACKAGE%" goto :sinjpackage

echo.
echo [1/3] Compilando la aplicacion con Maven (la primera vez tarda)...
call mvn -q clean package -DskipTests
if errorlevel 1 goto :errormaven

if exist stage rmdir /s /q stage
if exist dist rmdir /s /q dist
mkdir stage
mkdir dist
copy /y target\turboexam.jar stage\ >nul

set MODULOS=java.base,java.desktop,java.logging,java.management,java.naming,java.net.http,java.prefs,java.rmi,java.scripting,java.security.jgss,java.security.sasl,java.sql,java.sql.rowset,java.xml,jdk.unsupported,jdk.crypto.ec,jdk.xml.dom,jdk.charsets,jdk.localedata

echo.
echo [2/3] Creando el instalador .exe (necesita WiX Toolset 3.x instalado)...
"%JPACKAGE%" --type exe --name TurboExam --app-version 2.0 --vendor "TurboExam" --description "Organiza tus examenes y preparate con IA local" --input stage --main-jar turboexam.jar --main-class com.turboexam.Launcher --dest dist --icon packaging\icon.ico --win-menu --win-shortcut --win-dir-chooser --win-upgrade-uuid ac5c622f-c9d9-4961-bf93-9837f18025a3 --add-modules %MODULOS% --java-options "-Dfile.encoding=UTF-8"
if not errorlevel 1 goto :ok

echo.
echo No se pudo crear el instalador (lo mas probable es que falte WiX Toolset 3.x).
echo [3/3] Creando en su lugar una version PORTABLE (carpeta con TurboExam.exe)...
if exist dist rmdir /s /q dist
mkdir dist
"%JPACKAGE%" --type app-image --name TurboExam --app-version 2.0 --input stage --main-jar turboexam.jar --main-class com.turboexam.Launcher --dest dist --icon packaging\icon.ico --add-modules %MODULOS% --java-options "-Dfile.encoding=UTF-8"
if errorlevel 1 goto :errorjpackage
echo.
echo LISTO (version portable): dist\TurboExam\TurboExam.exe
echo Copia la carpeta TurboExam entera donde quieras y ejecuta TurboExam.exe
pause
exit /b 0

:ok
echo.
echo LISTO: el instalador esta en la carpeta distpause
exit /b 0

:sinjava
echo ERROR: la variable JAVA_HOME no esta definida.
pause
exit /b 1

:sinjpackage
echo ERROR: no se encuentra jpackage en %JAVA_HOME%\bin. Necesitas un JDK 21 completo.
pause
exit /b 1

:errormaven
echo ERROR al compilar con Maven. Revisa los mensajes de arriba.
pause
exit /b 1

:errorjpackage
echo ERROR al crear la version portable. Revisa los mensajes de arriba.
pause
exit /b 1
