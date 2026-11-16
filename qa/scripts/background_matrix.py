from pathlib import Path
import subprocess,time,json,re
adb=str(Path('.tools/android-sdk/platform-tools/adb.exe').resolve());serial='emulator-5580';pkg='com.ledgerai.personal.benchmark';source='com.ledgerai.personal.capturefixture'
import json
_owned=json.loads(Path('.tools/v6/emulator-ownership.json').read_text(encoding='utf-8-sig'))
assert _owned['serial']==serial and _owned['avd']=='Ledger_QA','Owned QA emulator required'
def _ownedcall(*args):return subprocess.check_output([adb,'-s',serial,*args],encoding='utf-8').strip()
assert _ownedcall('emu','avd','name').splitlines()[0]=='Ledger_QA'
assert _ownedcall('shell','getprop','ro.hardware') in ('ranchu','goldfish'),'Physical devices are forbidden'

def call(*args):return subprocess.check_output([adb,'-s',serial,*args],encoding='utf-8',errors='replace')
def run(name,method,count=1,extra=()):
 s=call('shell','am','instrument','-w','-r','-e','class','com.ledgerai.personal.'+method,*extra,pkg+'.test/androidx.test.runner.AndroidJUnitRunner')
 Path('.tools/v6/'+name+'.txt').write_text(s,encoding='utf-8')
 assert f'OK ({count} test' in s and 'FAILURES!!!' not in s,s[-5500:]
 print(name+' passed',flush=True)
def active():return [line for line in call('shell','cmd','notification','list').splitlines() if '|'+pkg+'|' in line and '|capture:' in line]
def event(i,name):
 start=time.monotonic()
 call('shell','am','broadcast','-n',source+'/.FixtureReceiver','--es','title','"Payment successful"','--es','text',f'"Pembayaran berhasil Rp45rb di {name}"','--ei','id',str(i))
 deadline=time.monotonic()+20
 while len(active())<len(results)+1 and time.monotonic()<deadline:time.sleep(.2)
 assert len(active())==len(results)+1,'No immediate system notification while backgrounded'
 activity=call('shell','dumpsys','activity','activities')
 top=[line for line in activity.splitlines() if 'topResumedActivity=' in line]
 assert all(pkg not in line for line in top),'Target Activity unexpectedly opened'
 results.append({'case':name,'deliverySeconds':round(time.monotonic()-start,3),'systemNotificationsBeforeAppOpen':len(active())})
 print(results[-1],flush=True)
# Reinstall only the owned synthetic source to remove its earlier sample notifications.
call('uninstall',source);call('install','qa/capture-fixture/build/outputs/apk/debug/captureFixture-debug.apk')
call('shell','pm','grant',source,'android.permission.POST_NOTIFICATIONS');call('shell','pm','grant',pkg,'android.permission.POST_NOTIFICATIONS')
run('v032-background-prepare','CaptureBackgroundTest#prepareOwnedBackgroundDelivery')
# Separate synthetic mechanics profile: stock Android privacy redaction is tested independently.
# This app-op is host-only, limited to the owned test package, and never requested by the release app.
call('shell','appops','set',pkg,'RECEIVE_SENSITIVE_NOTIFICATIONS','allow')
call('shell','input','keyevent','3');time.sleep(1)
results=[]
try:
 call('shell','input','keyevent','223')
 event(101,'KopiKenangan')
 pid=call('shell','pidof',pkg).strip();assert re.fullmatch(r'\d+',pid),pid
 call('shell','run-as',pkg,'kill','-9',pid)
 deadline=time.monotonic()+20
 while time.monotonic()<deadline:
  newpid=subprocess.run([adb,'-s',serial,'shell','pidof',pkg],stdout=subprocess.PIPE,encoding='utf-8').stdout.strip()
  if newpid and newpid!=pid:break
  time.sleep(.3)
 assert newpid and newpid!=pid,'OS listener did not reconnect after ordinary process death'
 event(202,'NasiGoreng')
 call('shell','dumpsys','battery','unplug');call('shell','dumpsys','deviceidle','force-idle')
 idle=call('shell','dumpsys','deviceidle');assert 'mState=IDLE' in idle
 event(303,'TokoBuku')
 Path('.tools/v6/v032-background-results.json').write_text(json.dumps({'ownedEmulator':serial,'activityClosed':True,'screenOff':True,'ordinaryProcessDeathRecovered':True,'deepDoze':True,'events':results,'syntheticSensitiveAppOp':'host-only allow during mechanics tests; restored afterwards','limits':'Synthetic source delivered by explicit host broadcast. Not a physical battery-life measurement or bank push-network test.'},indent=2),encoding='utf-8')
finally:
 call('shell','appops','set',pkg,'RECEIVE_SENSITIVE_NOTIFICATIONS','default');call('shell','dumpsys','deviceidle','unforce');call('shell','dumpsys','battery','reset');call('shell','input','keyevent','224');call('shell','wm','dismiss-keyguard')
run('v032-background-verify','CaptureBackgroundTest#verifyBackgroundEventsWereDurableWithoutLedgerWrites')
# Stock privacy policy: the selected source's OTP-like sample must never create a transaction.
call('uninstall',source);call('install','qa/capture-fixture/build/outputs/apk/debug/captureFixture-debug.apk');call('shell','pm','grant',source,'android.permission.POST_NOTIFICATIONS')
run('v032-redaction-prepare','CaptureBackgroundTest#prepareOwnedBackgroundDelivery')
call('shell','input','keyevent','3');call('shell','input','keyevent','223')
call('shell','am','broadcast','-n',source+'/.FixtureReceiver','--es','title','"Verification code"','--es','text','"Your OTP code is 123456"','--ei','id','909')
deadline=time.monotonic()+25
while time.monotonic()<deadline:
 if any('|'+pkg+'|' in line and '|capture-blocked:' in line for line in call('shell','cmd','notification','list').splitlines()):break
 time.sleep(.3)
else:raise AssertionError('No informational notice for Android-concealed content')
call('shell','input','keyevent','224');call('shell','wm','dismiss-keyguard')
run('v032-redaction-verify','CaptureBackgroundTest#concealedEventIsAnInformationalNoticeWithoutFinancialWrites')
run('v032-channel-denied','CaptureUiTest#zDisabledChannelCannotBreakTheDurableInbox')
call('shell','pm','revoke',pkg,'android.permission.POST_NOTIFICATIONS')
run('v032-permission-denied','CaptureUiTest#dNotificationDenialStillPersistsTheInbox',extra=('-e','denyPost','true'))
run('v032-recovery-prepare','CaptureProcessRecoveryTest#preparePersistentDraft')
call('shell','am','force-stop',pkg)
run('v032-recovery-verify','CaptureProcessRecoveryTest#verifyDraftAfterProcessRestart')
out=Path('.tools/v6/v032-visual');out.mkdir(exist_ok=True)
for name in call('shell','run-as',pkg,'ls','files/v032-ui').splitlines():
 if name.endswith('.png'):(out/name).write_bytes(subprocess.check_output([adb,'-s',serial,'exec-out','run-as',pkg,'cat','files/v032-ui/'+name]))
print('Background, denial, persistence matrix complete.',flush=True)
