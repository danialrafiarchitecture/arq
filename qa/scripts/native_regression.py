from pathlib import Path
import subprocess,sys
adb=str(Path('.tools/android-sdk/platform-tools/adb.exe').resolve());serial='emulator-5580'
import json
_owned=json.loads(Path('.tools/v6/emulator-ownership.json').read_text(encoding='utf-8-sig'))
assert _owned['serial']==serial and _owned['avd']=='Ledger_QA','Owned QA emulator required'
def _ownedcall(*args):return subprocess.check_output([adb,'-s',serial,*args],encoding='utf-8').strip()
assert _ownedcall('emu','avd','name').splitlines()[0]=='Ledger_QA'
assert _ownedcall('shell','getprop','ro.hardware') in ('ranchu','goldfish'),'Physical devices are forbidden'

classes=['V0311UiTest','V6ConsistencyTest','V6UiTest','QuickAskWidgetTest','OnePatchMigrationTest','V023MigrationTest','OnePatchReviewedWriteTest','V0311cInsetTest','CaptureRepositoryTest']
args=[adb,'-s',serial,'shell','am','instrument','-w','-r','-e','class',','.join('com.ledgerai.personal.'+c for c in classes),'com.ledgerai.personal.benchmark.test/androidx.test.runner.AndroidJUnitRunner']
s=subprocess.check_output(args,encoding='utf-8',errors='replace');Path('.tools/v6/v032-regression.txt').write_text(s,encoding='utf-8');print(s[s.find('Time: '):],flush=True)
if 'OK (61 tests)' not in s or 'FAILURES!!!' in s:sys.exit(1)
print('61 native regression/repository checks passed.',flush=True)
