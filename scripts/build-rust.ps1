<#
.SYNOPSIS
    Builds Sora OS Rust Core (sora_core) for Android ARM64 using cargo-ndk
    and places libsora_core.so into android/app/src/main/jniLibs/arm64-v8a/.
#>
param(
    [string]$NdkPath = "",
    [ValidateSet("debug","release")]
    [string]$Profile = "release"
)

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$rustDir = Join-Path $root "rust-core"
$jniLibs = Join-Path $root "android\app\src\main\jniLibs"

$env:Path = "$env:USERPROFILE\.cargo\bin;$env:Path"

if (-not $NdkPath) {
    foreach ($candidate in @(
        $env:ANDROID_NDK_HOME,
        $env:NDK_HOME,
        "D:\Dev\android-ndk\android-ndk-r27c",
        "C:\Users\ASUS\AppData\Local\Android\Sdk\ndk\27.2.12479018"
    )) {
        if ($candidate -and (Test-Path $candidate)) {
            $NdkPath = $candidate
            break
        }
    }
}

if (-not $NdkPath -or -not (Test-Path $NdkPath)) {
    throw "Android NDK not found. Pass -NdkPath or set ANDROID_NDK_HOME."
}

$env:ANDROID_NDK_HOME = $NdkPath
Write-Host "Building sora_core ($Profile, arm64-v8a) with NDK: $NdkPath" -ForegroundColor Cyan

Push-Location $rustDir
try {
    if ($Profile -eq "release") {
        cargo ndk -t arm64-v8a -o "$jniLibs" build --release
    } else {
        cargo ndk -t arm64-v8a -o "$jniLibs" build
    }
    if ($LASTEXITCODE -ne 0) {
        throw "cargo ndk build failed with exit code $LASTEXITCODE"
    }
} finally {
    Pop-Location
}

$soPath = Join-Path $jniLibs "arm64-v8a\libsora_core.so"
if (Test-Path $soPath) {
    $sizeKB = [math]::Round((Get-Item $soPath).Length / 1KB, 1)
    Write-Host "OK: $soPath ($sizeKB KB)" -ForegroundColor Green
} else {
    throw "Expected native library not found at $soPath"
}
