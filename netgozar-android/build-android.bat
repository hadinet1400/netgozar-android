@echo off
setlocal EnableDelayedExpansion
chcp 65001 >nul
title NetGozar Android Builder

REM =====================================================================
REM  NetGozar Android - all-in-one builder (Windows 10 / 11)
REM
REM  What it does, in order:
REM    1. Downloads JDK 17 into .\ng-build\jdk17
REM    2. Downloads Android command-line tools + SDK 34
REM    3. Unpacks the NetGozar project (local zip first, then GitHub)
REM    4. Downloads the Xray core if it is missing
REM    5. Builds app-debug.apk
REM
REM  Nothing is written to Program Files, PATH or the registry.
REM  Everything stays inside the .\ng-build folder.
REM =====================================================================

set "HERE=%~dp0"
set "ROOT=%HERE%ng-build"
set "JDK_DIR=%ROOT%\jdk17"
set "SDK_DIR=%ROOT%\android-sdk"
set "PROJ_DIR=%ROOT%\netgozar-android"
if exist "%HERE%settings.gradle.kts" set "PROJ_DIR=%HERE:~0,-1%"
set "GRADLE_USER_HOME=%ROOT%\gradle-home"
set "CORE_URL=https://github.com/XTLS/libXray/releases/download/v26.11.9/libxray-android.zip"

echo ==========================================================
echo   NetGozar Android Builder
echo   Everything is installed inside:
echo     %ROOT%
echo ==========================================================
echo.

where powershell >nul 2>&1
if errorlevel 1 (
  echo [X] PowerShell not found. Windows 10/11 normally has it.
  pause & exit /b 1
)

if not exist "%ROOT%" mkdir "%ROOT%"

REM ---------------------------------------------------------------
REM Optional proxy for downloads (VPN apps usually open a local port)
REM   set NG_PROXY_HOST=127.0.0.1
REM   set NG_PROXY_PORT=10809
REM ---------------------------------------------------------------
set "PROXY_ARGS="
if defined NG_PROXY_HOST if defined NG_PROXY_PORT set "PROXY_ARGS=--proxy=http --proxy_host=%NG_PROXY_HOST% --proxy_port=%NG_PROXY_PORT%"
if defined NG_PROXY_HOST if defined NG_PROXY_PORT echo       Proxy: %NG_PROXY_HOST%:%NG_PROXY_PORT%

REM ---------------------------------------------------------------
REM 1) JDK 17  (uses an installed JDK 17 first, downloads only if none)
REM ---------------------------------------------------------------
if exist "%JDK_DIR%\bin\javac.exe" goto :jdk_done

set "SYS_JAVA="
if defined JAVA_HOME if exist "%JAVA_HOME%\bin\javac.exe" set "SYS_JAVA=%JAVA_HOME%"
if not defined SYS_JAVA (
  for /f "delims=" %%J in ('where javac 2^>nul') do (
    if not defined SYS_JAVA (
      for %%P in ("%%~dpJ.") do set "SYS_JAVA=%%~fP"
    )
  )
)
if not defined SYS_JAVA goto :jdk_download

REM make sure the installed java is version 17
for /f "tokens=3" %%V in ('"%SYS_JAVA%\bin\java" -version 2^>^&1 ^| findstr /i "version"') do set "JV=%%~V"
echo       Found JDK at: %SYS_JAVA%  (version %JV%)
echo %JV% | findstr /b "17." >nul
if not errorlevel 1 (
  set "JDK_DIR=%SYS_JAVA%"
  goto :jdk_done
)
echo       That JDK is not 17 - downloading a private copy instead.

:jdk_download
echo [1/5] Downloading JDK 17 - about 190 MB, please wait...
powershell -NoProfile -ExecutionPolicy Bypass -Command ^
  "$ErrorActionPreference='Stop'; $ProgressPreference='SilentlyContinue';" ^
  "$u='https://api.adoptium.net/v3/binary/latest/17/ga/windows/x64/jdk/hotspot/normal/eclipse';" ^
  "Invoke-WebRequest -Uri $u -OutFile '%ROOT%\jdk17.zip'"
if errorlevel 1 (
  echo [X] JDK download failed. Check the internet connection / VPN, then run again.
  pause & exit /b 1
)
echo       Extracting JDK...
powershell -NoProfile -ExecutionPolicy Bypass -Command ^
  "$ErrorActionPreference='Stop';" ^
  "Expand-Archive -LiteralPath '%ROOT%\jdk17.zip' -DestinationPath '%ROOT%\jdk-tmp' -Force"
