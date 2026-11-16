from pathlib import Path
import subprocess,hashlib,json,sys
adb=str(Path('.tools/android-sdk/platform-tools/adb.exe').resolve());serial='emulator-5580';pkg='com.ledgerai.personal'
import json
_owned=json.loads(Path('.tools/v6/emulator-ownership.json').read_text(encoding='utf-8-sig'))
assert _owned['serial']==serial and _owned['avd']=='Ledger_QA','Owned QA emulator required'
def _ownedcall(*args):return subprocess.check_output([adb,'-s',serial,*args],encoding='utf-8').strip()
assert _ownedcall('emu','avd','name').splitlines()[0]=='Ledger_QA'
assert _ownedcall('shell','getprop','ro.hardware') in ('ranchu','goldfish'),'Physical devices are forbidden'

def call(*a):return subprocess.check_output([adb,'-s',serial,*a],encoding='utf-8',errors='replace')
owned=json.loads(Path('.tools/v6/emulator-ownership.json').read_text(encoding='utf-8-sig'));assert owned['serial']==serial and owned['avd']=='Ledger_QA'
assert call('emu','avd','name').splitlines()[0]=='Ledger_QA'
assert 'package:'+pkg not in call('shell','pm','list','packages').splitlines(),'Production package must be fresh owned QA install'
old=Path('deliverables/ARQ-v0.3.1.1c/arq. v.0.3.1.1c.apk');assert hashlib.sha256(old.read_bytes()).hexdigest()=='beddc0ecaea5d6f251199143e3abb900c58b803251971b0e198115842ef64081'
print(call('install',str(old)),flush=True)
print(call('install','-r','-t','app/build/outputs/apk/androidTest/release/app-release-androidTest.apk'),flush=True)
def run(name,method):
 s=call('shell','am','instrument','-w','-r','-e','class','com.ledgerai.personal.V6ReleaseUpgradeTest#'+method,pkg+'.test/androidx.test.runner.AndroidJUnitRunner')
 Path('.tools/v6/'+name+'.txt').write_text(s,encoding='utf-8');print(s[s.find('Time: '):],flush=True)
 assert 'OK (1 test)' in s and 'FAILURES!!!' not in s
run('v032-upgrade-prepare','prepareSyntheticBaselineOnPreviousRelease')
print(call('install','-r','app/build/outputs/apk/release/app-release.apk'),flush=True)
run('v032-upgrade-verify','verifyCandidateRetainsEntireSnapshotPreferencesAndModelDirectory')
print('Signed 25 to 26 upgrade preserved snapshot, settings, model marker and certificate.',flush=True)
