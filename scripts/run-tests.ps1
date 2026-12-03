<#
.SYNOPSIS
    Runs all Dead Zone automated tests (headless; no Maven needed).

.DESCRIPTION
    Compiles the game and the test suites in src\test\java, then runs each suite in its own JVM.
    Tests use a SEPARATE preferences node (-Ddeadzone.test=1), so your real settings, profile,
    leaderboard and achievements are never touched. Screenshots from the UI tests are written to build\test-output.

.PARAMETER JavaFxDir
    Folder with the JavaFX *-win.jar files (default: the Maven cache in ~\.m2, else downloaded).

.PARAMETER Minutes
    Simulated minutes per difficulty for the StressTest (default 4; use 14 for a long soak).

.PARAMETER MaxHeapMb
    JVM heap for each suite (default 160).
#>
param(
    [string]$JavaFxDir = "",
    [int]$Minutes = 4,
    [int]$MaxHeapMb = 160
)

# "Continue": java/javac write notices to stderr, which PowerShell 5.1 would treat as errors; real failures are caught via exit codes below
$ErrorActionPreference = "Continue"
$root = Split-Path -Parent $PSScriptRoot
Set-Location $root

$ver = "21.0.5"
$jfx = @()
foreach ($m in @("base", "graphics", "controls", "media")) {
    $name = "javafx-$m-$ver-win.jar"
    $p = if ($JavaFxDir -ne "") { Join-Path $JavaFxDir $name } else { Join-Path $env:USERPROFILE ".m2\repository\org\openjfx\javafx-$m\$ver\$name" }
    if (-not (Test-Path $p)) {
        $cache = Join-Path $root "build\javafx"
        New-Item -ItemType Directory -Force $cache | Out-Null
        $p = Join-Path $cache $name
        if (-not (Test-Path $p)) {
            Invoke-WebRequest -Uri "https://repo1.maven.org/maven2/org/openjfx/javafx-$m/$ver/$name" -OutFile $p
        }
    }
    $jfx += $p
}
$cp = ($jfx -join ";")

$classes = Join-Path $root "build\test-classes"
if (Test-Path $classes) { Remove-Item -Recurse -Force $classes }
New-Item -ItemType Directory -Force $classes | Out-Null
$outDir = Join-Path $root "build\test-output"
New-Item -ItemType Directory -Force $outDir | Out-Null

Write-Host "Compiling game + tests..." -ForegroundColor Cyan
$main = Get-ChildItem -Recurse "src\main\java" -Filter *.java | ForEach-Object { $_.FullName }
$tests = Get-ChildItem -Recurse "src\test\java" -Filter *.java | ForEach-Object { $_.FullName }
& javac --release 21 -encoding UTF-8 -cp $cp -d $classes ($main + $tests)
if ($LASTEXITCODE -ne 0) { throw "Compilation failed" }
Copy-Item -Recurse -Force "src\main\resources\*" $classes

$suites = @("Phase1Test", "Phase2Test", "Phase3Test", "Phase5Test", "Phase6Test", "Phase7Test", "MapTest", "FixesTest", "CombatFxTest", "CampaignTest", "StageTest", "BossAiTest", "ObjectiveTest", "HudLayoutTest", "SaveCompatTest", "CharacterStatsTest", "CharacterSelectTest", "CosmeticsTest", "NewZombieTest", "StressTest")
$failed = @()
foreach ($s in $suites) {
    Write-Host ""
    Write-Host "=== $s ===" -ForegroundColor Cyan
    $javaArgs = @("-Ddeadzone.test=1", "-Dminutes=$Minutes", "-Xmx$($MaxHeapMb)m", "-XX:+UseSerialGC", "-cp", "$classes;$cp", "com.deadzone.$s", $outDir, "all")
    $lines = & java @javaArgs 2>&1 | Where-Object { $_ -notmatch "^WARNING|PlatformImpl" }
    $lines | Where-Object { $_ -match "FAIL|RESULT|^\s{2}" } | ForEach-Object { Write-Host $_ }
    if (-not ($lines | Where-Object { $_ -match "RESULT pass=\d+ fail=0" })) { $failed += $s }
}

# restart-persistence checks: write in one process, read in a fresh process
foreach ($s in @("Phase5Test", "Phase7Test", "CampaignTest", "ObjectiveTest", "SaveCompatTest", "CharacterSelectTest", "CosmeticsTest")) {
    Write-Host ""
    Write-Host "=== $s persistence across restart ===" -ForegroundColor Cyan
    & java "-Ddeadzone.test=1" "-Xmx128m" -cp "$classes;$cp" "com.deadzone.$s" $outDir write 2>&1 | Out-Null
    $r = & java "-Ddeadzone.test=1" "-Xmx128m" -cp "$classes;$cp" "com.deadzone.$s" $outDir read 2>&1 | Where-Object { $_ -match "PASS|FAIL" }
    $r | ForEach-Object { Write-Host $_ }
    if ($r -notmatch "PASS") { $failed += "$s-restart" }
}

Write-Host ""
if ($failed.Count -eq 0) {
    Write-Host "ALL TEST SUITES PASSED" -ForegroundColor Green
} else {
    Write-Host ("FAILED: " + ($failed -join ", ")) -ForegroundColor Red
    exit 1
}
