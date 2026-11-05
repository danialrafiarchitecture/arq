$ErrorActionPreference = 'Stop'
Set-Location -LiteralPath $PSScriptRoot
$env:JAVA_HOME = (Get-ChildItem -LiteralPath "$PSScriptRoot\.tools\java21" -Directory | Select-Object -First 1).FullName
$env:ANDROID_HOME = "$PSScriptRoot\.tools\android-sdk"
$env:GRADLE_USER_HOME = "$PSScriptRoot\.tools\gradle-home"
$sdkPath = $env:ANDROID_HOME.Replace('\','/').Replace(':','\:')
Set-Content -LiteralPath 'local.properties' -Value "sdk.dir=$sdkPath"
& "$PSScriptRoot\.tools\gradle\gradle-8.10.2\bin\gradle.bat" :app:testDebugUnitTest :app:compileDebugAndroidTestKotlin :app:lintDebug :app:assembleDebug --offline --console=plain
if ($LASTEXITCODE -ne 0) { throw 'Build failed. See the output above.' }
New-Item -ItemType Directory -Path "$PSScriptRoot\deliverables" -Force | Out-Null
Copy-Item -LiteralPath "$PSScriptRoot\app\build\outputs\apk\debug\app-debug.apk" -Destination "$PSScriptRoot\deliverables\arq-v0.3.0.2.apk" -Force
$apkHash = (Get-FileHash -LiteralPath "$PSScriptRoot\deliverables\arq-v0.3.0.2.apk" -Algorithm SHA256).Hash.ToLower()
"$apkHash  arq-v0.3.0.2.apk" | Set-Content -LiteralPath "$PSScriptRoot\deliverables\arq-v0.3.0.2.sha256.txt" -Encoding ASCII
Write-Host 'APK ready: deliverables\arq-v0.3.0.2.apk'
