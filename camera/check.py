"""Run on a disposable emulator, never on the owner's phone."""
import os,subprocess,time,re,xml.etree.ElementTree as ET
from pathlib import Path
def adb(*a):return subprocess.check_output(['adb',*map(str,a)],timeout=35)
def sh(*a):return adb('shell',*a).decode().strip()
assert os.environ['GITHUB_ACTIONS']=='true' and sh('getprop','ro.kernel.qemu')=='1'
p=Path('evidence');p.mkdir(exist_ok=True)
pkg='com.axiomos.cam'
def screen(name):
    time.sleep(2)
    (p/(name+'.png')).write_bytes(adb('exec-out','screencap','-p'))
    sh('uiautomator','dump','/sdcard/ui.xml')
    data=adb('exec-out','cat','/sdcard/ui.xml')
    (p/(name+'.xml')).write_bytes(data)
    return {n.get('content-desc'):n for n in ET.fromstring(data).iter('node') if n.get('content-desc')}
def tap(t,name):
    assert name in t, (name,list(t))
    x,y,r,b=map(int,re.findall('[0-9]+',t[name].get('bounds')))
    sh('input','tap',(x+r)//2,(y+b)//2)
def file(ext):
    for _ in range(12):
        paths=sh('ls','/sdcard/DCIM/AxiomCam').splitlines()
        if any(s.endswith(ext) and s.startswith('AX_') for s in paths):break
        time.sleep(1)
    name=next(s for s in paths if s.startswith('AX_') and s.endswith(ext))
    data=adb('exec-out','cat','/sdcard/DCIM/AxiomCam/'+name)
    assert len(data)>2000 and (data.startswith(b'\xff\xd8') and data.endswith(b'\xff\xd9') if ext=='jpg' else b'ftyp' in data[:40] and b'moov' in data)
    (p/('capture.'+ext)).write_bytes(data)
    print(name,len(data),flush=True)
try:
    sh('wm','size','720x1600');sh('wm','density','320')
    assert b'Success' in adb('install','stage/AxiomCam.apk')
    sh('pm','grant',pkg,'android.permission.CAMERA')
    sh('logcat','-c')
    sh('am','start','-W','-n',pkg+'/.CameraActivity')
    time.sleep(4)
    tree=screen('camera')
    assert 'Camera status' not in tree, tree['Camera status'].attrib
    tap(tree,'Toggle grid');tap(tree,'Photo adjustments')
    sliders=screen('tone');tap(sliders,'Shadows');sh('input','tap',402,921)
    tap(tree,'Photo adjustments');tap(tree,'Take photo')
    time.sleep(3);screen('stored');file('jpg')
    tap(tree,'Switch camera');time.sleep(2)
    other=screen('front');assert 'Camera status' not in other
    tap(other,'Switch camera');time.sleep(4)
    tap(tree,'Video mode');time.sleep(3)
    video=screen('video');tap(video,'Record video')
    recording=screen('recording');tap(recording,'Stop recording')
    time.sleep(3);screen('done');file('mp4')
    sh('input','keyevent','HOME');time.sleep(2)
    sh('am','start','-W','-n',pkg+'/.CameraActivity')
    time.sleep(4);end=screen('reopened');assert 'Camera status' not in end
    assert pkg not in sh('logcat','-b','crash','-d')
finally:
    (p/'debug.txt').write_bytes(adb('logcat','-d','-t','500'))
