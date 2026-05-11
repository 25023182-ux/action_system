@echo off
REM Complete test script for AuctionHub client exe build and test

echo.
echo ===== Step 1: Clean and Build =====
cd C:\Users\admin\IdeaProjects\fix-main
call .\mvnw.cmd clean package jpackage:jpackage

if %ERRORLEVEL% NEQ 0 (
    echo.
    echo ERROR: Maven build failed!
    pause
    exit /b 1
)

echo.
echo Build successful!
echo.

REM Check if dist folder exists
if not exist "target\dist\AuctionHub" (
    echo ERROR: target\dist\AuctionHub folder not found!
    pause
    exit /b 1
)

echo.
echo ===== Step 2: Copy client-config.properties =====
copy client-config.properties target\dist\AuctionHub\
if %ERRORLEVEL% NEQ 0 (
    echo ERROR: Failed to copy client-config.properties!
    pause
    exit /b 1
)
echo Config file copied successfully.

echo.
echo ===== Step 3: Show config content =====
echo Contents of target\dist\AuctionHub\client-config.properties:
echo.
type target\dist\AuctionHub\client-config.properties
echo.

echo.
echo ===== Step 4: Ready to test exe =====
echo.
echo Running: cd target\dist\AuctionHub && AuctionHub.exe
echo.
echo Expected console output:
echo   [ClientConfig] Loaded api.base.url from ...
echo   [ApiClient] BASE_URL = https://your-public-domain.com/api
echo   [ClientConfig] Loaded ws.url from ...
echo   [RealtimeClient] WS_URL = wss://your-public-domain.com
echo   Connected to WebSocket: wss://your-public-domain.com
echo.
echo If you see "localhost" in the output, the config file was not found.
echo.

cd target\dist\AuctionHub
AuctionHub.exe

pause

