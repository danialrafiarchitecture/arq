param(
    [ValidatePattern('^[0-9]+\.[0-9]+\.[0-9]+\.[0-9]+-rc[0-9]+$')][string]$Version='0.3.0.8-rc1',
    [ValidateRange(20,2147483647)][int]$VersionCode=20
)
$ErrorActionPreference='Stop'
$projectRoot=Split-Path -Parent $PSScriptRoot
$outputDirectory=Join-Path $projectRoot 'deliverables/ARQ-ONEPATCH-AIUX-01'
$logDirectory=Join-Path $projectRoot '.tools/onepatch-review-bindings'
$expectedCertificate='fd27dee49148f69db74ea1b1268f859355624df6049a1113b9da65a7e445cc87'
$previousJava=$env:JAVA_HOME;$previousAndroid=$env:ANDROID_HOME;$previousGradle=$env:GRADLE_USER_HOME
Push-Location $projectRoot
try {
    New-Item -ItemType Directory -Force -Path $outputDirectory,$logDirectory | Out-Null
    $env:JAVA_HOME=(Get-ChildItem '.tools/java21' -Directory|Select-Object -First 1).FullName
    $env:ANDROID_HOME=(Resolve-Path '.tools/android-sdk').Path
    $env:GRADLE_USER_HOME=(Resolve-Path '.tools/gradle-home').Path
    $key=Join-Path ([Environment]::GetFolderPath('UserProfile')) '.android/debug.keystore'
    if(-not (Test-Path -LiteralPath $key -PathType Leaf)){throw 'Existing signing key is missing; no replacement will be generated.'}
    & '.tools/gradle/gradle-8.10.2/bin/gradle.bat' ':app:assembleRelease' "-ParqVersionName=$Version" "-ParqVersionCode=$VersionCode" '-ParqAgentV2Default=true' '-ParqReleaseCandidate=true' "-ParqDebugKeystore=$key" '--offline' '--console=plain' *> (Join-Path $logDirectory 'candidate-build.log')
    if($LASTEXITCODE -ne 0){Get-Content (Join-Path $logDirectory 'candidate-build.log') -Tail 30;throw 'Candidate build failed'}
    $apk=Join-Path $projectRoot 'app/build/outputs/apk/release/app-release.apk'
    $signer=Join-Path $env:ANDROID_HOME 'build-tools/35.0.0/apksigner.bat'
    $certificate=@(& $signer verify --verbose --print-certs $apk 2>&1)
    if($LASTEXITCODE -ne 0 -or ($certificate -join "`n") -notmatch "certificate SHA-256 digest: $expectedCertificate"){throw 'APK signature does not match the previously verified installed app.'}
    $aapt=Join-Path $env:ANDROID_HOME 'build-tools/35.0.0/aapt.exe'
    $package=@(& $aapt dump badging $apk 2>&1)
    if($LASTEXITCODE -ne 0 -or ($package -join "`n") -notmatch "package: name='com.ledgerai.personal' versionCode='$VersionCode' versionName='$([Regex]::Escape($Version))'"){throw 'Unexpected APK identity'}
    $destination=Join-Path $outputDirectory "ARQ-v$Version.apk"
    Copy-Item -LiteralPath $apk -Destination $destination -Force
    $metadata=[ordered]@{status='RELEASE CANDIDATE - NOT FINAL';version=$Version;versionCode=$VersionCode;applicationId='com.ledgerai.personal';sha256=(Get-FileHash -LiteralPath $destination -Algorithm SHA256).Hash.ToLowerInvariant();certificateSha256=$expectedCertificate;agentV2Default=$true;schema=10;primaryUpgradeVerified=$false;sourceCommit=(& git rev-parse HEAD).Trim();uncommittedSource=[bool]((& git status --porcelain --untracked-files=no).Count)}
    $metadata|ConvertTo-Json|Set-Content -LiteralPath (Join-Path $outputDirectory 'candidate-verification.json') -Encoding utf8
    $certificate|Set-Content -LiteralPath (Join-Path $outputDirectory 'signature-verification.txt') -Encoding utf8
    $package|Where-Object {$_ -match '^package:|^sdkVersion:|^targetSdkVersion:|^native-code:'}|Set-Content -LiteralPath (Join-Path $outputDirectory 'apk-identity.txt') -Encoding utf8
    Write-Output "Verified signed candidate: $destination"
    Write-Output "SHA256: $($metadata.sha256)"
    Write-Output 'No phone installation, database migration, merge or release publication was performed.'
} finally {
    $env:JAVA_HOME=$previousJava;$env:ANDROID_HOME=$previousAndroid;$env:GRADLE_USER_HOME=$previousGradle
    Pop-Location
}
