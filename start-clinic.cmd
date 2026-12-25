
@echo off
setlocal
cd /d "%~dp0"

title ClinicQueue Management System
color 0A

set "JAVA_HOME=C:\Program Files\Java\jdk-27.0.1.1"

set "TOMCAT_HOME=D:\D drive\Downloads\apache-tomcat-11.0.30-windows-x64\apache-tomcat-11.0.30"

set "CATALINA_HOME=%TOMCAT_HOME%"
set "CATALINA_BASE=%TOMCAT_HOME%"

set "CLINIC_DB_USER=clinic_app"
set "CLINIC_DB_PASSWORD="

set "CLINIC_URL=http://localhost:8080/clinic-queue/app"

cls
echo ============================================
echo       CLINICQUEUE MANAGEMENT SYSTEM
echo ============================================
echo.
echo Java JDK 27
echo Microsoft SQL Server 2025
echo Apache Tomcat 11
echo.
echo ============================================

REM Verify Java Installation

if not exist "%JAVA_HOME%\bin\java.exe" (
    echo ERROR: JDK 27 not found.
    pause
    exit /b 1
)

REM Verify Tomcat Installation

if not exist "%TOMCAT_HOME%\bin\catalina.bat" (
    echo ERROR: Apache Tomcat not found.
    pause
    exit /b 1
)

REM Verify Project Deployment

if not exist "%TOMCAT_HOME%\webapps\clinic-queue.war" (
    echo ERROR: ClinicQueue WAR file not found.
    echo Run run-local.cmd first.
    pause
    exit /b 1
)

REM Check Existing Application

powershell -NoProfile -Command "try { $r=Invoke-WebRequest -Uri '%CLINIC_URL%' -UseBasicParsing -TimeoutSec 3; if($r.StatusCode -eq 200){exit 0} } catch {}; exit 1"

if not errorlevel 1 (
    echo ClinicQueue is already running.
    start "" "%CLINIC_URL%"
    exit /b 0
)

REM Verify SQL Server Service

sc query "MSSQL$SQLEXPRESS" | findstr /I "RUNNING" >nul

if errorlevel 1 (
    echo ERROR: SQL Server service is not running.
    echo Start SQL Server SQLEXPRESS first.
    pause
    exit /b 1
)

echo SQL Server is running.
echo.

REM Secure Password Input

for /f "delims=" %%P in ('powershell -NoProfile -Command "$p=Read-Host 'Enter SQL Server Password' -AsSecureString; [System.Net.NetworkCredential]::new('', $p).Password"') do set "CLINIC_DB_PASSWORD=%%P"

if not defined CLINIC_DB_PASSWORD (
    echo ERROR: Database password required.
    pause
    exit /b 1
)

echo.
echo Starting ClinicQueue...
echo Please keep the server window open.

REM Open Browser When Application Is Ready

start "" /min powershell -NoProfile -Command "for($i=0;$i -lt 60;$i++){try{$r=Invoke-WebRequest -Uri '%CLINIC_URL%' -UseBasicParsing -TimeoutSec 2;if($r.StatusCode -eq 200){Start-Process '%CLINIC_URL%';exit}}catch{};Start-Sleep -Seconds 2};Write-Host 'Application did not become ready.';Read-Host 'Press Enter'"

REM Start Tomcat Server

call "%TOMCAT_HOME%\bin\catalina.bat" run

endlocal
