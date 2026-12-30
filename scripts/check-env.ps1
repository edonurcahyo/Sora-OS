<#
.SYNOPSIS
    Read-only Windows environment validator for Sora OS (Phase 1).
    Checks JDK, Android SDK/NDK, cmdline-tools, ADB, Rust, cargo-ndk,
    Android Rust targets, VS Code extensions, disk space, and device status.
#>

[CmdletBinding()]
param()

$ErrorActionPreference = 'SilentlyContinue'

function Write-Check {
    param(
        [string]$Label,
        [ValidateSet('OK','WARN','MISSING')]
        [string]$Status,
        [string]$Detail
    )
    $color = switch ($Status) {
        'OK'      { 'Green' }
        'WARN'    { 'Yellow' }
        'MISSING' { 'Red' }
    }
    Write-Host ("[{0,-7}] {1,-28} : {2}" -f $Status, $Label, $Detail) -ForegroundColor $color
}

function Get-EnvAny {
    param([string]$Name)
    foreach ($scope in @('Process','User','Machine')) {
        $v = [Environment]::GetEnvironmentVariable($Name, $scope)
        if ($v) { return $v }
    }
    return $null
}

Write-Host ""
Write-Host "=== Sora OS - Environment Check (Phase 1) ===" -ForegroundColor Cyan
Write-Host "Workspace : $PSScriptRoot\.."
Write-Host ""

# 1. Drives & RAM
$ram = Get-CimInstance Win32_OperatingSystem
if ($ram) {
    $totalGB = [math]::Round($ram.TotalVisibleMemorySize / 1MB, 1)
    $freeGB  = [math]::Round($ram.FreePhysicalMemory / 1MB, 1)
    $ramStatus = if ($totalGB -lt 12) { 'WARN' } else { 'OK' }
    Write-Check "RAM" $ramStatus "$freeGB GB free / $totalGB GB total (tune gradle -Xmx1536m if <= 8 GB)"
}

foreach ($drv in (Get-PSDrive -PSProvider FileSystem | Where-Object { $_.Free -ne $null })) {
    $free = [math]::Round($drv.Free / 1GB, 1)
    $status = if ($drv.Name -eq 'C' -and $free -lt 30) { 'WARN' } else { 'OK' }
    Write-Check "Drive $($drv.Name):" $status "$free GB free"
}

Write-Host ""
Write-Host "--- Core Tools ---" -ForegroundColor Cyan

# 2. Git & VS Code
$gitCmd = Get-Command git
if ($gitCmd) {
    Write-Check "Git" 'OK' (& git --version)
} else {
    Write-Check "Git" 'MISSING' "Install Git for Windows"
}

$codeCmd = Get-Command code
if ($codeCmd) {
    Write-Check "VS Code CLI" 'OK' $codeCmd.Source
    $exts = & code --list-extensions 2>$null
    $neededExts = @('rust-lang.rust-analyzer','vscjava.vscode-gradle','redhat.java')
    foreach ($ext in $neededExts) {
        if ($exts -contains $ext) {
            Write-Check "  Ext $ext" 'OK' "Installed"
        } else {
            Write-Check "  Ext $ext" 'MISSING' "code --install-extension $ext"
        }
    }
} else {
    Write-Check "VS Code CLI" 'MISSING' "Enable 'code' in PATH"
}

Write-Host ""
Write-Host "--- Java / Gradle ---" -ForegroundColor Cyan

# 3. Java JDK & JAVA_HOME
$javaHome = Get-EnvAny 'JAVA_HOME'
if ($javaHome -and (Test-Path "$javaHome\bin\java.exe")) {
    Write-Check "JAVA_HOME" 'OK' $javaHome
} else {
    $jdkCandidates = @('C:\Program Files\Java\jdk-17','C:\Program Files\Java\jdk-21') | Where-Object { Test-Path $_ }
    if ($jdkCandidates.Count -gt 0) {
        Write-Check "JAVA_HOME" 'WARN' "Unset (found: $($jdkCandidates -join ', ') - recommend setting jdk-17)"
    } else {
        Write-Check "JAVA_HOME" 'MISSING' "Install JDK 17 (Eclipse Temurin / Oracle)"
    }
}

$javaCmd = Get-Command java
if ($javaCmd) {
    $jVer = (cmd /c "java -version 2>&1" | Select-Object -First 1) -join ''
    Write-Check "java (PATH)" 'OK' "$jVer ($($javaCmd.Source))"
} else {
    Write-Check "java (PATH)" 'MISSING' "java not found in PATH"
}

Write-Host ""
Write-Host "--- Android SDK / NDK / ADB ---" -ForegroundColor Cyan

