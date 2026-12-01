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
  set "CURL_PROXY=--proxy http://%NG_PROXY_HOST%:%NG_PROXY_PORT%"
  set "PS_PROXY=-Proxy http://%NG_PROXY_HOST%:%NG_PROXY_PORT%"
  echo       Proxy: %NG_PROXY_HOST%:%NG_PROXY_PORT%
) else (
  set "CURL_PROXY="
  set "PS_PROXY="
  echo       No proxy set. If downloads fail, set NG_PROXY_HOST / NG_PROXY_PORT.
)

set "HAVE_CURL="
if exist "%SystemRoot%\System32\curl.exe" set "HAVE_CURL=1"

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
REM  :get  <url> <output-file>   ->  errorlevel 0 when the file arrived
REM =====================================================================
:get
set "GURL=%~1"
set "GOUT=%~2"
if exist "%GOUT%" del /q "%GOUT%" 2>nul

if defined HAVE_CURL (
  curl.exe -L --fail --show-error --silent %CURL_PROXY% --retry 2 --connect-timeout 20 -o "%GOUT%" "%GURL%"
  if not errorlevel 1 if exist "%GOUT%" exit /b 0
  if exist "%GOUT%" del /q "%GOUT%" 2>nul
  REM some VPN clients open a SOCKS port instead of an HTTP proxy
  if defined NG_PROXY_HOST if defined NG_PROXY_PORT (
    curl.exe -L --fail --show-error --silent --socks5-hostname %NG_PROXY_HOST%:%NG_PROXY_PORT% --retry 2 --connect-timeout 20 -o "%GOUT%" "%GURL%"
    if not errorlevel 1 if exist "%GOUT%" exit /b 0
    if exist "%GOUT%" del /q "%GOUT%" 2>nul
  )
)

REM Windows PowerShell 5.1 defaults to old TLS here, which dl.google.com refuses
powershell -NoProfile -ExecutionPolicy Bypass -Command ^
  "$ProgressPreference='SilentlyContinue';" ^
  "[Net.ServicePointManager]::SecurityProtocol=[Net.SecurityProtocolType]::Tls12;" ^
  "try { Invoke-WebRequest %PS_PROXY% -Uri '%GURL%' -OutFile '%GOUT%' -UseBasicParsing -ErrorAction Stop; exit 0 } catch { Write-Host ('        ' + $_.Exception.Message); exit 1 }"
if errorlevel 1 exit /b 1
if exist "%GOUT%" exit /b 0
exit /b 1

REM =====================================================================
REM  :unzip <zip> <destination>
REM =====================================================================
:unzip
if exist "%~2" rmdir /s /q "%~2" 2>nul
powershell -NoProfile -ExecutionPolicy Bypass -Command ^
  "$ProgressPreference='SilentlyContinue'; Expand-Archive -LiteralPath '%~1' -DestinationPath '%~2' -Force"
exit /b 0

REM =====================================================================
REM  :resolve <keyword>  -> writes the official archive url to ng-build\url.txt
REM =====================================================================
:resolve
> "%ROOT%\url.txt" type nul
powershell -NoProfile -ExecutionPolicy Bypass -Command ^
  "$ProgressPreference='SilentlyContinue';" ^
  "[Net.ServicePointManager]::SecurityProtocol=[Net.SecurityProtocolType]::Tls12;" ^
  "try {" ^
  "  [xml]$x = (Invoke-WebRequest %PS_PROXY% -Uri 'https://dl.google.com/android/repository/repository2-3.xml' -UseBasicParsing -ErrorAction Stop).Content;" ^
  "  $hit = $x.sdkRepository.remotePackage | Where-Object { $_.path -eq '%~1' };" ^
  "  if ($hit) { $u = $hit.archives.archive | Where-Object { $_.hostOs -eq 'windows' -or -not $_.hostOs } | Select-Object -First 1; if ($u.url) { Set-Content -LiteralPath '%ROOT%\url.txt' -Value ('https://dl.google.com/android/repository/' + $u.url) -Encoding ASCII } }" ^
  "} catch { }"
exit /b 0

