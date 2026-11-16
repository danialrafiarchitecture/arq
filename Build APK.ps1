$ErrorActionPreference = 'Stop'
Set-Location -LiteralPath $PSScriptRoot
$env:JAVA_HOME = (Get-ChildItem -LiteralPath "$PSScriptRoot\.tools\java21" -Directory | Select-Object -First 1).FullName
$env:ANDROID_HOME = "$PSScriptRoot\.tools\android-sdk"
$env:GRADLE_USER_HOME = "$PSScriptRoot\.tools\gradle-home"
$signingKey = Join-Path ([Environment]::GetFolderPath('UserProfile')) '.android\debug.keystore'
if (-not (Test-Path -LiteralPath $signingKey)) { throw 'The existing update signing key is required. Do not generate a replacement.' }
$sdkPath = $env:ANDROID_HOME.Replace('\','/').Replace(':','\:')
Set-Content -LiteralPath 'local.properties' -Value "sdk.dir=$sdkPath"
& "$PSScriptRoot\.tools\gradle\gradle-8.10.2\bin\gradle.bat" :app:testDebugUnitTest :app:lintRelease :app:assembleRelease -ParqReleaseCandidate=true --offline --no-parallel --max-workers=1 --console=plain '-Dorg.gradle.jvmargs=-Xmx3072m -Dfile.encoding=UTF-8'
if ($LASTEXITCODE -ne 0) { throw 'Build or verification failed. See the output above.' }
$metadata = Get-Content -LiteralPath 'app\build\outputs\apk\release\output-metadata.json' -Raw | ConvertFrom-Json
$version = $metadata.elements[0].versionName
if ($version -notmatch '^[0-9A-Za-z.]+$') { throw 'Unexpected release version.' }
$outputDir = Join-Path $PSScriptRoot "deliverables\ARQ-v$version"
New-Item -ItemType Directory -Path $outputDir -Force | Out-Null
$apkName = "arq. v.$version.apk"
$sourceApk = Join-Path "$PSScriptRoot\app\build\outputs\apk\release" $metadata.elements[0].outputFile
$signature = & "$env:ANDROID_HOME\build-tools\35.0.0\apksigner.bat" verify --print-certs $sourceApk
if ($LASTEXITCODE -ne 0 -or ($signature -join "`n") -notmatch 'fd27dee49148f69db74ea1b1268f859355624df6049a1113b9da65a7e445cc87') { throw 'The APK does not use the established update certificate.' }
$targetApk = Join-Path $outputDir $apkName
Copy-Item -LiteralPath $sourceApk -Destination $targetApk -Force
$apkHash = (Get-FileHash -LiteralPath $targetApk -Algorithm SHA256).Hash.ToLower()
"$apkHash  $apkName" | Set-Content -LiteralPath (Join-Path $outputDir 'SHA256SUMS.txt') -Encoding ASCII
Write-Host "APK ready: $targetApk"
Write-Host 'Source sync, native emulator QA and release upload are separate from this local build.'

Write-Host 'APK build/signature verification does not establish Google Play Protect approval; see docs\security\PLAY_PROTECT_REVIEW.md.'
