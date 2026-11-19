from pathlib import Path
import subprocess,hashlib,json
adb=str(Path('.tools/android-sdk/platform-tools/adb.exe').resolve());serial='emulator-5580';pkg='com.ledgerai.personal'
_owned=json.loads(Path('.tools/v6/emulator-ownership.json').read_text(encoding='utf-8-sig'))
assert _owned['serial']==serial and _owned['avd']=='Ledger_QA','Owned QA emulator required'
def _ownedcall(*args):return subprocess.check_output([adb,'-s',serial,*args],encoding='utf-8').strip()
assert _ownedcall('emu','avd','name').splitlines()[0]=='Ledger_QA'
assert _ownedcall('shell','getprop','ro.hardware') in ('ranchu','goldfish'),'Physical devices are forbidden'

def call(*a):return subprocess.check_output([adb,'-s',serial,*a],encoding='utf-8',errors='replace')
owned=json.loads(Path('.tools/v6/emulator-ownership.json').read_text(encoding='utf-8-sig'));assert owned['serial']==serial and owned['avd']=='Ledger_QA'
assert call('emu','avd','name').splitlines()[0]=='Ledger_QA'
assert 'package:'+pkg not in call('shell','pm','list','packages').splitlines(),'Production package must be fresh owned QA install'
old=Path('deliverables/ARQ-v0.3.3/arq. v.0.3.3.apk');assert hashlib.sha256(old.read_bytes()).hexdigest()=='2cc5f7d9dad22ad82d91bef382b6816241e4df80232c4b7d4952e5833c10a66f'
print(call('install',str(old)),flush=True)
print(call('install','-r','-t','app/build/outputs/apk/androidTest/release/app-release-androidTest.apk'),flush=True)
def run(name,method):
 s=call('shell','am','instrument','-w','-r','-e','class','com.ledgerai.personal.V6ReleaseUpgradeTest#'+method,pkg+'.test/androidx.test.runner.AndroidJUnitRunner')
 Path('.tools/v6/'+name+'.txt').write_text(s,encoding='utf-8');print(s[s.find('Time: '):],flush=True)
 assert 'OK (1 test)' in s and 'FAILURES!!!' not in s
run('release2-upgrade-prepare','prepareSyntheticBaselineOnPreviousRelease')
print(call('install','-r','app/build/outputs/apk/release/app-release.apk'),flush=True)
run('release2-upgrade-verify','verifyCandidateRetainsEntireSnapshotPreferencesAndModelDirectory')
print('Signed 27 to 28 upgrade preserved snapshot, settings, model marker and certificate.',flush=True)
