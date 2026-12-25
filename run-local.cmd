
@echo off
setlocal
cd /d "%~dp0"

title ClinicQueue - SQL Server 2025

REM Apache Tomcat Location
set "TOMCAT_HOME=D:\D drive\Downloads\apache-tomcat-11.0.30-windows-x64\apache-tomcat-11.0.30"

REM Apache Maven Location
set "MAVEN_HOME=D:\D drive\Downloads\apache-maven-3.10.3-bin\apache-maven-3.10.3"

REM Tomcat Environment
set "CATALINA_HOME=%TOMCAT_HOME%"
set "CATALINA_BASE=%TOMCAT_HOME%"

REM Verify Tomcat
if not exist "%TOMCAT_HOME%\bin\catalina.bat" (
    echo ERROR: Apache Tomcat not found.
    pause
    exit /b 1
)

REM Verify Maven
if not exist "%MAVEN_HOME%\bin\mvn.cmd" (
    echo ERROR: Apache Maven not found.
    pause
    exit /b 1
)

echo =========================================
echo   CLINIC TOKEN AND APPOINTMENT SYSTEM
echo   Microsoft SQL Server 2025 Express
echo =========================================
echo.

REM SQL Server Credentials
set "CLINIC_DB_USER=clinic_app"
set "CLINIC_DB_PASSWORD="

echo SQL Server User: %CLINIC_DB_USER%
set /p "CLINIC_DB_PASSWORD=Enter SQL Server Password: "

if not defined CLINIC_DB_PASSWORD (
    echo ERROR: Database password is required.
    pause
    exit /b 1
)

REM Application Login Passwords
if not defined CLINIC_ADMIN_PASSWORD (
    set /p "CLINIC_ADMIN_PASSWORD=Enter Admin First-Run Password (10+ chars): "
)

if not defined CLINIC_RECEPTION_PASSWORD (
    set /p "CLINIC_RECEPTION_PASSWORD=Enter Reception First-Run Password (10+ chars): "
)

echo.
echo Building ClinicQueue Project...
echo.

call "%MAVEN_HOME%\bin\mvn.cmd" clean package

if errorlevel 1 (
    echo.
    echo ERROR: Maven Build Failed.
    pause
    exit /b 1
)

echo.
echo Maven Build Successful.
echo Deploying to Apache Tomcat...

copy /Y "target\clinic-queue.war" "%TOMCAT_HOME%\webapps\clinic-queue.war" >nul

if errorlevel 1 (
    echo ERROR: WAR Deployment Failed.
    pause
    exit /b 1
)

echo.
echo Starting Apache Tomcat...
echo Website: http://localhost:8080/clinic-queue/
echo.

call "%TOMCAT_HOME%\bin\catalina.bat" run

endlocal
