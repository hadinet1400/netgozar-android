@echo off
setlocal EnableDelayedExpansion
chcp 65001 >nul
title NetGozar - fetch Android SDK parts directly

REM =====================================================================
REM  Downloads the three SDK pieces Gradle needs and lays them out,
REM  without using sdkmanager (older sdkmanager needs Java 8 and often
REM  fails on JDK 17).
REM
REM  Result:  <this folder>\ng-build\android-sdk\{platforms\android-34,
REM                                              build-tools\34.0.0,
REM                                              platform-tools,
REM                                              licenses}
REM
REM  Proxy: set NG_PROXY_HOST and NG_PROXY_PORT before running.
REM =====================================================================

set "HERE=%~dp0"
set "AUTO="
if /i "%~1"=="/auto" set "AUTO=1"
set "ROOT=%HERE%ng-build"
set "SDK=%ROOT%\android-sdk"

if not exist "%ROOT%" mkdir "%ROOT%"

if defined NG_PROXY_HOST if defined NG_PROXY_PORT (
  set "PS_PROXY=-Proxy http://%NG_PROXY_HOST%:%NG_PROXY_PORT%"
  echo       Proxy: %NG_PROXY_HOST%:%NG_PROXY_PORT%
) else (
  set "PS_PROXY="
  echo       No proxy set. If downloads fail, set NG_PROXY_HOST / NG_PROXY_PORT.
)

echo ==========================================================
echo   Fetching Android SDK parts into:
echo     %SDK%
echo ==========================================================
echo.

set "OKALL=1"

call :need_platform
echo.
call :need_buildtools
echo.
call :need_platformtools

if not "%OKALL%"=="1" (
  echo.
  echo [X] Some parts could not be downloaded.
  echo     Turn on the VPN, then run this file again - finished parts are kept.
  if not defined AUTO pause
  exit /b 1
)

REM ---------------- licenses ----------------
echo Writing SDK license acceptance...
if not exist "%SDK%\licenses" mkdir "%SDK%\licenses"
> "%SDK%\licenses\android-sdk-license" echo 24333f8a63b6825ea9c5514f83c2829b004d1fee
>> "%SDK%\licenses\android-sdk-license" echo 84831b9409646a918e30573bab4c9c91346d8abd
> "%SDK%\licenses\android-sdk-preview-license" echo 84831b9409646a918e30573bab4c9c91346d8abd
echo       done

REM ---------------- point the project at it ----------------
set "PROJ=%HERE%"
if exist "%HERE%settings.gradle.kts" set "PROJ=%HERE:~0,-1%"
if not exist "%PROJ%\settings.gradle.kts" (
  echo [X] Project folder not found next to this file.
  echo     Run this from inside the netgozar-android folder.
  if not defined AUTO pause
  exit /b 1
)
set "SDK_FWD=%SDK:\=/%"
> "%PROJ%\local.properties" echo sdk.dir=%SDK_FWD%
> "%ROOT%\sdk-path.txt" echo %SDK%
echo.
echo       local.properties written: sdk.dir=%SDK_FWD%

echo.
echo ==========================================================
echo   SDK is ready. Now build the APK with:
echo     build-now.bat
echo ==========================================================
if not defined AUTO pause
exit /b 0

REM =====================================================================
:need_platform
if exist "%SDK%\platforms\android-34\android.jar" (
  echo [1/3] platform 34 already present
  exit /b 0
)
echo [1/3] downloading Android SDK Platform 34 (about 60 MB)...
for %%N in (platform-34_r05 platform-34_r04 platform-34_r03 platform-34_r02 platform-34) do (
  if not exist "%SDK%\platforms\android-34\android.jar" (
    del /q "%ROOT%\p.zip" 2>nul
    powershell -NoProfile -ExecutionPolicy Bypass -Command ^
      "$ProgressPreference='SilentlyContinue';" ^
      "try { Invoke-WebRequest %PS_PROXY% -Uri 'https://dl.google.com/android/repository/%%N.zip' -OutFile '%ROOT%\p.zip' -UseBasicParsing -ErrorAction Stop; exit 0 } catch { exit 1 }"
    if not errorlevel 1 (
      if not exist "%SDK%\platforms" mkdir "%SDK%\platforms"
      if exist "%ROOT%\ptmp" rmdir /s /q "%ROOT%\ptmp"
      powershell -NoProfile -ExecutionPolicy Bypass -Command ^
        "Expand-Archive -LiteralPath '%ROOT%\p.zip' -DestinationPath '%ROOT%\ptmp' -Force"
      if exist "%SDK%\platforms\android-34" rmdir /s /q "%SDK%\platforms\android-34"
      for /d %%X in ("%ROOT%\ptmp\*") do if not exist "%SDK%\platforms\android-34" move "%%~X" "%SDK%\platforms\android-34" >nul 2>&1
      rmdir /s /q "%ROOT%\ptmp" 2>nul
      del /q "%ROOT%\p.zip" 2>nul
    )
  )
)
if exist "%SDK%\platforms\android-34\android.jar" (
  echo       platform 34: OK
  exit /b 0
)
set "OKALL=0"
echo       platform 34: FAILED
exit /b 1

