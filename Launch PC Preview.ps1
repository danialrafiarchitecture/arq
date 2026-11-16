$ErrorActionPreference = 'Stop'
Set-Location -LiteralPath $PSScriptRoot
$env:ANDROID_HOME = "$PSScriptRoot\.tools\android-sdk"
$env:ANDROID_USER_HOME = "$PSScriptRoot\.tools\android-user"
$env:ANDROID_AVD_HOME = "$PSScriptRoot\.tools\avd"
$adb = "$env:ANDROID_HOME\platform-tools\adb.exe"
$metadataPath = "$PSScriptRoot\app\build\outputs\apk\release\output-metadata.json"
if (-not (Test-Path -LiteralPath $metadataPath)) { throw 'Build the current release using Build APK.ps1 first.' }
$metadata = Get-Content -LiteralPath $metadataPath -Raw | ConvertFrom-Json
$version = $metadata.elements[0].versionName
if ($version -notmatch '^[0-9A-Za-z.]+$') { throw 'Unexpected release version.' }
$apk = "$PSScriptRoot\deliverables\ARQ-v$version\arq. v.$version.apk"
if (-not (Test-Path -LiteralPath $apk)) { throw 'The APK is missing. Run Build APK.ps1 first.' }
$devices = & $adb devices
if (-not ($devices -match '^emulator-5554\s+device')) {
    Start-Process -FilePath "$env:ANDROID_HOME\emulator\emulator.exe" -ArgumentList '-avd Ledger_S25_Edge -port 5554 -memory 6144 -no-boot-anim -no-audio -gpu swiftshader -scale 0.28 -timezone Asia/Jakarta' -WindowStyle Normal -RedirectStandardOutput "$PSScriptRoot\.tools\preview.log" -RedirectStandardError "$PSScriptRoot\.tools\preview-error.log"
}
Write-Host 'Starting the Android phone preview. The first boot can take a few minutes...'
$deadline = (Get-Date).AddMinutes(5)
do {
    Start-Sleep -Seconds 2
    $boot = ''
    $deviceReady = (& $adb devices 2>$null) -match '^emulator-5554\s+device'
    if ($deviceReady) {
        $savedErrorPreference = $ErrorActionPreference
        $ErrorActionPreference = 'Continue'
        $boot = & $adb -s emulator-5554 shell getprop sys.boot_completed 2>$null
        $ErrorActionPreference = $savedErrorPreference
    }
    if ((Get-Date) -gt $deadline) { throw 'Emulator startup timed out. Check .tools\preview-error.log.' }
} until ($boot -match '1')
& $adb -s emulator-5554 install -r $apk
if ($LASTEXITCODE -ne 0) { throw 'APK installation failed.' }
& $adb -s emulator-5554 shell am start -n com.ledgerai.personal/.MainActivity
Write-Host 'arq. is ready. Click and type in the phone window. Your preview data stays on this PC.'
