@echo off
rem ============================================================
rem Development launcher - H2 database, no MySQL credentials.
rem
rem Run from the backend directory (double-click or: run-dev.cmd).
rem
rem What it does:
rem   1. Builds the application jar with JDK 17 (clean build).
rem   2. Starts it with the "dev" profile: H2 file database in
rem      backend\data\ and files in <repo>\storage\uploads.
rem
rem If the clean step fails because files are locked, close VS Code
rem (its Java language server rebuilds target\ with newer bytecode)
rem or run the VS Code command "Java: Clean Java Language Server
rem Workspace", then run this script again.
rem ============================================================
set "JAVA_HOME=C:\Program Files\Java\jdk-17"
set "PATH=%JAVA_HOME%\bin;%PATH%"
set "MVN_CMD=%TEMP%\maven\apache-maven-3.9.6\bin\mvn.cmd"
if not exist "%MVN_CMD%" set "MVN_CMD=mvn.cmd"
cd /d "%~dp0"

echo [1/2] Building jar (tests skipped)...
call "%MVN_CMD%" -q -DskipTests clean package
if errorlevel 1 (
  echo Build failed. See message above.
  exit /b 1
)

echo [2/2] Starting application with dev profile (H2)...
java -jar target\doc-categorization-0.0.1-SNAPSHOT.jar --spring.profiles.active=dev
