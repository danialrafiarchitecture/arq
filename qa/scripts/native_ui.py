from pathlib import Path
import subprocess,sys
adb=str(Path('.tools/android-sdk/platform-tools/adb.exe').resolve());serial='emulator-5580'
import json
_owned=json.loads(Path('.tools/v6/emulator-ownership.json').read_text(encoding='utf-8-sig'))
assert _owned['serial']==serial and _owned['avd']=='Ledger_QA','Owned QA emulator required'
def _ownedcall(*args):return subprocess.check_output([adb,'-s',serial,*args],encoding='utf-8').strip()
assert _ownedcall('emu','avd','name').splitlines()[0]=='Ledger_QA'
assert _ownedcall('shell','getprop','ro.hardware') in ('ranchu','goldfish'),'Physical devices are forbidden'

def call(*a):return subprocess.check_output([adb,'-s',serial,*a],encoding='utf-8')
def run(name,methods,count,extra=()):
 print('Running '+name,flush=True)
 cls=','.join('com.ledgerai.personal.'+m for m in methods)
 s=call('shell','am','instrument','-w','-r','-e','class',cls,*extra,'com.ledgerai.personal.benchmark.test/androidx.test.runner.AndroidJUnitRunner')
 Path('.tools/v6/'+name+'.txt').write_text(s,encoding='utf-8');print(s[s.find('Time: '):],flush=True)
 if f'OK ({count} test' not in s or 'FAILURES!!!' in s:sys.exit(1)
print(call('install','-r','app/build/outputs/apk/androidTest/deviceTest/app-deviceTest-androidTest.apk'),flush=True)
methods=['aBellPrecedesVisibilityAndUnreadReadDoesNotApprove','bReviewEditsUseExistingEditorAndSaveOneRealEntry','cRejectMovesToReadAndKeepsFinancialSnapshotEqual','eActualAndroidListenerAndPendingIntentShareOneCanonicalReview','fDraftEditsSurviveActivityRecreation','gAppLockGatesNotificationReview','hUnavailableNotificationHasAResolvedDestination','iReusedAndroidNotificationSlotRespectsDeliveredAndConcealedContent']
run('v033-ui',['CaptureUiTest#'+m for m in methods],8)

print('Eight native UI checks passed.',flush=True)