set "FOUND="
for /d %%D in ("%ROOT%\jdk-tmp\jdk*") do (
  if not defined FOUND (
    move "%%D" "%JDK_DIR%" >nul 2>&1
    set "FOUND=1"
  )
)
rmdir /s /q "%ROOT%\jdk-tmp" 2>nul
del /q "%ROOT%\jdk17.zip" 2>nul
if not exist "%JDK_DIR%\bin\javac.exe" (
  echo [X] JDK extraction failed.
  pause & exit /b 1
)
:jdk_done
set "JAVA_HOME=%JDK_DIR%"
set "PATH=%JDK_DIR%\bin;%PATH%"
echo       JDK: "%JDK_DIR%"

REM ---------------------------------------------------------------
REM 2) Android SDK  (uses an installed SDK first)
REM ---------------------------------------------------------------
set "SYS_SDK="
REM explicit SDK chosen by the user (see use-local-sdk.bat)
if defined NG_SDK_DIR if exist "%NG_SDK_DIR%\platforms\android-34\android.jar" set "SYS_SDK=%NG_SDK_DIR%"
if defined NG_SDK_DIR if exist "%NG_SDK_DIR%\tools\platforms\android-34\android.jar" set "SYS_SDK=%NG_SDK_DIR%\tools"
for %%S in (
  "%ANDROID_HOME%"
  "%ANDROID_SDK_ROOT%"
  "%LOCALAPPDATA%\Android\Sdk"
  "%LOCALAPPDATA%\Android\sdk"
  "C:\Android\Sdk"
  "C:\Android\sdk"
  "C:\Android\android-sdk"
  "D:\Android\Sdk"
  "D:\Android\sdk"
  "%ProgramFiles%\Android\Sdk"
  "%ProgramFiles(x86)%\Android\android-sdk"
) do (
  if not defined SYS_SDK if exist "%%~S\platforms\android-34\android.jar" set "SYS_SDK=%%~S"
)
REM fast lookup only inside the usual Android folders (a full disk scan is slow)
for %%R in ("%LOCALAPPDATA%\Android" "%USERPROFILE%\AppData\Local\Android" "C:\Android" "D:\Android") do (
  if not defined SYS_SDK if exist "%%~R" (
    for /d %%A in ("%%~R\*") do (
      if not defined SYS_SDK if exist "%%~A\platforms\android-34\android.jar" set "SYS_SDK=%%~A"
    )
  )
)
if not defined SYS_SDK echo       No Android SDK found on this PC - it will be installed below.
if defined SYS_SDK (
  echo [2/5] Using installed Android SDK: !SYS_SDK!
  set "SDK_DIR=!SYS_SDK!"
  set "SDKMAN=!SYS_SDK!\cmdline-tools\latest\bin\sdkmanager.bat"
  goto :tools_done
)

set "SDKMAN=%SDK_DIR%\cmdline-tools\latest\bin\sdkmanager.bat"
if exist "%SDKMAN%" goto :tools_done
echo [2/5] Downloading Android command-line tools...

if exist "%HERE%cmdtools.zip" (
  echo       Using local cmdtools.zip
  copy /y "%HERE%cmdtools.zip" "%ROOT%\cmdtools.zip" >nul
) else (
  set "TOOLS_OK="
  for %%V in (13114758 12700392 12266719 11076708 10406996 9477386) do (
    if not defined TOOLS_OK (
      echo       trying build %%V ...
      powershell -NoProfile -ExecutionPolicy Bypass -Command ^
        "$ProgressPreference='SilentlyContinue';" ^
        "try { Invoke-WebRequest -Uri 'https://dl.google.com/android/repository/commandlinetools-win-%%V_latest.zip' -OutFile '%ROOT%\cmdtools.zip' -ErrorAction Stop; exit 0 } catch { exit 1 }"
      if not errorlevel 1 set "TOOLS_OK=1"
    )
  )
  if not defined TOOLS_OK (
    echo.
    echo [X] Could not download the Android command-line tools.
    echo     dl.google.com may be blocked in your network.
    echo.
    echo     Fix: turn on a VPN, or download this file by hand:
    echo       https://developer.android.com/studio#command-line-tools-only
    echo     rename it to  cmdtools.zip  and put it next to this file,
    echo     then run this file again.
    pause & exit /b 1
  )
)

