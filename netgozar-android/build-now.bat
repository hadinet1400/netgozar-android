@echo off
setlocal EnableDelayedExpansion
chcp 65001 >nul
title NetGozar - one command: check, fix, build

REM =====================================================================
REM  Everything in one run:
REM     [1/6] finds JDK 17            (downloads it only if missing)
REM     [2/6] finds the Android SDK   (asks you only if nothing is found)
REM     [3/6] installs android-34      (only the missing parts)
REM     [4/6] checks the Xray core
REM     [5/6] writes local.properties + Gradle proxy
REM     [6/6] builds app-debug.apk
REM
REM  Usage:
REM     build-now.bat
REM  or with an SDK folder you already have:
REM     build-now.bat "C:\path\to\android-sdk"
REM =====================================================================

set "HERE=%~dp0"
set "ROOT=%HERE%ng-build"
set "JDK_DIR=%ROOT%\jdk17"
set "SDK_DIR=%ROOT%\android-sdk"
set "GRADLE_USER_HOME=%ROOT%\gradle-home"

REM project = the folder this file sits in, when it is the project itself
set "PROJ=%HERE%"
if exist "%HERE%settings.gradle.kts" set "PROJ=%HERE:~0,-1%"
if not exist "%PROJ%\settings.gradle.kts" (
  echo [X] settings.gradle.kts not found next to this file.
  echo     Put build-now.bat inside the netgozar-android folder.
  pause & exit /b 1
)

if not exist "%ROOT%" mkdir "%ROOT%"

REM ---------------- proxy (optional) ----------------
if defined NG_PROXY_HOST if defined NG_PROXY_PORT (
  set "PS_PROXY=-Proxy http://%NG_PROXY_HOST%:%NG_PROXY_PORT%"
  set "SDK_PROXY=--proxy=http --proxy_host=%NG_PROXY_HOST% --proxy_port=%NG_PROXY_PORT%"
  echo       Proxy: %NG_PROXY_HOST%:%NG_PROXY_PORT%
) else (
  set "PS_PROXY="
  set "SDK_PROXY="
)

echo ==========================================================
echo   NetGozar - check, fix, build
echo   project: %PROJ%
echo ==========================================================

REM =========================================================
REM 1) JDK 17
REM =========================================================
echo.
echo [1/6] Java 17
if exist "%JDK_DIR%\bin\javac.exe" (
  set "JAVA_HOME=%JDK_DIR%"
  echo       using %JDK_DIR%
  goto :java_ok
)
if defined JAVA_HOME if exist "%JAVA_HOME%\bin\javac.exe" (
  for /f "tokens=3" %%V in ('"%JAVA_HOME%\bin\java" -version 2^>^&1 ^| findstr /i "version"') do set "JV=%%~V"
  echo       found JAVA_HOME version !JV!
  echo !JV! | findstr /b "17." >nul
  if not errorlevel 1 (
    echo       using the installed JDK 17
    goto :java_ok
  )
)

echo       downloading JDK 17, about 190 MB...
powershell -NoProfile -ExecutionPolicy Bypass -Command ^
  "$ErrorActionPreference='Stop'; $ProgressPreference='SilentlyContinue';" ^
  "[Net.ServicePointManager]::SecurityProtocol=[Net.SecurityProtocolType]::Tls12;" ^
  "Invoke-WebRequest %PS_PROXY% -Uri 'https://api.adoptium.net/v3/binary/latest/17/ga/windows/x64/jdk/hotspot/normal/eclipse' -OutFile '%ROOT%\jdk17.zip' -UseBasicParsing"
if errorlevel 1 (
  echo [X] JDK download failed. Turn on the VPN and run this file again.
  pause & exit /b 1
)
powershell -NoProfile -ExecutionPolicy Bypass -Command ^
  "Expand-Archive -LiteralPath '%ROOT%\jdk17.zip' -DestinationPath '%ROOT%\jdk-tmp' -Force"
set "FOUND="
for /d %%D in ("%ROOT%\jdk-tmp\jdk*") do (
  if not defined FOUND ( move "%%D" "%JDK_DIR%" >nul 2>&1 & set "FOUND=1" )
)
rmdir /s /q "%ROOT%\jdk-tmp" 2>nul
del /q "%ROOT%\jdk17.zip" 2>nul
if not exist "%JDK_DIR%\bin\javac.exe" (
  echo [X] JDK extraction failed.
  pause & exit /b 1
)
set "JAVA_HOME=%JDK_DIR%"
:java_ok
set "PATH=%JAVA_HOME%\bin;%PATH%"
for /f "tokens=3" %%V in ('java -version 2^>^&1 ^| findstr /i "version"') do echo       java %%V

