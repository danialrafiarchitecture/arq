from pathlib import Path
import subprocess
adb=str(Path('.tools/android-sdk/platform-tools/adb.exe').resolve());serial='emulator-5580';pkg='com.ledgerai.personal.benchmark'
import json
_owned=json.loads(Path('.tools/v6/emulator-ownership.json').read_text(encoding='utf-8-sig'))
assert _owned['serial']==serial and _owned['avd']=='Ledger_QA','Owned QA emulator required'
def _ownedcall(*args):return subprocess.check_output([adb,'-s',serial,*args],encoding='utf-8').strip()
assert _ownedcall('emu','avd','name').splitlines()[0]=='Ledger_QA'
assert _ownedcall('shell','getprop','ro.hardware') in ('ranchu','goldfish'),'Physical devices are forbidden'

def call(*a):return subprocess.check_output([adb,'-s',serial,*a],encoding='utf-8',errors='replace')
def run(name,cls,count):
 s=call('shell','am','instrument','-w','-r','-e','class','com.ledgerai.personal.'+cls,pkg+'.test/androidx.test.runner.AndroidJUnitRunner');Path('.tools/v6/'+name+'.txt').write_text(s,encoding='utf-8');assert f'OK ({count} test' in s and 'FAILURES!!!' not in s,s[-5500:];print(name+' passed',flush=True)
try:
 call('shell','wm','size','1080x2340');call('shell','wm','density','480');call('shell','settings','put','system','font_scale','1.3')
 run('v032-small-header','CaptureUiTest#aBellPrecedesVisibilityAndUnreadReadDoesNotApprove',1)
 out=Path('.tools/v6/v032-visual');out.mkdir(exist_ok=True)
 (out/'small-wallet-bell.png').write_bytes(subprocess.check_output([adb,'-s',serial,'exec-out','run-as',pkg,'cat','files/v032-ui/wallet-bell.png']))
 call('shell','wm','size','reset');call('shell','wm','density','reset');call('shell','settings','put','system','font_scale','1.0')
 call('shell','cmd','overlay','enable-exclusive','--category','com.android.internal.systemui.navbar.threebutton')
 run('v032-threebutton','V0311cInsetTest',8)
finally:
 call('shell','wm','size','reset');call('shell','wm','density','reset');call('shell','settings','put','system','font_scale','1.0');call('shell','cmd','overlay','enable-exclusive','--category','com.android.internal.systemui.navbar.gestural')