echo       Extracting tools...
powershell -NoProfile -ExecutionPolicy Bypass -Command ^
  "$ErrorActionPreference='Stop';" ^
  "Expand-Archive -LiteralPath '%ROOT%\cmdtools.zip' -DestinationPath '%ROOT%\cmdtmp' -Force"
if not exist "%SDK_DIR%\cmdline-tools" mkdir "%SDK_DIR%\cmdline-tools"
if exist "%SDK_DIR%\cmdline-tools\latest" rmdir /s /q "%SDK_DIR%\cmdline-tools\latest"
move "%ROOT%\cmdtmp\cmdline-tools" "%SDK_DIR%\cmdline-tools\latest" >nul
rmdir /s /q "%ROOT%\cmdtmp" 2>nul
del /q "%ROOT%\cmdtools.zip" 2>nul
if not exist "%SDKMAN%" (
  echo [X] Tools folder looks wrong: %SDKMAN% not found.
  pause & exit /b 1
)
:tools_done
set "ANDROID_HOME=%SDK_DIR%"
set "ANDROID_SDK_ROOT=%SDK_DIR%"

echo [3/5] Checking SDK 34 components...
if exist "%SDK_DIR%\platforms\android-34\android.jar" if exist "%SDK_DIR%\build-tools\34.0.0" goto :sdk_done
if not exist "%SDKMAN%" (
  echo       [!] sdkmanager not found - continuing with the SDK as it is.
  echo       If the build below says "platform 34 missing", a VPN is needed once
  echo       to fetch it, or install it from Android Studio's SDK Manager.
  goto :sdk_done
)
echo       Installing missing pieces - about 600 MB, please wait...
> "%ROOT%\yes.txt" (for /l %%i in (1,1,60) do @echo y)
call "%SDKMAN%" %PROXY_ARGS% --sdk_root="%SDK_DIR%" --licenses < "%ROOT%\yes.txt" >nul 2>&1
del /q "%ROOT%\yes.txt" 2>nul
call "%SDKMAN%" %PROXY_ARGS% --sdk_root="%SDK_DIR%" "platform-tools" "platforms;android-34" "build-tools;34.0.0"
if not exist "%SDK_DIR%\platforms\android-34\android.jar" (
  echo [X] SDK install did not finish. dl.google.com is blocked on this network.
  echo.
  echo     Fix 1: turn on your VPN, then run this file again - it continues
  echo            from here and will not redo the finished steps.
  echo     Fix 2: if your VPN gives a local port, run these two lines first:
  echo              set NG_PROXY_HOST=127.0.0.1
  echo              set NG_PROXY_PORT=^<port^>
  echo            then run this file again.
  pause & exit /b 1
)
:sdk_done

REM ---------------------------------------------------------------
REM 3) Project source
REM ---------------------------------------------------------------
if exist "%PROJ_DIR%\settings.gradle.kts" goto :proj_done
echo [4/5] Unpacking the NetGozar Android project...
set "PROJ_ZIP="
if exist "%HERE%NetGozar-Android-1.7.0.zip" set "PROJ_ZIP=%HERE%NetGozar-Android-1.7.0.zip"
if not defined PROJ_ZIP if exist "%HERE%NetGozar-Android-source.zip" set "PROJ_ZIP=%HERE%NetGozar-Android-source.zip"
if not defined PROJ_ZIP (
  for /f "delims=" %%Z in ('dir /b /o-n "%HERE%NetGozar-Android*.zip" 2^>nul') do (
    if not defined PROJ_ZIP set "PROJ_ZIP=%HERE%%%Z"
  )
)
if not defined PROJ_ZIP (
  echo       No local zip found, trying GitHub...
  powershell -NoProfile -ExecutionPolicy Bypass -Command ^
    "$ErrorActionPreference='Stop'; $ProgressPreference='SilentlyContinue';" ^
    "Invoke-WebRequest -Uri 'https://github.com/hadinet1400/NetGozar/raw/main/NetGozar-Android-1.7.0.zip' -OutFile '%ROOT%\project.zip'"
  if errorlevel 1 (
    echo.
    echo [X] Project zip not found.
    echo     Download NetGozar-Android-1.7.0.zip from the panel file tab
    echo     and put it in the same folder as this file, then run again.
    pause & exit /b 1
  )
  set "PROJ_ZIP=%ROOT%\project.zip"
)
echo       using %PROJ_ZIP%
powershell -NoProfile -ExecutionPolicy Bypass -Command ^
  "$ErrorActionPreference='Stop';" ^
  "Expand-Archive -LiteralPath '%PROJ_ZIP%' -DestinationPath '%ROOT%\src' -Force"