# 4. Android SDK
$androidRoot = Get-EnvAny 'ANDROID_HOME'
if (-not $androidRoot) { $androidRoot = Get-EnvAny 'ANDROID_SDK_ROOT' }
if ($androidRoot -and (Test-Path $androidRoot)) {
    Write-Check "Android SDK Root" 'OK' $androidRoot
    if (-not (Get-EnvAny 'ANDROID_HOME')) {
        Write-Check "ANDROID_HOME" 'WARN' "Unset (only ANDROID_SDK_ROOT is set; recommend setting ANDROID_HOME too)"
    }
    $platforms = Get-ChildItem "$androidRoot\platforms" -Directory -ErrorAction SilentlyContinue | Select-Object -ExpandProperty Name
    Write-Check "SDK Platforms" $(if ($platforms) { 'OK' } else { 'MISSING' }) ($platforms -join ', ')

    $bt = Get-ChildItem "$androidRoot\build-tools" -Directory -ErrorAction SilentlyContinue | Select-Object -ExpandProperty Name
    Write-Check "SDK Build-Tools" $(if ($bt) { 'OK' } else { 'MISSING' }) ($bt -join ', ')

    $cmdline = Test-Path "$androidRoot\cmdline-tools\latest\bin\sdkmanager.bat"
    if ($cmdline) {
        Write-Check "cmdline-tools" 'OK' "$androidRoot\cmdline-tools\latest\bin\sdkmanager.bat"
    } else {
        Write-Check "cmdline-tools" 'MISSING' "Download Android command-line tools -> $androidRoot\cmdline-tools\latest"
    }

    $ndkRoot = Get-EnvAny 'ANDROID_NDK_HOME'
    if (-not $ndkRoot) { $ndkRoot = Get-EnvAny 'NDK_HOME' }
    $ndkDirs = Get-ChildItem "$androidRoot\ndk" -Directory -ErrorAction SilentlyContinue | Select-Object -ExpandProperty FullName
    if ($ndkRoot -and (Test-Path $ndkRoot)) {
        Write-Check "Android NDK" 'OK' $ndkRoot
    } elseif ($ndkDirs) {
        Write-Check "Android NDK" 'WARN' "Found ($($ndkDirs -join ', ')) but ANDROID_NDK_HOME is unset"
    } else {
        Write-Check "Android NDK" 'MISSING' "Install via: sdkmanager `"ndk;27.2.12479018`" (or latest LTS r26/r27)"
    }
} else {
    Write-Check "Android SDK Root" 'MISSING' "Set ANDROID_HOME / ANDROID_SDK_ROOT"
}

$adbCmds = Get-Command adb -All -ErrorAction SilentlyContinue
if ($adbCmds) {
    $firstAdb = $adbCmds[0].Source
    $sdkAdb = if ($androidRoot) { "$androidRoot\platform-tools\adb.exe" } else { $null }
    if ($sdkAdb -and ($firstAdb -ne $sdkAdb) -and (Test-Path $sdkAdb)) {
        Write-Check "adb (PATH)" 'WARN' "Points to $firstAdb (prefer $sdkAdb to avoid version mismatch)"
    } else {
        Write-Check "adb (PATH)" 'OK' $firstAdb
    }
    $devLines = & adb devices | Select-Object -Skip 1 | Where-Object { $_.Trim() -ne '' }
    if ($devLines) {
        Write-Check "ADB Devices" 'OK' ($devLines -join ' | ')
    } else {
        Write-Check "ADB Devices" 'WARN' "No device attached (enable USB Debugging on Realme C25s)"
    }
} else {
    Write-Check "adb (PATH)" 'MISSING' "Add Android SDK platform-tools to PATH"
}

Write-Host ""
Write-Host "--- Rust Toolchain ---" -ForegroundColor Cyan

# 5. Rust / Cargo / cargo-ndk / Targets
$rustupHome = Get-EnvAny 'RUSTUP_HOME'
$cargoHome  = Get-EnvAny 'CARGO_HOME'
Write-Check "RUSTUP_HOME" $(if ($rustupHome) { 'OK' } else { 'WARN' }) $(if ($rustupHome) { $rustupHome } else { "Default (~/.rustup on C: - recommend D:\Dev\rustup)" })
Write-Check "CARGO_HOME"  $(if ($cargoHome)  { 'OK' } else { 'WARN' }) $(if ($cargoHome)  { $cargoHome }  else { "Default (~/.cargo on C: - recommend D:\Dev\cargo)" })

$rustcCmd = Get-Command rustc
if ($rustcCmd) {
    Write-Check "rustc" 'OK' (& rustc --version)
} else {
    Write-Check "rustc" 'MISSING' "Install via rustup-init.exe (https://rustup.rs/)"
}

$cargoCmd = Get-Command cargo
if ($cargoCmd) {
    Write-Check "cargo" 'OK' (& cargo --version)
} else {
    Write-Check "cargo" 'MISSING' "Installed alongside rustup"
}

$cargoNdk = Get-Command cargo-ndk
if ($cargoNdk) {
    Write-Check "cargo-ndk" 'OK' $cargoNdk.Source
} else {
    Write-Check "cargo-ndk" 'MISSING' "cargo install cargo-ndk"
}

$rustupCmd = Get-Command rustup
$requiredTargets = @('aarch64-linux-android','armv7-linux-androideabi','x86_64-linux-android')
if ($rustupCmd) {
    $installedTargets = & rustup target list --installed
    foreach ($t in $requiredTargets) {
        if ($installedTargets -contains $t) {
            Write-Check "  Target $t" 'OK' "Installed"
        } else {
            Write-Check "  Target $t" 'MISSING' "rustup target add $t"
        }
    }
} else {
    Write-Check "Rust Android Targets" 'MISSING' "Requires rustup first"
}

Write-Host ""
Write-Host "=== End of Check ===" -ForegroundColor Cyan
Write-Host ""