REM =========================================================
REM 2) Android SDK
REM =========================================================
echo.
echo [2/6] Android SDK
set "SDK="
set "SDK_PARTIAL="

REM (a) a folder the user passed on the command line
set "ARG=%~1"
if defined ARG if exist "%ARG%\platforms\android-34\android.jar" set "SDK=%ARG%"
if not defined SDK if defined ARG if exist "%ARG%\tools\platforms\android-34\android.jar" set "SDK=%ARG%\tools"

REM (a2) anything the user dropped inside the project folder itself
if not defined SDK for /d %%D in ("%PROJ%\*") do (
  if not defined SDK if exist "%%~D\platforms\android-34\android.jar" set "SDK=%%~D"
  if not defined SDK if exist "%%~D\tools\platforms\android-34\android.jar" set "SDK=%%~D\tools"
  if not defined SDK_PARTIAL if exist "%%~D\tools\bin\sdkmanager.bat" set "SDK_PARTIAL=%%~D"
  REM old Android SDK releases (e.g. Android.SDK.Release.26.1.1.Win) keep it in bin
  if not defined SDK_PARTIAL if exist "%%~D\bin\sdkmanager.bat" set "SDK_PARTIAL=%%~D"
  if not defined SDK for /d %%E in ("%%~D\*") do (
    if not defined SDK if exist "%%~E\platforms\android-34\android.jar" set "SDK=%%~E"
    if not defined SDK if exist "%%~E\tools\platforms\android-34\android.jar" set "SDK=%%~E\tools"
  )
)

REM (b) a folder remembered from a previous run
if not defined SDK if exist "%ROOT%\sdk-path.txt" (
  for /f "usebackq delims=" %%P in ("%ROOT%\sdk-path.txt") do (
    if not defined SDK if exist "%%~P\platforms\android-34\android.jar" set "SDK=%%~P"
    if not defined SDK if exist "%%~P\tools\platforms\android-34\android.jar" set "SDK=%%~P\tools"
  )
)

REM (c) the usual locations, plus anything under Downloads
if not defined SDK for %%S in (
  "%ANDROID_HOME%" "%ANDROID_SDK_ROOT%"
  "%LOCALAPPDATA%\Android\Sdk" "C:\Android\Sdk" "D:\Android\Sdk"
) do (
  if not defined SDK if exist "%%~S\platforms\android-34\android.jar" set "SDK=%%~S"
)
if not defined SDK if exist "%USERPROFILE%\Downloads" (
  for /d %%D in ("%USERPROFILE%\Downloads\*") do (
    if not defined SDK if exist "%%~D\platforms\android-34\android.jar" set "SDK=%%~D"
    if not defined SDK if exist "%%~D\tools\platforms\android-34\android.jar" set "SDK=%%~D\tools"
    for /d %%E in ("%%~D\*") do (
      if not defined SDK if exist "%%~E\platforms\android-34\android.jar" set "SDK=%%~E"
      if not defined SDK if exist "%%~E\tools\platforms\android-34\android.jar" set "SDK=%%~E\tools"
      for /d %%F in ("%%~E\*") do (
        if not defined SDK if exist "%%~F\platforms\android-34\android.jar" set "SDK=%%~F"
        if not defined SDK if exist "%%~F\tools\platforms\android-34\android.jar" set "SDK=%%~F\tools"
      )
    )
  )
)

REM (d) our own install folder
if not defined SDK if exist "%SDK_DIR%\platforms\android-34\android.jar" set "SDK=%SDK_DIR%"

REM (d2) an older tools-only SDK: usable for installing the missing parts
if not defined SDK if defined SDK_PARTIAL (
  echo       found an older SDK tools folder: !SDK_PARTIAL!
  echo       it has sdkmanager, so the missing parts can be installed into it
  set "SDK=!SDK_PARTIAL!"
)

