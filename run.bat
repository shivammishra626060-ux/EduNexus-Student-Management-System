@echo off
setlocal
cd /d "%~dp0"

call "%~dp0build.bat"
if errorlevel 1 (
  exit /b 1
)

echo Starting EduNexus...
java -jar "target\edunexus-1.0.0.jar"
