<#
.SYNOPSIS
    Dead Zone: builds a ready-to-share Windows release (no Maven needed).

.DESCRIPTION
    1. compiles the game with javac
    2. packs it into build\input\DeadZone.jar (+ the JavaFX libraries)
    3. runs jpackage to create dist\DeadZone\  (a folder with DeadZone.exe and its OWN bundled Java runtime,
       so the people you share it with do NOT need to install Java)
    4. zips it to dist\DeadZone-windows.zip   <- this is the file you send to other people
    5. (optional, -Installer) also makes a Windows installer (.exe) if the WiX Toolset is installed

.PARAMETER JavaFxDir
    Folder that contains the JavaFX jars (javafx-base/graphics/controls/media *-win.jar).
    If omitted: looked up in ~\.m2 (Maven cache), otherwise downloaded from Maven Central.

.PARAMETER Version
    Version text used for the app and the zip name (default 1.0.0).

.EXAMPLE
    powershell -ExecutionPolicy Bypass -File scripts\build-release.ps1
    powershell -ExecutionPolicy Bypass -File scripts\build-release.ps1 -Version 1.2.0 -Installer
#>
param(
    [string]$JavaFxDir = "",
    [string]$Version = "1.0.0",
    [switch]$Installer
)

# "Continue": java/javac write notices to stderr, which PowerShell 5.1 would treat as errors; real failures are caught via exit codes below
$ErrorActionPreference = "Continue"
$root = Split-Path -Parent $PSScriptRoot
Set-Location $root

$JavaFxVersion = "21.0.5"
$modules = @("base", "graphics", "controls", "media")

function Step($text) { Write-Host ""; Write-Host "==> $text" -ForegroundColor Cyan }

# ---------------------------------------------------------------- 0. tools
Step "Checking the JDK (needs JDK 21+ with jpackage)"
foreach ($tool in @("javac", "jar", "jpackage")) {
    if (-not (Get-Command $tool -ErrorAction SilentlyContinue)) {
        throw "'$tool' not found. Install a JDK 21 or newer (e.g. Temurin) and make sure it is on PATH."
    }
}
& javac -version

# ---------------------------------------------------------------- 1. JavaFX jars
Step "Locating JavaFX $JavaFxVersion jars"
$jfx = @()
foreach ($m in $modules) {
    $name = "javafx-$m-$JavaFxVersion-win.jar"
    $found = $null
    if ($JavaFxDir -ne "") {
        $candidate = Join-Path $JavaFxDir $name
        if (Test-Path $candidate) { $found = $candidate }
    } else {
        $candidate = Join-Path $env:USERPROFILE ".m2\repository\org\openjfx\javafx-$m\$JavaFxVersion\$name"
        if (Test-Path $candidate) { $found = $candidate }
    }
    if (-not $found) {
        $cache = Join-Path $root "build\javafx"
        New-Item -ItemType Directory -Force $cache | Out-Null
        $found = Join-Path $cache $name
        if (-not (Test-Path $found)) {
            $url = "https://repo1.maven.org/maven2/org/openjfx/javafx-$m/$JavaFxVersion/$name"
            Write-Host "    downloading $url"
            Invoke-WebRequest -Uri $url -OutFile $found
        }
    }
    Write-Host "    $found"
    $jfx += $found
}

# ---------------------------------------------------------------- 2. compile
Step "Compiling"
$classes = Join-Path $root "build\classes"
if (Test-Path "build\classes") { Remove-Item -Recurse -Force "build\classes" }
New-Item -ItemType Directory -Force $classes | Out-Null
$sources = Get-ChildItem -Recurse -Path "src\main\java" -Filter *.java | ForEach-Object { $_.FullName }
$cp = ($jfx -join ";")
& javac --release 21 -encoding UTF-8 -cp $cp -d $classes $sources
if ($LASTEXITCODE -ne 0) { throw "Compilation failed" }
Copy-Item -Recurse -Force "src\main\resources\*" $classes

# ---------------------------------------------------------------- 3. jar
Step "Packing build\input\DeadZone.jar"
$input = Join-Path $root "build\input"
if (Test-Path $input) { Remove-Item -Recurse -Force $input }
New-Item -ItemType Directory -Force $input | Out-Null
& jar --create --file "$input\DeadZone.jar" --main-class com.deadzone.Launcher -C $classes .
if ($LASTEXITCODE -ne 0) { throw "jar failed" }
foreach ($j in $jfx) { Copy-Item $j $input }

# ---------------------------------------------------------------- 4. jpackage
Step "Creating the app with its own Java runtime (jpackage)"
$dist = Join-Path $root "dist"
if (Test-Path "$dist\DeadZone") { Remove-Item -Recurse -Force "$dist\DeadZone" }
New-Item -ItemType Directory -Force $dist | Out-Null
$common = @(
    "--name", "DeadZone",
    "--app-version", $Version,
    "--vendor", "Dead Zone",
    "--description", "Dead Zone - side-scrolling zombie survival game",
    "--input", $input,
    "--main-jar", "DeadZone.jar",
    "--main-class", "com.deadzone.Launcher",
    "--add-modules", "java.base,java.desktop,java.logging,java.prefs,java.xml,java.management,jdk.unsupported",
    "--java-options", "-Xmx512m",
    "--dest", $dist
)
& jpackage --type app-image @common
if ($LASTEXITCODE -ne 0) { throw "jpackage failed" }

# ---------------------------------------------------------------- 5. zip
Step "Zipping"
$zip = Join-Path $dist "DeadZone-$Version-windows.zip"
if (Test-Path $zip) { Remove-Item -Force $zip }
Compress-Archive -Path "$dist\DeadZone" -DestinationPath $zip
$mb = [math]::Round((Get-Item $zip).Length / 1MB, 1)

if ($Installer) {
    Step "Creating the Windows installer (needs the WiX Toolset 3.x/4.x on PATH)"
    & jpackage --type exe --win-menu --win-shortcut --win-dir-chooser @common
    if ($LASTEXITCODE -ne 0) { Write-Host "Installer step failed (is WiX installed?). The zip is still fine." -ForegroundColor Yellow }
}

Write-Host ""
Write-Host "DONE" -ForegroundColor Green
Write-Host "  Run it here :  $dist\DeadZone\DeadZone.exe"
Write-Host "  Share this  :  $zip  ($mb MB)"