REM (d3) the private SDK folder this script manages, even if platform 34 is still missing
if not defined SDK if exist "%SDK_DIR%\cmdline-tools" set "SDK=%SDK_DIR%"
if not defined SDK if exist "%SDK_DIR%\build-tools" set "SDK=%SDK_DIR%"

REM (e) ask only when nothing was found
if not defined SDK (
  echo       No complete SDK found automatically.
  echo       Paste the Android SDK folder path yourself, or press Enter to
  echo       let this script download a private copy.
  set /p MANUAL="       SDK path: "
  if defined MANUAL (
    if exist "!MANUAL!\platforms\android-34\android.jar" set "SDK=!MANUAL!"
    if not defined SDK if exist "!MANUAL!\tools\platforms\android-34\android.jar" set "SDK=!MANUAL!\tools"
  )
)
if defined SDK echo       SDK: !SDK!
if not defined SDK echo       nothing usable found - a private copy will be installed

REM =========================================================
REM 3) sdkmanager + the missing parts
REM =========================================================
echo.
echo [3/6] SDK components: platform 34, build-tools 34, platform-tools

REM ---- recover leftovers from earlier interrupted runs ----
if exist "%ROOT%\cmdtmp\cmdline-tools\bin\sdkmanager.bat" (
  echo       recovering command-line tools left in ng-build\cmdtmp
  if not exist "%SDK_DIR%\cmdline-tools" mkdir "%SDK_DIR%\cmdline-tools"
  if not exist "%SDK_DIR%\cmdline-tools\latest" move "%ROOT%\cmdtmp\cmdline-tools" "%SDK_DIR%\cmdline-tools\latest" >nul 2>&1
  if exist "%SDK_DIR%\cmdline-tools\latest\bin\sdkmanager.bat" rmdir /s /q "%ROOT%\cmdtmp" 2>nul
)
if exist "%ROOT%\btmp" (
  for /d %%B in ("%ROOT%\btmp\*") do (
    if exist "%%~B\aapt2.exe" (
      echo       recovering build-tools left in ng-build\btmp
      if not exist "%SDK_DIR%\build-tools" mkdir "%SDK_DIR%\build-tools"
      if not exist "%SDK_DIR%\build-tools\34.0.0" move "%%~B" "%SDK_DIR%\build-tools\34.0.0" >nul 2>&1
    )
  )
  if exist "%SDK_DIR%\build-tools\34.0.0" rmdir /s /q "%ROOT%\btmp" 2>nul
)
if not exist "%SDK_DIR%\platform-tools\adb.exe" if exist "%PROJ%\platform-tools\adb.exe" (
  echo       recovering platform-tools from the project folder
  xcopy /e /i /y "%PROJ%\platform-tools\*" "%SDK_DIR%\platform-tools\" >nul 2>&1
)

set "SDKMAN="
set "SDKMAN_SRC="
if defined SDK set "SDKMAN_SRC=!SDK!"
if not defined SDKMAN_SRC set "SDKMAN_SRC=%SDK_DIR%"
REM modern layout: cmdline-tools\latest\bin
if exist "%SDKMAN_SRC%\cmdline-tools\latest\bin\sdkmanager.bat" set "SDKMAN=%SDKMAN_SRC%\cmdline-tools\latest\bin\sdkmanager.bat"
REM modern layout extracted without the "latest" folder
if not defined SDKMAN if exist "%SDKMAN_SRC%\cmdline-tools\bin\sdkmanager.bat" set "SDKMAN=%SDKMAN_SRC%\cmdline-tools\bin\sdkmanager.bat"
REM modern zip extracted one level too deep
if not defined SDKMAN if exist "%SDKMAN_SRC%\cmdline-tools\cmdline-tools\bin\sdkmanager.bat" (
  if not exist "%SDKMAN_SRC%\cmdline-tools\latest" move "%SDKMAN_SRC%\cmdline-tools\cmdline-tools" "%SDKMAN_SRC%\cmdline-tools\latest" >nul 2>&1
  if exist "%SDKMAN_SRC%\cmdline-tools\latest\bin\sdkmanager.bat" set "SDKMAN=%SDKMAN_SRC%\cmdline-tools\latest\bin\sdkmanager.bat"
)
REM very old tools package
if not defined SDKMAN if exist "%SDKMAN_SRC%\tools\bin\sdkmanager.bat" set "SDKMAN=%SDKMAN_SRC%\tools\bin\sdkmanager.bat"
if not defined SDKMAN if exist "%SDKMAN_SRC%\bin\sdkmanager.bat" set "SDKMAN=%SDKMAN_SRC%\bin\sdkmanager.bat"

