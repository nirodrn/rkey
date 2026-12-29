param(
    [ValidateSet("debug", "release")]
    [string]$Variant = "debug"
)

$ErrorActionPreference = "Stop"
$projectRoot = Split-Path -Parent $MyInvocation.MyCommand.Path
if (-not $env:GRADLE_USER_HOME) { $env:GRADLE_USER_HOME = Join-Path $projectRoot ".gradle-home" }
$tempPath = Join-Path $projectRoot ".rkey-tmp"
New-Item -ItemType Directory -Force $tempPath | Out-Null
$env:TEMP = $tempPath
$env:TMP = $tempPath
$sdkPath = if ($env:ANDROID_HOME) { $env:ANDROID_HOME } else { Join-Path $env:LOCALAPPDATA "Android\Sdk" }
$javaPath = "C:\Program Files\Java\jdk-21"

if (-not (Test-Path (Join-Path $sdkPath "platforms\android-37.0\android.jar"))) {
    throw "Android SDK Platform 37.0 is required. Install it with sdkmanager; Android Studio is not required."
}
if (-not (Test-Path (Join-Path $sdkPath "build-tools\37.0.0\aapt.exe"))) {
    throw "Android SDK Build Tools 37.0.0 are required. Install them with sdkmanager; Android Studio is not required."
}
if (Test-Path $javaPath) { $env:JAVA_HOME = $javaPath }
$env:ANDROID_HOME = $sdkPath
$signingVariables = @(
    $env:RKEY_RELEASE_KEYSTORE_FILE,
    $env:RKEY_RELEASE_STORE_PASSWORD,
    $env:RKEY_RELEASE_KEY_ALIAS,
    $env:RKEY_RELEASE_KEY_PASSWORD
)
$providedSigningValueCount = @($signingVariables | Where-Object { -not [string]::IsNullOrWhiteSpace($_) }).Count
$releaseSigningConfigured = $providedSigningValueCount -eq 4
if ($providedSigningValueCount -notin @(0, 4)) {
    throw "Set all RKEY_RELEASE_* signing environment variables, or clear them to build an unsigned release APK."
}

$task = if ($Variant -eq "debug") { ":app:assembleDebug" } else { ":app:assembleRelease" }
Push-Location $projectRoot
try {
    & .\gradlew.bat $task --no-daemon
    if ($LASTEXITCODE -ne 0) { throw "Gradle build failed with exit code $LASTEXITCODE" }
    $apk = if ($Variant -eq "debug") {
        Join-Path $projectRoot "app\build\outputs\apk\debug\app-debug.apk"
    } elseif ($releaseSigningConfigured) {
        Join-Path $projectRoot "app\build\outputs\apk\release\app-release.apk"
    } else {
        Join-Path $projectRoot "app\build\outputs\apk\release\app-release-unsigned.apk"
    }
    if (-not (Test-Path $apk)) { throw "Build completed but expected APK was not found: $apk" }
    if ($Variant -eq "release" -and $releaseSigningConfigured) {
        & (Join-Path $sdkPath "build-tools\37.0.0\apksigner.bat") verify --verbose $apk | Out-Null
        if ($LASTEXITCODE -ne 0) { throw "Release APK signature verification failed." }
        Write-Output "Release APK signature verified."
    }
    Write-Output "APK: $apk"
} finally {
    Pop-Location
}
