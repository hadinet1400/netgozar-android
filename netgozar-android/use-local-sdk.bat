@echo off
setlocal EnableDelayedExpansion
chcp 65001 >nul
title NetGozar - use a local Android SDK

REM =====================================================================
REM  Points the project at an Android SDK folder you already downloaded.
REM
REM  Usage (drag the folder onto this file, or pass the path):
REM     use-local-sdk.bat "C:\Users\hadi\Downloads\Compressed\Android.SDK.Release.26.1.1.Win"
REM
REM  It looks for platforms\android-34\android.jar and build-tools\34.0.0
REM  directly, one level down, and inside a "tools" subfolder.
REM =====================================================================

set "HERE=%~dp0"
set "ROOT=%HERE%ng-build"
set "JDK_DIR=%ROOT%\jdk17"

set "TARGET=%~1"
if not defined TARGET set "TARGET=%NG_SDK_DIR%"
if not defined TARGET (
  echo.
  echo   Usage:  use-local-sdk.bat "C:\path\to\your\android-sdk"
  echo   Tip: you can also drag the SDK folder onto this .bat file.
  echo.
  pause & exit /b 1
)
if not exist "%TARGET%" (
  echo [X] Folder does not exist: %TARGET%
  pause & exit /b 1
)

echo ==========================================================
echo   Checking: %TARGET%
echo ==========================================================
echo.

REM ---------------- find the real SDK root (has platforms\android-34) ------
set "SDK="
call :try "%TARGET%"
call :try "%TARGET%\tools"
call :try "%TARGET%\sdk"
call :try "%TARGET%\android-sdk"

if not defined SDK (
  echo       android-34 not found in the obvious places, searching 2 levels...
  for /d %%A in ("%TARGET%\*") do (
    if not defined SDK call :try "%%~A"
    if not defined SDK call :try "%%~A\tools"
  )
)

if not defined SDK (
  echo.
  echo [X] This folder is not a complete Android SDK for our project.
  echo     A buildable SDK must contain:
  echo        platforms\android-34\android.jar
  echo        build-tools\34.0.0\
  echo.
  echo     What you have is probably only the old "tools" package.
  echo     Two ways forward:
  echo       1^) run  setup-sdk.bat  with your VPN on  ^(downloads the rest^)
  echo       2^) install "Android SDK Platform 34" and "Build-Tools 34.0.0"
  echo          from Android Studio's SDK Manager, then run this file again
  echo          with the folder Android Studio shows in its SDK path box.
  echo.
  pause & exit /b 1
)

echo       SDK root: !SDK!

REM ---------------- check the parts Gradle needs ----------------
set "MISSING="
if not exist "!SDK!\platforms\android-34\android.jar" set "MISSING=!MISSING! platforms:android-34"
if not exist "!SDK!\build-tools\34.0.0" set "MISSING=!MISSING! build-tools:34.0.0"

if defined MISSING (
  echo [X] SDK found, but these parts are missing:!MISSING!
  echo.
  REM an older "tools" package can still install them
  set "OLD_SDKMAN="
  if exist "!SDK!\tools\bin\sdkmanager.bat" set "OLD_SDKMAN=!SDK!\tools\bin\sdkmanager.bat"
  if not defined OLD_SDKMAN if exist "%TARGET%\tools\bin\sdkmanager.bat" set "OLD_SDKMAN=%TARGET%\tools\bin\sdkmanager.bat"
  if not defined OLD_SDKMAN if exist "!SDK!\bin\sdkmanager.bat" set "OLD_SDKMAN=!SDK!\bin\sdkmanager.bat"

  if not defined OLD_SDKMAN (
    echo     This folder has no sdkmanager, so it cannot add the missing parts.
    echo     Run setup-sdk.bat with your VPN on, then build-android.bat.
    pause & exit /b 1
  )

  echo     Found: !OLD_SDKMAN!
  echo     It can install the missing parts through your VPN proxy.
  echo.
  if exist "%JDK_DIR%\bin\java.exe" (
    set "JAVA_HOME=%JDK_DIR%"
    set "PATH=%JDK_DIR%\bin;!PATH!"
  ) else if defined JAVA_HOME (
    set "PATH=!JAVA_HOME!\bin;!PATH!"
  ) else (
    echo [X] JDK not found. Run build-android.bat once first.
    pause & exit /b 1
  )
  set /p GO="     Run it now? [y/N] "
  if /i not "!GO!"=="y" (
    echo     Skipped.
    pause & exit /b 1
  )
  set "PROXY=--proxy=http --proxy_host=127.0.0.1 --proxy_port=10809"
  echo.
  echo     Installing - about 600 MB - keep the VPN on...
  > "%ROOT%\yes.txt" (for /l %%i in (1,1,80) do @echo y)
  call "!OLD_SDKMAN!" %PROXY% --sdk_root="!SDK!" --licenses < "%ROOT%\yes.txt" >nul 2>&1
  del /q "%ROOT%\yes.txt" 2>nul
  call "!OLD_SDKMAN!" %PROXY% --sdk_root="!SDK!" "platform-tools" "platforms;android-34" "build-tools;34.0.0"
  if not exist "!SDK!\platforms\android-34\android.jar" (
    echo.
    echo [X] Still missing android-34.
    echo     If the message above mentions javax/xml/bind or XmlSchema,
    echo     this old sdkmanager needs Java 8 and cannot run on JDK 17.
    echo     In that case use setup-sdk.bat instead.
    pause & exit /b 1
  )
  echo       Installed.
)

REM ---------------- Java ----------------
if exist "%JDK_DIR%\bin\java.exe" (
  set "JAVA_HOME=%JDK_DIR%"
) else if defined JAVA_HOME (
  echo       Using JAVA_HOME=%JAVA_HOME%
) else (
  echo [X] JDK not found. Run build-android.bat once first.
  pause & exit /b 1
)

REM ---------------- write project files ----------------
set "PROJ=%HERE%"
if exist "%HERE%settings.gradle.kts" set "PROJ=%HERE:~0,-1%"
if not exist "%PROJ%\settings.gradle.kts" if exist "%ROOT%\netgozar-android\settings.gradle.kts" set "PROJ=%ROOT%\netgozar-android"
if not exist "%PROJ%\settings.gradle.kts" (
  echo [X] Project folder not found next to this file.
  pause & exit /b 1
)

set "SDK_FWD=!SDK:\=/!"
> "%PROJ%\local.properties" echo sdk.dir=!SDK_FWD!
echo       Written: %PROJ%\local.properties
echo       sdk.dir=!SDK_FWD!

echo.
echo ==========================================================
echo   SDK is fine. Now run  build-android.bat  to get the APK.
echo ==========================================================
pause & exit /b 0

REM =====================================================================
:try
if defined SDK exit /b 0
if not exist "%~1\platforms\android-34\android.jar" exit /b 0
set "SDK=%~1"
exit /b 0
