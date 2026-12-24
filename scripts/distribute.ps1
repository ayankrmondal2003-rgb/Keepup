<#
.SYNOPSIS
  Builds Stoic's release APK and sends it to the "friends" testers with Firebase App Distribution.

.DESCRIPTION
  Steps, stopping at the first problem:
    1. Uses Android Studio's own Java when JAVA_HOME isn't set.
    2. Stops if git has uncommitted changes, so every build sent out matches a commit.
    3. Runs the unit tests, then builds the release APK (R8, signed with the key in
       keystore.properties, or with this PC's Android debug key when that file doesn't exist).
    4. Shows the APK's version and signing certificate, then asks you to type "yes".
    5. Uploads the APK with the Firebase CLI to the tester group "friends", with your release notes.

  Nothing is uploaded without the "yes". See docs/app-distribution.md.

.PARAMETER Notes
  The release notes testers see. Without it the script asks for them.

.PARAMETER DryRun
  Does steps 1, 3 and 4 but uploads nothing. Uncommitted changes then only give a warning.

.EXAMPLE
  powershell -ExecutionPolicy Bypass -File scripts\distribute.ps1 -Notes "Notifications for cheers and nudges."
#>
param(
    [string]$Notes = "",
    [switch]$DryRun
)

$ErrorActionPreference = "Stop"

# Every path below is relative to the repo root (the folder above scripts\).
$root = Split-Path -Parent $PSScriptRoot
Set-Location $root

$project = "stoic-9a515"
$group = "friends"
$packageName = "com.ayan.keepup"
$apk = Join-Path $root "app\build\outputs\apk\release\app-release.apk"

function Stop-Script([string]$message) {
    Write-Host ""
    Write-Host "Stopped: $message" -ForegroundColor Red
    exit 1
}

function Write-Step([string]$message) {
    Write-Host ""
    Write-Host "== $message" -ForegroundColor Cyan
}

# 1. Java: Gradle needs a JDK. Android Studio ships one (the "jbr" folder).
if (-not $env:JAVA_HOME) {
    $studioJava = "C:\Program Files\Android\Android Studio\jbr"
    if (-not (Test-Path "$studioJava\bin\java.exe")) {
        Stop-Script "JAVA_HOME isn't set and Android Studio's Java isn't at $studioJava."
    }
    $env:JAVA_HOME = $studioJava
    Write-Host "Using Android Studio's Java: $studioJava"
}

# The Firebase app ID comes from google-services.json (gitignored; see docs/firebase-setup.md).
$servicesFile = Join-Path $root "app\google-services.json"
if (-not (Test-Path $servicesFile)) {
    Stop-Script "app\google-services.json is missing. Download it from the Firebase console first."
}
$services = Get-Content $servicesFile -Raw | ConvertFrom-Json
$client = $services.client |
    Where-Object { $_.client_info.android_client_info.package_name -eq $packageName } |
    Select-Object -First 1
if ($null -eq $client) {
    Stop-Script "google-services.json has no Android app for $packageName."
}
$appId = $client.client_info.mobilesdk_app_id