:need_buildtools
if exist "%SDK%\build-tools\34.0.0" (
  echo [2/3] build-tools 34 already present
  exit /b 0
)
echo [2/3] downloading build-tools 34.0.0 (about 60 MB)...
for %%N in (build-tools_r34-windows build-tools_r34.0.0-windows) do (
  if not exist "%SDK%\build-tools\34.0.0" (
    del /q "%ROOT%\b.zip" 2>nul
    powershell -NoProfile -ExecutionPolicy Bypass -Command ^
      "$ProgressPreference='SilentlyContinue';" ^
      "try { Invoke-WebRequest %PS_PROXY% -Uri 'https://dl.google.com/android/repository/%%N.zip' -OutFile '%ROOT%\b.zip' -UseBasicParsing -ErrorAction Stop; exit 0 } catch { exit 1 }"
    if not errorlevel 1 (
      if not exist "%SDK%\build-tools" mkdir "%SDK%\build-tools"
      if exist "%ROOT%\btmp" rmdir /s /q "%ROOT%\btmp"
      powershell -NoProfile -ExecutionPolicy Bypass -Command ^
        "Expand-Archive -LiteralPath '%ROOT%\b.zip' -DestinationPath '%ROOT%\btmp' -Force"
      for /d %%X in ("%ROOT%\btmp\*") do if not exist "%SDK%\build-tools\34.0.0" move "%%~X" "%SDK%\build-tools\34.0.0" >nul 2>&1
      rmdir /s /q "%ROOT%\btmp" 2>nul
      del /q "%ROOT%\b.zip" 2>nul
    )
  )
)
if exist "%SDK%\build-tools\34.0.0" (
  echo       build-tools 34: OK
  exit /b 0
)
set "OKALL=0"
echo       build-tools 34: FAILED
exit /b 1

:need_platformtools
if exist "%SDK%\platform-tools\adb.exe" (
  echo [3/3] platform-tools already present
  exit /b 0
)
echo [3/3] downloading platform-tools (about 15 MB)...
del /q "%ROOT%\t.zip" 2>nul
powershell -NoProfile -ExecutionPolicy Bypass -Command ^
  "$ProgressPreference='SilentlyContinue';" ^
  "try { Invoke-WebRequest %PS_PROXY% -Uri 'https://dl.google.com/android/repository/platform-tools-latest-windows.zip' -OutFile '%ROOT%\t.zip' -UseBasicParsing -ErrorAction Stop; exit 0 } catch { exit 1 }"
if not errorlevel 1 (
  if not exist "%SDK%\platform-tools" mkdir "%SDK%\platform-tools"
  if exist "%ROOT%\ttmp" rmdir /s /q "%ROOT%\ttmp"
  powershell -NoProfile -ExecutionPolicy Bypass -Command ^
    "Expand-Archive -LiteralPath '%ROOT%\t.zip' -DestinationPath '%ROOT%\ttmp' -Force"
  xcopy /e /i /y "%ROOT%\ttmp\platform-tools\*" "%SDK%\platform-tools\" >nul 2>&1
  rmdir /s /q "%ROOT%\ttmp" 2>nul
  del /q "%ROOT%\t.zip" 2>nul
)
if exist "%SDK%\platform-tools\adb.exe" (
  echo       platform-tools: OK
  exit /b 0
)
echo       platform-tools: FAILED
exit /b 1
