param(
    [string]$TvIP = "",
    [ValidateSet("full", "build", "install", "push", "restart", "logs")]
    [string]$Action = "full",
    [string]$Profile = "dialog",
    [string]$ConfigPath = "$PSScriptRoot\tv-config.json"
)

# Explicit script-scope variable for TV IP
$script:TargetIP = $TvIP

# Load config
if (Test-Path $ConfigPath) {
    $config = Get-Content $ConfigPath | ConvertFrom-Json
    if (-not $script:TargetIP) { $script:TargetIP = $config.tvIp }
    $projectRoot = $config.projectRoot
    $apkRemotePath = $config.apkRemotePath
    $adbPort = $config.adbPort
} else {
    Write-Warning "Config no encontrado en $ConfigPath"
    $projectRoot = "C:\dev\tv-level"
}

if (-not $script:TargetIP) {
    $script:TargetIP = Read-Host "IP del TV (ej: 192.168.68.114)"
}
if ($script:TargetIP -notmatch ':\d+$') { $script:TargetIP = "$script:TargetIP:5555" }

$apkPath = "$projectRoot\app\build\outputs\apk\release\app-release.apk"
$keystore = "C:\Users\ezpes\OneDrive\Documentos\deepseek-harness\default-workspace\cleanyourtv-main\work\android-home\debug.keystore"

function Invoke-Build {
    Write-Host "=== BUILD RELEASE ===" -ForegroundColor Cyan
    $env:JAVA_HOME = "C:\dev\toolchain\jdk17\jdk-17.0.20.1+1"
    $env:ANDROID_HOME = "C:\dev\toolchain\android-sdk"
    $env:GRADLE_USER_HOME = Join-Path $env:TEMP 'ats\gradle'
    foreach ($pt in @(
        @('android.injected.signing.store.file',$keystore),
        @('android.injected.signing.store.password','android'),
        @('android.injected.signing.key.alias','androiddebugkey'),
        @('android.injected.signing.key.password','android')
    )) {
        [Environment]::SetEnvironmentVariable("ORG_GRADLE_PROJECT_$($pt[0])", $pt[1])
    }
    Push-Location $projectRoot
    $result = .\gradlew.bat --no-daemon --console=plain assembleRelease 2>&1
    $exitCode = $LASTEXITCODE
    Pop-Location
    if ($exitCode -ne 0) {
        Write-Error "Build falló (exit $exitCode)"
        $result | Select-String "error|FAILED" | Select-Object -First 20
        exit $exitCode
    }
    Write-Host "Build OK" -ForegroundColor Cyan
    # Auto-copy to Google Drive folder
    $gdrivePath = "G:\Mi unidad\Nivelador TV\NiveladorTV.apk"
    if (Test-Path (Split-Path $gdrivePath)) {
        Copy-Item $apkPath $gdrivePath -Force
        Write-Host "Copiado a Google Drive: $gdrivePath" -ForegroundColor Cyan
    } else {
        Write-Warning "Carpeta Google Drive no encontrada: $gdrivePath"
    }
}

function Invoke-Install {
    Write-Host "=== INSTALL APK en $script:TargetIP ===" -ForegroundColor Cyan
    if (-not (Test-Path $apkPath)) {
        Write-Error "APK no existe: $apkPath"
        exit 1
    }
    # Ensure connected via ADB
    adb connect $script:TargetIP 2>&1 | Out-Null
    Start-Sleep 2
    # Check device connectivity
    $devices = adb devices 2>&1
    if ($devices -notmatch $script:TargetIP) {
        Write-Error "Dispositivo $script:TargetIP no conectado o no autorizado. Verifica con 'adb devices' y acepta la depuración USB."
        exit 1
    }
    # Build explicit ADB command to avoid "more than one device" error
    $adbCmd = "adb -s $script:TargetIP install -r $apkPath"
    Write-Host "Ejecutando: $adbCmd" -ForegroundColor Cyan
    $installResult = & adb -s $script:TargetIP install -r $apkPath 2>&1
    if ($LASTEXITCODE -ne 0) {
        Write-Error "Install falló"
        exit 1
    }
    Write-Host "Install OK" -ForegroundColor Green
}

function Invoke-Push {
    Write-Host "=== PUSH APK a Download/NiveladorTV/ ===" -ForegroundColor Cyan
    adb -s $script:TargetIP shell "mkdir -p /sdcard/Download/NiveladorTV" 2>&1 | Out-Null
    adb -s $script:TargetIP push $apkPath $apkRemotePath 2>&1 | Select-Object -Last 1
    Write-Host "Push OK" -ForegroundColor Green
}

function Invoke-Restart {
    Write-Host "=== RESTART SERVICE con perfil $Profile ===" -ForegroundColor Cyan
    adb -s $script:TargetIP shell "am force-stop ar.ezpes.tvlevel" 2>&1
    Start-Sleep 1
    adb -s $script:TargetIP shell "am start -n ar.ezpes.tvlevel/.MainActivity --es profile $Profile" 2>&1 | Out-Null
    Start-Sleep 3
    Write-Host "Service restarted con perfil $Profile" -ForegroundColor Green
}

function Invoke-Logs {
    Write-Host "=== LOGS TVLevel ===" -ForegroundColor Cyan
    adb -s $script:TargetIP logcat -d 2>&1 | Select-String "TVLevel|LevelerService" | Select-Object -Last 30
}

# Execute action
switch ($Action) {
    "build"    { Invoke-Build }
    "install"  { Invoke-Install }
    "push"     { Invoke-Push }
    "restart"  { Invoke-Restart }
    "logs"     { Invoke-Logs }
    "full"     {
        Invoke-Build
        Invoke-Install
        Invoke-Push
        Invoke-Restart
        Write-Host "`n=== DONE ===" -ForegroundColor Green
        Write-Host "TV listo. Abre la app y asigna el botón en Ajustes > Accesibilidad." -ForegroundColor Yellow
    }
}