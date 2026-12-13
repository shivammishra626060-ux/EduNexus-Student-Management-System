@echo off
setlocal
cd /d "%~dp0"

where java >nul 2>nul
if errorlevel 1 (
  echo Java 17 or newer was not found on PATH.
  exit /b 1
)

for /f "tokens=3" %%V in ('java -version 2^>^&1 ^| findstr /i "version"') do set "JAVA_VERSION=%%~V"
if not defined JAVA_VERSION (
  echo Unable to determine the Java version.
  exit /b 1
)
for /f "tokens=1 delims=.-" %%M in ("%JAVA_VERSION%") do set "JAVA_MAJOR=%%M"
echo(%JAVA_MAJOR%| findstr /r "^[0-9][0-9]*$" >nul
if errorlevel 1 (
  echo Unable to determine the Java version.
  exit /b 1
)
if %JAVA_MAJOR% LSS 17 (
  echo Java 17 or newer is required. Found Java %JAVA_VERSION%.
  exit /b 1
)

set "MVN_CMD=mvn"
where mvn >nul 2>nul
if errorlevel 1 (
  set "MVN_CMD="
  for /d %%D in ("%USERPROFILE%\.maven\maven-*") do (
    if exist "%%~fD\bin\mvn.cmd" set "MVN_CMD=%%~fD\bin\mvn.cmd"
  )
)
if not defined MVN_CMD (
  echo Maven was not found on PATH or under "%USERPROFILE%\.maven".
  echo Install Maven 3.9 or newer, then try again.
  exit /b 1
)

echo Building EduNexus and running tests...
call "%MVN_CMD%" -q clean package
if errorlevel 1 (
  echo Build or tests failed. Review the Maven output above.
  exit /b 1
)
echo Build and tests completed successfully.