if defined SDKMAN if not defined SDK (
  set "SDK=%SDKMAN_SRC%"
  if exist "!SDKMAN_SRC!\cmdline-tools" set "SDK=!SDKMAN_SRC!"
)
if not defined SDK if exist "%SDK_DIR%\cmdline-tools" set "SDK=%SDK_DIR%"
REM old releases such as Android.SDK.Release.26.1.1.Win ship a 2017-era sdkmanager
REM that cannot read todays repository with JDK 17 - go straight to direct download
set "SDKMAN_LEGACY="
if defined SDKMAN (
  echo !SDKMAN! | findstr /i /c:"cmdline-tools" >nul
  if errorlevel 1 set "SDKMAN_LEGACY=1"
)
if defined SDKMAN if defined SDKMAN_LEGACY echo       that sdkmanager is an old release - its packages will be downloaded directly
if defined SDKMAN if not defined SDKMAN_LEGACY echo       sdkmanager: !SDKMAN!

if not defined SDKMAN (
  echo       command-line tools are missing - downloading them...
  set "GOT="
  if exist "%HERE%cmdtools.zip" (
    copy /y "%HERE%cmdtools.zip" "%ROOT%\cmdtools.zip" >nul & set "GOT=1"
  )
  if not defined GOT for %%V in (13114758 12700392 12266719 11076708 10406996 9477386) do (
    if not defined GOT (
      powershell -NoProfile -ExecutionPolicy Bypass -Command ^
        "$ProgressPreference='SilentlyContinue';" ^
        "try { Invoke-WebRequest %PS_PROXY% -Uri 'https://dl.google.com/android/repository/commandlinetools-win-%%V_latest.zip' -OutFile '%ROOT%\cmdtools.zip' -UseBasicParsing -ErrorAction Stop; exit 0 } catch { exit 1 }"
      if not errorlevel 1 set "GOT=1"
    )
  )
  if not defined GOT (
    echo       command-line tools could not be downloaded - skipping sdkmanager,
    echo       the packages will be fetched directly instead.
  ) else (
    powershell -NoProfile -ExecutionPolicy Bypass -Command ^
      "Expand-Archive -LiteralPath '%ROOT%\cmdtools.zip' -DestinationPath '%ROOT%\cmdtmp' -Force"
    if not exist "%SDK_DIR%\cmdline-tools" mkdir "%SDK_DIR%\cmdline-tools"
    if exist "%SDK_DIR%\cmdline-tools\latest" rmdir /s /q "%SDK_DIR%\cmdline-tools\latest"
    move "%ROOT%\cmdtmp\cmdline-tools" "%SDK_DIR%\cmdline-tools\latest" >nul
    rmdir /s /q "%ROOT%\cmdtmp" 2>nul
    del /q "%ROOT%\cmdtools.zip" 2>nul
    set "SDKMAN=%SDK_DIR%\cmdline-tools\latest\bin\sdkmanager.bat"
  )
  if not defined SDK set "SDK=%SDK_DIR%"
)

set "NEED="
if not exist "%SDK%\platforms\android-34\android.jar" set "NEED=1"
if not exist "%SDK%\build-tools\34.0.0" set "NEED=1"

REM ---- try sdkmanager first when it exists ----
if defined NEED if defined SDKMAN if not defined SDKMAN_LEGACY (
  echo       installing the missing parts through sdkmanager...
  > "%ROOT%\yes.txt" (for /l %%i in (1,1,80) do @echo y)
  call "%SDKMAN%" %SDK_PROXY% --sdk_root="%SDK%" --licenses < "%ROOT%\yes.txt" >nul 2>&1
  del /q "%ROOT%\yes.txt" 2>nul
  call "%SDKMAN%" %SDK_PROXY% --sdk_root="%SDK%" "platform-tools" "platforms;android-34" "build-tools;34.0.0"
  if exist "%SDK%\platforms\android-34\android.jar" set "NEED="
)

