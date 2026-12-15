@echo off
setlocal
set "APP_HOME=%~dp0"
set "GRADLE_VERSION=8.7"
set "GRADLE_ROOT=%USERPROFILE%\.gradle\wrapper\manual\gradle-%GRADLE_VERSION%"
set "GRADLE_BIN=%GRADLE_ROOT%\bin\gradle.bat"
if not exist "%GRADLE_BIN%" (
  echo Gradle %GRADLE_VERSION% is not installed in %GRADLE_ROOT%.
  echo Install Gradle 8.7 or use the GitHub Actions workflow.
  exit /b 1
)
call "%GRADLE_BIN%" -p "%APP_HOME%" %*
