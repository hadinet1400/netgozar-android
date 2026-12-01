@echo off
setlocal EnableDelayedExpansion
chcp 65001 >nul
title NetGozar - Android SDK setup

REM =====================================================================
REM  Installs only the Android SDK parts needed to build the APK.
REM  Uses the proxy you set below, so dl.google.com works behind filtering.
REM
REM  Usage:
REM     setup-sdk.bat
REM  or with an explicit proxy:
REM     set NG_PROXY_HOST=127.0.0.1
REM     set NG_PROXY_PORT=10809
REM     setup-sdk.bat
REM =====================================================================

set "HERE=%~dp0"
set "ROOT=%HERE%ng-build"
set "SDK_DIR=%ROOT%\android-sdk"
set "JDK_DIR=%ROOT%\jdk17"
set "SDKMAN=%SDK_DIR%\cmdline-tools\latest\bin\sdkmanager.bat"

if not exist "%ROOT%" mkdir "%ROOT%"

REM ---------------- proxy ----------------
if not defined NG_PROXY_HOST set "NG_PROXY_HOST=127.0.0.1"
if not defined NG_PROXY_PORT set "NG_PROXY_PORT=10809"
set "PS_PROXY=-Proxy http://%NG_PROXY_HOST%:%NG_PROXY_PORT%"
set "SDK_PROXY=--proxy=http --proxy_host=%NG_PROXY_HOST% --proxy_port=%NG_PROXY_PORT%"

echo ==========================================================
echo   Android SDK setup
echo     proxy : %NG_PROXY_HOST%:%NG_PROXY_PORT%
echo     target: %SDK_DIR%
echo ==========================================================
echo.

REM ---------------- java ----------------
if exist "%JDK_DIR%\bin\java.exe" (
  set "JAVA_HOME=%JDK_DIR%"
) else if defined JAVA_HOME (
  echo Using JAVA_HOME=%JAVA_HOME%
) else (
  echo [X] JDK not found. Run build-android.bat once, or set JAVA_HOME.
  pause & exit /b 1
)
set "PATH=%JAVA_HOME%\bin;%PATH%"
echo Java: "%JAVA_HOME%"

REM ---------------- 1) command-line tools ----------------
if exist "%SDKMAN%" goto :have_tools

echo.
echo [1/4] Downloading Android command-line tools...
set "GOT="

if exist "%HERE%cmdtools.zip" (
  echo       Using local cmdtools.zip
  copy /y "%HERE%cmdtools.zip" "%ROOT%\cmdtools.zip" >nul
  set "GOT=1"
)

if not defined GOT (
  for %%V in (13114758 12700392 12266719 11076708 10406996 9477386) do (
    if not defined GOT (
      echo       trying build %%V ...
      powershell -NoProfile -ExecutionPolicy Bypass -Command ^
        "$ProgressPreference='SilentlyContinue';" ^
        "try { Invoke-WebRequest %PS_PROXY% -Uri 'https://dl.google.com/android/repository/commandlinetools-win-%%V_latest.zip' -OutFile '%ROOT%\cmdtools.zip' -UseBasicParsing -ErrorAction Stop; exit 0 } catch { exit 1 }"
      if not errorlevel 1 set "GOT=1"
    )
  )
)

if not defined GOT (
  echo.
  echo [X] Download failed through the proxy.
  echo     Check that your VPN really listens on %NG_PROXY_HOST%:%NG_PROXY_PORT%
  echo     and that its system proxy / TUN mode is on.
  echo     Or download the zip by hand and put it next to this file as cmdtools.zip:
  echo       https://developer.android.com/studio#command-line-tools-only
  pause & exit /b 1
)

echo       Extracting...
powershell -NoProfile -ExecutionPolicy Bypass -Command ^
  "Expand-Archive -LiteralPath '%ROOT%\cmdtools.zip' -DestinationPath '%ROOT%\cmdtmp' -Force"
if not exist "%SDK_DIR%\cmdline-tools" mkdir "%SDK_DIR%\cmdline-tools"
if exist "%SDK_DIR%\cmdline-tools\latest" rmdir /s /q "%SDK_DIR%\cmdline-tools\latest"
move "%ROOT%\cmdtmp\cmdline-tools" "%SDK_DIR%\cmdline-tools\latest" >nul
rmdir /s /q "%ROOT%\cmdtmp" 2>nul
del /q "%ROOT%\cmdtools.zip" 2>nul
if not exist "%SDKMAN%" (
  echo [X] Extraction failed: sdkmanager.bat not found.
  pause & exit /b 1
)
:have_tools
echo       sdkmanager: OK

REM ---------------- 2) licenses ----------------
echo.
echo [2/4] Accepting licenses...
> "%ROOT%\yes.txt" (for /l %%i in (1,1,80) do @echo y)
call "%SDKMAN%" %SDK_PROXY% --sdk_root="%SDK_DIR%" --licenses < "%ROOT%\yes.txt" >nul 2>&1
del /q "%ROOT%\yes.txt" 2>nul
echo       done

REM ---------------- 3) packages ----------------
echo.
echo [3/4] Installing platform-tools, android-34 and build-tools 34
echo       about 600 MB through the proxy - please wait...
call "%SDKMAN%" %SDK_PROXY% --sdk_root="%SDK_DIR%" "platform-tools" "platforms;android-34" "build-tools;34.0.0"
if not exist "%SDK_DIR%\platforms\android-34\android.jar" (
  echo.
  echo [X] platform 34 is still missing.
  echo     The proxy did not pass the download. Try:
  echo       1. turn on the VPN's system proxy or TUN mode
  echo       2. run this file again
  pause & exit /b 1
)
if not exist "%SDK_DIR%\build-tools\34.0.0" (
  echo [X] build-tools 34 is missing. Run this file again with the VPN on.
  pause & exit /b 1
)
echo       SDK is ready.

REM ---------------- 4) point the project at it ----------------
echo.
echo [4/4] Writing local.properties for the project...
set "SDK_FWD=%SDK_DIR:\=/%"
set "PROJ=%HERE%"
if exist "%HERE%settings.gradle.kts" set "PROJ=%HERE:~0,-1%"
if not exist "%PROJ%\settings.gradle.kts" if exist "%ROOT%\netgozar-android\settings.gradle.kts" set "PROJ=%ROOT%\netgozar-android"
if not exist "%PROJ%\settings.gradle.kts" (
  echo [X] Project folder not found next to this file.
  pause & exit /b 1
)
> "%PROJ%\local.properties" echo sdk.dir=!SDK_FWD!

REM Gradle also needs the proxy for its own downloads
findstr /i /c:"systemProp.http.proxyHost" "%PROJ%\gradle.properties" >nul 2>&1
if errorlevel 1 (
  >> "%PROJ%\gradle.properties" echo systemProp.http.proxyHost=%NG_PROXY_HOST%
  >> "%PROJ%\gradle.properties" echo systemProp.http.proxyPort=%NG_PROXY_PORT%
  >> "%PROJ%\gradle.properties" echo systemProp.https.proxyHost=%NG_PROXY_HOST%
  >> "%PROJ%\gradle.properties" echo systemProp.https.proxyPort=%NG_PROXY_PORT%
)
echo       sdk.dir=!SDK_FWD!

echo.
echo ==========================================================
echo   DONE. Now build the APK:
echo     build-android.bat
echo   or in VS Code: Terminal ^> Run Build Task
echo ==========================================================
pause