REM ---- fallback: download the three packages directly (no sdkmanager) ----
if defined NEED (
  echo.
  echo       sdkmanager could not finish. Downloading the packages directly
  echo       instead - this does not need sdkmanager or Java 8.
  call "%HERE%fetch-sdk-zips.bat" /auto
  if exist "%SDK_DIR%\platforms\android-34\android.jar" (
    set "SDK=%SDK_DIR%"
    set "NEED="
  )
)

if defined NEED (
  echo.
  echo [X] platform 34 is still missing - the download was blocked.
  echo     Turn on the VPN, system proxy or TUN mode, and run again.
  echo     If it keeps failing, download these two files in the browser:
  echo       https://dl.google.com/android/repository/platform-34_r03.zip
  echo       https://dl.google.com/android/repository/build-tools_r34-windows.zip
  echo     then rename the first to platform-34.zip, keep the second name,
  echo     and put both next to build-now.bat. Run it again.
  pause & exit /b 1
)
echo       platform 34: OK
if exist "%SDK%\build-tools\34.0.0" ( echo       build-tools 34: OK ) else (
  echo       build-tools 34: MISSING - the build will stop and tell you
)
> "%ROOT%\sdk-path.txt" echo %SDK%

REM =========================================================
REM 4) Xray core
REM =========================================================
echo.
echo [4/6] Xray core
if exist "%PROJ%\app\libs\libxray.aar" (
  echo       present
) else (
  echo       downloading, about 50 MB...
  if not exist "%PROJ%\app\libs" mkdir "%PROJ%\app\libs"
  powershell -NoProfile -ExecutionPolicy Bypass -Command ^
    "$ErrorActionPreference='Stop'; $ProgressPreference='SilentlyContinue';" ^
  "[Net.ServicePointManager]::SecurityProtocol=[Net.SecurityProtocolType]::Tls12;" ^
    "Invoke-WebRequest %PS_PROXY% -Uri 'https://github.com/XTLS/libXray/releases/download/v26.11.9/libxray-android.zip' -OutFile '%ROOT%\core.zip' -UseBasicParsing;" ^
    "Expand-Archive -LiteralPath '%ROOT%\core.zip' -DestinationPath '%ROOT%\coretmp' -Force;" ^
    "Copy-Item '%ROOT%\coretmp\libxray-android\libXray.aar' '%PROJ%\app\libs\libxray.aar' -Force"
  rmdir /s /q "%ROOT%\coretmp" 2>nul
  del /q "%ROOT%\core.zip" 2>nul
)
if not exist "%PROJ%\app\libs\libxray.aar" (
  echo [X] core download failed. Turn on the VPN and run again.
  pause & exit /b 1
)

REM =========================================================
REM 5) project files
REM =========================================================
echo.
echo [5/6] local.properties and Gradle proxy
set "SDK_FWD=%SDK:\=/%"
> "%PROJ%\local.properties" echo sdk.dir=%SDK_FWD%
echo       sdk.dir=%SDK_FWD%
if defined NG_PROXY_HOST if defined NG_PROXY_PORT (
  findstr /i /c:"systemProp.http.proxyHost" "%PROJ%\gradle.properties" >nul 2>&1
  if errorlevel 1 (
    >> "%PROJ%\gradle.properties" echo systemProp.http.proxyHost=%NG_PROXY_HOST%
    >> "%PROJ%\gradle.properties" echo systemProp.http.proxyPort=%NG_PROXY_PORT%
    >> "%PROJ%\gradle.properties" echo systemProp.https.proxyHost=%NG_PROXY_HOST%
    >> "%PROJ%\gradle.properties" echo systemProp.https.proxyPort=%NG_PROXY_PORT%
  )
  echo       Gradle proxy: %NG_PROXY_HOST%:%NG_PROXY_PORT%
)

REM =========================================================
REM 6) build
REM =========================================================
echo.
echo [6/6] Building app-debug.apk
echo       first run downloads Gradle itself - 10 to 20 minutes
echo ==========================================================
cd /d "%PROJ%"
call gradlew.bat assembleDebug --no-daemon
if errorlevel 1 (
  echo.
  echo [X] Build failed - see the red lines above.
  pause & exit /b 1
)

set "APK=%PROJ%\app\build\outputs\apk\debug\app-debug.apk"
echo.
echo ==========================================================
if exist "%APK%" (
  echo   DONE: %APK%
  explorer /select,"%APK%"
) else (
  echo   Build finished but the APK was not found - check the log above.
)
echo ==========================================================
pause
