@echo off
setlocal
cd /d "%~dp0"

where java >nul 2>nul
if errorlevel 1 (
  echo Java 25 or newer was not found on PATH.
  exit /b 1
)

for /f "tokens=3" %%V in ('java -version 2^>^&1 ^| findstr /i "version"') do set "JAVA_VERSION=%%~V"
if not defined JAVA_VERSION (
  echo Unable to determine the Java version. Java 25 or newer is required.
  exit /b 1
)
for /f "tokens=1 delims=.-" %%M in ("%JAVA_VERSION%") do set "JAVA_MAJOR=%%M"
echo(%JAVA_MAJOR%| findstr /r "^[0-9][0-9]*$" >nul
if errorlevel 1 (
  echo Unable to determine the Java version. Java 25 or newer is required.
  exit /b 1
)
if %JAVA_MAJOR% LSS 25 (
  echo Java 25 or newer is required. Found Java %JAVA_VERSION%.
  exit /b 1
)

where mvn >nul 2>nul
if errorlevel 1 (
  echo Maven 3.9 or newer was not found on PATH.
  echo Install Maven, or build the project once with mvn clean package.
  exit /b 1
)

echo Building EduNexus...
mvn -q -DskipTests package
if errorlevel 1 (
  echo Build failed. Review the Maven output above.
  exit /b 1
)

java -jar "target\edunexus-1.0.0.jar"