REM =====================================================================
:need_platform
if exist "%SDK%\platforms\android-34\android.jar" (
  echo [1/3] platform 34 already present
  exit /b 0
)
if exist "%HERE%platform-34.zip" (
  echo [1/3] using the platform-34.zip you put next to this file
  copy /y "%HERE%platform-34.zip" "%ROOT%\p.zip" >nul
  call :place_platform
  if exist "%SDK%\platforms\android-34\android.jar" (
    echo       platform 34: OK
    exit /b 0
  )
)
echo [1/3] downloading Android SDK Platform 34, about 60 MB...
for %%N in (platform-34_r05 platform-34_r04 platform-34_r03 platform-34_r02 platform-34) do (
  if not exist "%SDK%\platforms\android-34\android.jar" (
    call :get "https://dl.google.com/android/repository/%%N.zip" "%ROOT%\p.zip"
    if not errorlevel 1 call :place_platform
  )
)
if not exist "%SDK%\platforms\android-34\android.jar" (
  echo       asking Google for the exact platform 34 address...
  call :resolve "platforms;android-34"
  if exist "%ROOT%\url.txt" for /f "usebackq delims=" %%U in ("%ROOT%\url.txt") do (
    if not exist "%SDK%\platforms\android-34\android.jar" (
      call :get "%%U" "%ROOT%\p.zip"
      if not errorlevel 1 call :place_platform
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

:place_platform
echo       unpacking platform 34...
call :unzip "%ROOT%\p.zip" "%ROOT%\ptmp"
if not exist "%SDK%\platforms" mkdir "%SDK%\platforms"
if exist "%SDK%\platforms\android-34" rmdir /s /q "%SDK%\platforms\android-34"
for /d %%X in ("%ROOT%\ptmp\*") do if not exist "%SDK%\platforms\android-34" move "%%~X" "%SDK%\platforms\android-34" >nul 2>&1
if not exist "%SDK%\platforms\android-34\android.jar" for %%J in ("%ROOT%\ptmp\android.jar") do if exist "%%~J" (
  mkdir "%SDK%\platforms\android-34" 2>nul
  xcopy /e /i /y "%ROOT%\ptmp\*" "%SDK%\platforms\android-34\" >nul 2>&1
)
rmdir /s /q "%ROOT%\ptmp" 2>nul
del /q "%ROOT%\p.zip" 2>nul
exit /b 0

REM =====================================================================
:need_buildtools
if exist "%SDK%\build-tools\34.0.0\aapt2.exe" (
  echo [2/3] build-tools 34 already present
  exit /b 0
)
for %%Z in ("%HERE%build-tools*.zip") do (
  if not exist "%SDK%\build-tools\34.0.0\aapt2.exe" if not "%%~nZ"=="build-tools*" (
    echo [2/3] using the build-tools zip you put next to this file
    copy /y "%%~fZ" "%ROOT%\b.zip" >nul
    call :place_buildtools
  )
)
if exist "%SDK%\build-tools\34.0.0\aapt2.exe" (
  echo       build-tools 34: OK
  exit /b 0
)
echo [2/3] downloading build-tools 34.0.0, about 60 MB...
for %%N in (build-tools_r34-windows build-tools_r34.0.0-windows) do (
  if not exist "%SDK%\build-tools\34.0.0\aapt2.exe" (
    call :get "https://dl.google.com/android/repository/%%N.zip" "%ROOT%\b.zip"
    if not errorlevel 1 call :place_buildtools
  )
)
if not exist "%SDK%\build-tools\34.0.0\aapt2.exe" (
  echo       asking Google for the exact build-tools 34 address...
  call :resolve "build-tools;34.0.0"
  if exist "%ROOT%\url.txt" for /f "usebackq delims=" %%U in ("%ROOT%\url.txt") do (
    if not exist "%SDK%\build-tools\34.0.0\aapt2.exe" (
      call :get "%%U" "%ROOT%\b.zip"
      if not errorlevel 1 call :place_buildtools
    )
  )
)
if exist "%SDK%\build-tools\34.0.0\aapt2.exe" (
  echo       build-tools 34: OK
  exit /b 0
)
set "OKALL=0"
echo       build-tools 34: FAILED
exit /b 1

:place_buildtools
echo       unpacking build-tools 34...
call :unzip "%ROOT%\b.zip" "%ROOT%\btmp"
if not exist "%SDK%\build-tools" mkdir "%SDK%\build-tools"
if exist "%SDK%\build-tools\34.0.0" rmdir /s /q "%SDK%\build-tools\34.0.0"
for /d %%X in ("%ROOT%\btmp\*") do if not exist "%SDK%\build-tools\34.0.0" move "%%~X" "%SDK%\build-tools\34.0.0" >nul 2>&1
if not exist "%SDK%\build-tools\34.0.0\aapt2.exe" if exist "%ROOT%\btmp\aapt2.exe" (
  mkdir "%SDK%\build-tools\34.0.0" 2>nul
  xcopy /e /i /y "%ROOT%\btmp\*" "%SDK%\build-tools\34.0.0\" >nul 2>&1
)
rmdir /s /q "%ROOT%\btmp" 2>nul
del /q "%ROOT%\b.zip" 2>nul
exit /b 0

REM =====================================================================
:need_platformtools
if exist "%SDK%\platform-tools\adb.exe" (
  echo [3/3] platform-tools already present
  exit /b 0
)
if exist "%HERE%platform-tools\adb.exe" (
  echo [3/3] using the platform-tools folder from the project
  if not exist "%SDK%\platform-tools" mkdir "%SDK%\platform-tools"
  xcopy /e /i /y "%HERE%platform-tools\*" "%SDK%\platform-tools\" >nul 2>&1
)
if exist "%SDK%\platform-tools\adb.exe" (
  echo       platform-tools: OK
  exit /b 0
)
echo [3/3] downloading platform-tools, about 15 MB...
call :get "https://dl.google.com/android/repository/platform-tools-latest-windows.zip" "%ROOT%\t.zip"
if not errorlevel 1 (
  echo       unpacking platform-tools...
  call :unzip "%ROOT%\t.zip" "%ROOT%\ttmp"
  if not exist "%SDK%\platform-tools" mkdir "%SDK%\platform-tools"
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
