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
def run(name, methods, count):
    classes=','.join('com.ledgerai.personal.'+method for method in methods)
    output=call('shell','am','instrument','-w','-r','-e','class',classes,
                pkg+'.test/androidx.test.runner.AndroidJUnitRunner')
    Path('.tools/v6',name+'.txt').write_text(output,encoding='utf-8')
    assert f'OK ({count} test' in output and 'FAILURES!!!' not in output, output[-5500:]
    print(name+' passed',flush=True)

try:
    call('shell','wm','size','1080x2400')
    call('shell','wm','density','480')
    call('shell','settings','put','system','font_scale','1.3')
    call('shell','cmd','overlay','enable-exclusive','--category','com.android.internal.systemui.navbar.threebutton')
    run('v033-insets-compact-threebutton',['V0311cInsetTest'],11)

    call('shell','cmd','overlay','enable-exclusive','--category','com.android.internal.systemui.navbar.gestural')
    call('shell','wm','size','1600x2560')
    call('shell','wm','density','320')
    call('shell','settings','put','system','font_scale','1.0')
    call('shell','wm','user-rotation','lock','1')
    run('v033-ime-tablet-landscape',[
        'V0311cInsetTest#feedbackNotesKeepBothFieldsAndSavingReachableWithKeyboard',
        'V0311cInsetTest#optionSearchAndChatKeepTheirInputsAboveKeyboard',
    ],2)
finally:
    call('shell','wm','user-rotation','free')
    call('shell','wm','size','reset')
    call('shell','wm','density','reset')
    call('shell','settings','put','system','font_scale','1.0')
    call('shell','cmd','overlay','enable-exclusive','--category','com.android.internal.systemui.navbar.gestural')
