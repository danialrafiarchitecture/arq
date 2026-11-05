param(
    [ValidateSet('Build','Emulator','Cleanup')][string]$Phase='Build',
    [ValidatePattern('^emulator-[0-9]+$')][string]$Serial='emulator-5580'
)
$ErrorActionPreference='Stop'
$projectRoot=Split-Path -Parent $PSScriptRoot
$qaPackage='com.ledgerai.personal.benchmark'
$runner="$qaPackage.test/androidx.test.runner.AndroidJUnitRunner"
$adb=Join-Path $projectRoot '.tools/android-sdk/platform-tools/adb.exe'
$logDirectory=Join-Path $projectRoot '.tools/onepatch-local-qa'
New-Item -ItemType Directory -Force -Path $logDirectory | Out-Null

function Invoke-Logged([string]$Name,[string]$Program,[string[]]$Arguments) {
    $output=@(& $Program @Arguments 2>&1 | ForEach-Object { "$_" })
    $status=$LASTEXITCODE
    $output | Set-Content -LiteralPath (Join-Path $logDirectory "$Name.log") -Encoding utf8
    if($status -ne 0) { $output | Select-Object -Last 40 | Write-Host; throw "$Name failed (exit $status)" }
    return $output
}
function Invoke-Instrumentation([string]$Name,[string]$Classes) {
    $output=Invoke-Logged $Name $adb @('-s',$Serial,'shell','am','instrument','-w','-r','-e','class',$Classes,$runner)
    if(($output -join "`n") -notmatch 'OK \([0-9]+ tests?\)') { $output | Select-Object -Last 50 | Write-Host; throw "$Name did not report passing tests" }
    $output | Where-Object {$_ -match '^Time:|^OK \('} | Write-Host
}

Push-Location $projectRoot
try {
    if($Phase -eq 'Build') {
        $previousJava=$env:JAVA_HOME; $previousAndroid=$env:ANDROID_HOME; $previousGradle=$env:GRADLE_USER_HOME
        try {
            $env:JAVA_HOME=(Get-ChildItem '.tools/java21' -Directory | Select-Object -First 1).FullName
            $env:ANDROID_HOME=(Resolve-Path '.tools/android-sdk').Path
            $env:GRADLE_USER_HOME=(Resolve-Path '.tools/gradle-home').Path
            $build=Invoke-Logged 'build' '.tools/gradle/gradle-8.10.2/bin/gradle.bat' @(':app:testDebugUnitTest',':app:assembleDeviceTest',':app:assembleDeviceTestAndroidTest',':app:lintDebug','-ParqTestBuildType=deviceTest','--offline','--console=plain')
            $build | Where-Object {$_ -match '^BUILD SUCCESSFUL|^[0-9]+ actionable'} | Write-Host
        } finally { $env:JAVA_HOME=$previousJava; $env:ANDROID_HOME=$previousAndroid; $env:GRADLE_USER_HOME=$previousGradle }
    } else {
        $state=Invoke-Logged 'emulator-state' $adb @('-s',$Serial,'get-state')
        if(($state -join '').Trim() -ne 'device') { throw 'The selected local emulator is not ready' }
        if($Phase -eq 'Cleanup') {
            foreach($package in @("$qaPackage.test",$qaPackage)) {
                $installed=Invoke-Logged 'package-state' $adb @('-s',$Serial,'shell','pm','list','packages',$package)
                if($installed -contains "package:$package") { Invoke-Logged ('uninstall-'+$package) $adb @('-s',$Serial,'uninstall',$package) | Write-Host }
            }
        } else {
            foreach($apk in @('app/build/outputs/apk/deviceTest/app-deviceTest.apk','app/build/outputs/apk/androidTest/deviceTest/app-deviceTest-androidTest.apk')) {
                Invoke-Logged ('install-'+[IO.Path]::GetFileName($apk)) $adb @('-s',$Serial,'install','-r',$apk) | Select-Object -Last 1 | Write-Host
            }
            # No model tests, private user backups or USB devices in this local suite.
            Invoke-Instrumentation 'native-ui' 'com.ledgerai.personal.OnePatchUiTest,com.ledgerai.personal.OnePatchMutationTest'
            Invoke-Instrumentation 'process-prepare' 'com.ledgerai.personal.OnePatchProcessRecoveryTest#prepareEncryptedCommittedDraftForProcessDeath'
            Invoke-Logged 'process-stop' $adb @('-s',$Serial,'shell','am','force-stop',$qaPackage) | Out-Null
            Invoke-Instrumentation 'process-recover' 'com.ledgerai.personal.OnePatchProcessRecoveryTest#recoverEncryptedCommitAndStaleTaskAfterProcessDeath'
        }
    }
    Write-Host "Logs: $logDirectory"
} finally { Pop-Location }
