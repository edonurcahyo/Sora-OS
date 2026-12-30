<#
.SYNOPSIS
    Builds Sora OS debug APK and installs + launches it on a connected Android device via ADB.
#>
param(
    [string]$DeviceSerial = ""
)

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$androidDir = Join-Path $root "android"

$env:JAVA_HOME = "C:\Program Files\Java\jdk-17"
$env:ANDROID_HOME = "C:\Users\ASUS\AppData\Local\Android\Sdk"
$env:Path = "$env:JAVA_HOME\bin;$env:ANDROID_HOME\platform-tools;$env:Path"

Push-Location $androidDir
try {
    & "$androidDir\gradlew.bat" assembleDebug
    if ($LASTEXITCODE -ne 0) {
        throw "Gradle build failed with exit code $LASTEXITCODE"
    }
} finally {
    Pop-Location
}

$apk = Join-Path $androidDir "app\build\outputs\apk\debug\app-debug.apk"
if (-not (Test-Path $apk)) {
    throw "APK not found: $apk"
}

$adbArgs = @()
if ($DeviceSerial) { $adbArgs += @("-s", $DeviceSerial) }

Write-Host "Installing $apk ..." -ForegroundColor Cyan
& adb @adbArgs install -r "$apk"
if ($LASTEXITCODE -ne 0) { throw "adb install failed" }

Write-Host "Launching Sora OS ..." -ForegroundColor Green
& adb @adbArgs shell am start -n "com.soraos.launcher/.MainActivity"
