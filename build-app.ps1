# Build AuctionHub Executable using jpackage (after mvn clean package)
# Prerequisites:
#   - Run: mvn clean package -DskipTests  (this copies dependencies to target/lib)
#   - JAVA_HOME must be set to Java 21 or later
#   - jpackage tool available from JDK 21+

param(
    [string]$JavaHome = $env:JAVA_HOME,
    [string]$ProjectDir = (Get-Location).Path,
    [string]$AppName = "AuctionHub",
    [string]$AppVersion = "1.0.0"
)

# Setup
if (-not $JavaHome) {
    Write-Host "ERROR: JAVA_HOME not set. Please set it to JDK 21+ path." -ForegroundColor Red
    exit 1
}

$JPackageTool = "$JavaHome\bin\jpackage.exe"
if (-not (Test-Path $JPackageTool)) {
    Write-Host "ERROR: jpackage not found at $JPackageTool" -ForegroundColor Red
    exit 1
}

$TargetDir = Join-Path $ProjectDir "target"
$DistDir = Join-Path $TargetDir "dist"
$LibDir = Join-Path $TargetDir "lib"
$ClassesDir = Join-Path $TargetDir "classes"
$JarFile = Join-Path $TargetDir "auction-system-1.0.0-SNAPSHOT.jar"
$ConfigFile = Join-Path $ProjectDir "client-config.properties"

Write-Host "========================================" -ForegroundColor Green
Write-Host "Building AuctionHub Executable" -ForegroundColor Green
Write-Host "========================================" -ForegroundColor Green
Write-Host "Java Home: $JavaHome"
Write-Host "Project Dir: $ProjectDir"
Write-Host "Artifact: $JarFile"
Write-Host "Libraries: $LibDir"
Write-Host ""

# Check prerequisites
if (-not (Test-Path $JarFile)) {
    Write-Host "ERROR: JAR file not found at $JarFile" -ForegroundColor Red
    Write-Host "Please run: mvn clean package -DskipTests" -ForegroundColor Yellow
    exit 1
}

if (-not (Test-Path $LibDir)) {
    Write-Host "ERROR: Libraries folder not found at $LibDir" -ForegroundColor Red
    Write-Host "Make sure maven-dependency-plugin copied files." -ForegroundColor Yellow
    exit 1
}

# Clean old distribution
if (Test-Path $DistDir) {
    Write-Host "Removing old dist folder..." -ForegroundColor Cyan
    Remove-Item -Recurse -Force $DistDir -ErrorAction SilentlyContinue
}

# Run jpackage
Write-Host "Running jpackage..." -ForegroundColor Cyan
$JpackageArgs = @(
    "--type", "app-image",
    "--name", $AppName,
    "--app-version", $AppVersion,
    "--vendor", "AuctionHub Project",
    "--main-class", "app.MainApp",
    "--input", $TargetDir,
    "--dest", $DistDir,
    "--main-jar", "auction-system-1.0.0-SNAPSHOT.jar",
    "--java-options", '--add-opens java.base/java.lang=ALL-UNNAMED',
    "--java-options", '--add-opens java.base/java.util=ALL-UNNAMED'
)

& $JPackageTool $JpackageArgs
if ($LASTEXITCODE -ne 0) {
    Write-Host "ERROR: jpackage failed with exit code $LASTEXITCODE" -ForegroundColor Red
    exit 1
}

# Copy lib folder to app directory
$AppDir = Join-Path -Path (Join-Path -Path $DistDir -ChildPath $AppName) -ChildPath "app"
$AppLibDir = Join-Path -Path $AppDir -ChildPath "lib"

Write-Host "Copying libraries to app folder..." -ForegroundColor Cyan
if (-not (Test-Path $AppLibDir)) {
    New-Item -ItemType Directory -Path $AppLibDir -Force | Out-Null
}

Copy-Item -Path "$LibDir\*" -Destination $AppLibDir -Force
if ($LASTEXITCODE -ne 0) {
    Write-Host "ERROR: Failed to copy libraries" -ForegroundColor Red
    exit 1
}

# Copy client-config.properties to app folder
Write-Host "Copying client-config.properties..." -ForegroundColor Cyan
Copy-Item -Path $ConfigFile -Destination $AppDir -Force
if ($LASTEXITCODE -ne 0) {
    Write-Host "WARNING: Failed to copy client-config.properties (may not be critical)" -ForegroundColor Yellow
}

# Create launcher script for Windows that sets classpath
$LauncherScript = Join-Path -Path $AppDir -ChildPath "_launch.bat"
$JarPath = Join-Path -Path $AppDir -ChildPath "auction-system-1.0.0-SNAPSHOT.jar"
$LibPath = Join-Path -Path $AppDir -ChildPath "lib"

Write-Host "Creating launcher script..." -ForegroundColor Cyan
$LauncherContent = @"
@echo off
REM AuctionHub Launcher - sets classpath to include lib folder
setlocal enabledelayedexpansion

set JAVA_HOME=$JavaHome
set APP_DIR=%~dp0
set MAIN_JAR=%APP_DIR%auction-system-1.0.0-SNAPSHOT.jar
set LIB_DIR=%APP_DIR%lib

REM Build classpath
set CLASSPATH=%MAIN_JAR%
for /r "%LIB_DIR%" %%F in (*.jar) do (
    set CLASSPATH=!CLASSPATH!;%%F
)

REM Run with classpath
"%JAVA_HOME%\bin\java.exe" ^
    --add-opens java.base/java.lang=ALL-UNNAMED ^
    --add-opens java.base/java.util=ALL-UNNAMED ^
    -cp "%CLASSPATH%" ^
    app.MainApp

endlocal
"@

# Write launcher (optional - for debugging, exe should work as-is)
#$LauncherContent | Out-File -FilePath $LauncherScript -Encoding ASCII -Force

Write-Host ""
Write-Host "========================================" -ForegroundColor Green
Write-Host "Build Complete!" -ForegroundColor Green
Write-Host "========================================" -ForegroundColor Green
Write-Host ""
Write-Host "Executable: $(Join-Path -Path $DistDir -ChildPath $AppName)"
Write-Host ""
Write-Host "To run the application:" -ForegroundColor Cyan
Write-Host "  cd $(Join-Path -Path $DistDir -ChildPath $AppName)"
Write-Host "  .\$AppName.exe"
Write-Host ""
Write-Host "Configuration:" -ForegroundColor Cyan
Write-Host "  - Client config: $(Join-Path -Path $AppDir -ChildPath 'client-config.properties')"
Write-Host "  - Libraries: $(Join-Path -Path $AppDir -ChildPath 'lib')"
Write-Host "  - Main JAR: $(Join-Path -Path $AppDir -ChildPath 'auction-system-1.0.0-SNAPSHOT.jar')"
Write-Host ""
Write-Host "Notes:" -ForegroundColor Yellow
Write-Host "  - Ensure server is running on http://localhost:8080"
Write-Host "  - WebSocket server must be on ws://localhost:8081"
Write-Host "  - To change API/WS URLs, edit client-config.properties before running exe"
Write-Host ""