if exist "%ROOT%\src\netgozar-android\settings.gradle.kts" (
  move "%ROOT%\src\netgozar-android" "%PROJ_DIR%" >nul 2>&1
  rmdir /s /q "%ROOT%\src" 2>nul
) else (
  if exist "%ROOT%\src\*.gradle.kts" (
    move "%ROOT%\src" "%PROJ_DIR%" >nul 2>&1
  )
)
if not exist "%PROJ_DIR%\settings.gradle.kts" (
  echo [X] Project files not found after extraction.
  echo     Check that the zip contains a netgozar-android folder.
  pause & exit /b 1
)
:proj_done

if defined NG_PROXY_HOST if defined NG_PROXY_PORT (
  findstr /i /c:"systemProp.http.proxyHost" "%PROJ_DIR%\gradle.properties" >nul 2>&1
  if errorlevel 1 (
    >> "%PROJ_DIR%\gradle.properties" echo systemProp.http.proxyHost=%NG_PROXY_HOST%
    >> "%PROJ_DIR%\gradle.properties" echo systemProp.http.proxyPort=%NG_PROXY_PORT%
    >> "%PROJ_DIR%\gradle.properties" echo systemProp.https.proxyHost=%NG_PROXY_HOST%
    >> "%PROJ_DIR%\gradle.properties" echo systemProp.https.proxyPort=%NG_PROXY_PORT%
    echo       Gradle will use proxy %NG_PROXY_HOST%:%NG_PROXY_PORT%
  )
)

set "SDK_FWD=%SDK_DIR:\=/%"
> "%PROJ_DIR%\local.properties" echo sdk.dir=%SDK_FWD%

REM ---------------------------------------------------------------
REM 4) Xray core
REM ---------------------------------------------------------------
if exist "%PROJ_DIR%\app\libs\libxray.aar" goto :core_done
if not exist "%PROJ_DIR%\app\libs" mkdir "%PROJ_DIR%\app\libs"
echo [5/5] Downloading the Xray core - about 50 MB...
powershell -NoProfile -ExecutionPolicy Bypass -Command ^
  "$ErrorActionPreference='Stop'; $ProgressPreference='SilentlyContinue';" ^
  "Invoke-WebRequest -Uri '%CORE_URL%' -OutFile '%ROOT%\core.zip';" ^
  "Expand-Archive -LiteralPath '%ROOT%\core.zip' -DestinationPath '%ROOT%\coretmp' -Force;" ^
  "Copy-Item '%ROOT%\coretmp\libxray-android\libXray.aar' '%PROJ_DIR%\app\libs\libxray.aar' -Force"
rmdir /s /q "%ROOT%\coretmp" 2>nul
del /q "%ROOT%\core.zip" 2>nul
if not exist "%PROJ_DIR%\app\libs\libxray.aar" (
  echo [X] Core download failed. Check the internet / VPN and run again.
  pause & exit /b 1
)
:core_done

REM ---------------------------------------------------------------
REM 5) Build
REM ---------------------------------------------------------------
echo.
echo ==========================================================
echo   Building the APK. First run also downloads Gradle,
echo   so it can take 10-20 minutes. Do not close this window.
echo ==========================================================
cd /d "%PROJ_DIR%"
if exist "%PROJ_DIR%\gradlew.bat" (
  call "%PROJ_DIR%\gradlew.bat" assembleDebug --no-daemon
) else (
  echo [X] gradlew.bat missing from the project.
  pause & exit /b 1
)
if errorlevel 1 (
  echo.
  echo [X] Build failed - see the red lines above.
  echo     Most common cause: services.gradle.org or dl.google.com is blocked.
  echo     Turn on a VPN and run this file again.
  pause & exit /b 1
)

set "APK=%PROJ_DIR%\app\build\outputs\apk\debug\app-debug.apk"
echo.
echo ==========================================================
echo   DONE
echo   APK: %APK%
echo ==========================================================
if exist "%APK%" explorer /select,"%APK%"
pause