# Android SDK tools (aapt2 reads the version, apksigner the signature), from local.properties.
$sdk = $env:ANDROID_HOME
$localProperties = Join-Path $root "local.properties"
if (-not $sdk -and (Test-Path $localProperties)) {
    $line = Get-Content $localProperties | Where-Object { $_ -like "sdk.dir=*" } | Select-Object -First 1
    if ($line) {
        # local.properties escapes ":" and "\" ("C\:\\Users\\..."); undo that.
        $sdk = $line.Substring(8).Replace("\:", ":").Replace("\\", "\")
    }
}
if (-not $sdk -or -not (Test-Path "$sdk\build-tools")) {
    Stop-Script "Can't find the Android SDK (set ANDROID_HOME or sdk.dir in local.properties)."
}
$buildTools = Get-ChildItem "$sdk\build-tools" -Directory |
    Sort-Object { [version]($_.Name -replace "[^0-9.].*$", "") } |
    Select-Object -Last 1
$aapt2 = Join-Path $buildTools.FullName "aapt2.exe"
$apksigner = Join-Path $buildTools.FullName "apksigner.bat"

# 2. Only committed code goes out.
Write-Step "Checking for uncommitted changes"
$changes = git status --porcelain
if ($LASTEXITCODE -ne 0) {
    Stop-Script "git status failed."
}
if ($changes) {
    $changes | Select-Object -First 15 | ForEach-Object { Write-Host "  $_" }
    if ($DryRun) {
        Write-Host "Uncommitted changes (allowed in a dry run; a real upload stops here)." -ForegroundColor Yellow
    } else {
        Stop-Script "commit your changes first, so the build testers get matches a commit."
    }
} else {
    Write-Host "Clean: building commit $(git rev-parse --short HEAD)."
}

# 3. Tests, then the release build. The release build also uploads the R8 mapping file to
# Crashlytics, so crash reports from testers show real class names (needs the internet).
Write-Step "Running the unit tests"
& .\gradlew.bat testDebugUnitTest --console=plain
if ($LASTEXITCODE -ne 0) {
    Stop-Script "the unit tests failed."
}

Write-Step "Building the release APK"
& .\gradlew.bat assembleRelease --console=plain
if ($LASTEXITCODE -ne 0) {
    Stop-Script "the release build failed."
}
if (-not (Test-Path $apk)) {
    Stop-Script "the build finished but $apk isn't there."
}

# 4. Show what would go out.
Write-Step "What testers would get"
$badging = & $aapt2 dump badging $apk | Select-Object -First 1
if ($badging -notmatch "name='([^']+)' versionCode='([^']+)' versionName='([^']+)'") {
    Stop-Script "couldn't read the APK's version ($badging)."
}
$apkPackage = $Matches[1]
$versionCode = $Matches[2]
$versionName = $Matches[3]
if ($apkPackage -ne $packageName) {
    Stop-Script "the APK is $apkPackage, not $packageName."
}

$certificate = & $apksigner verify --print-certs $apk
if ($LASTEXITCODE -ne 0) {
    Stop-Script "the APK's signature doesn't verify."
}
$signerName = ($certificate | Where-Object { $_ -match "certificate DN:" } | Select-Object -First 1) -replace "^.*DN: ", ""
$signerSha256 = ($certificate | Where-Object { $_ -match "certificate SHA-256 digest:" } | Select-Object -First 1) -replace "^.*digest: ", ""
$sizeMb = "{0:N1}" -f ((Get-Item $apk).Length / 1MB)

Write-Host "  App:          Stoic ($apkPackage)"
Write-Host "  Version:      $versionName ($versionCode)"
Write-Host "  File:         $apk ($sizeMb MB)"
Write-Host "  Signed by:    $signerName"
Write-Host "  SHA-256:      $signerSha256"
if ($signerName -like "*Android Debug*") {
    Write-Host "                (this PC's Android debug key: fine for App Distribution, never for Play;" -ForegroundColor Yellow
    Write-Host "                 testers can only update while every build is signed with this same key)" -ForegroundColor Yellow
}
Write-Host "  Firebase app: $appId"
Write-Host "  Testers:      the App Distribution group '$group' (project $project)"

if ($DryRun) {
    Write-Host ""
    Write-Host "Dry run: nothing uploaded." -ForegroundColor Green
    exit 0
}

if (-not $Notes) {
    Write-Host ""
    $Notes = Read-Host "Release notes for testers (Enter for 'Stoic $versionName')"
    if (-not $Notes) {
        $Notes = "Stoic $versionName"
    }
}
Write-Host "  Notes:        $Notes"

Write-Host ""
$answer = Read-Host "Upload Stoic $versionName ($versionCode) to the '$group' testers? Type yes to upload"
if ($answer -ne "yes") {
    Stop-Script "nothing uploaded."
}

# 5. Upload. firebase.cmd: the npm launcher that works whatever PowerShell's script policy is.
Write-Step "Uploading to App Distribution"
& firebase.cmd appdistribution:distribute $apk --app $appId --groups $group --release-notes $Notes --project $project
if ($LASTEXITCODE -ne 0) {
    Stop-Script "the upload failed (logged in? try: firebase login)."
}

Write-Host ""
Write-Host "Sent Stoic $versionName ($versionCode) to '$group'. They get an email from Firebase." -ForegroundColor Green
