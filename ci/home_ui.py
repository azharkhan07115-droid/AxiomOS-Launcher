"""Exercise actual release UI on a disposable CI emulator, using visible accessibility labels."""
import os, re, subprocess, time, xml.etree.ElementTree as ET
from pathlib import Path
def adb(*args):
    return subprocess.check_output(["adb", *map(str,args)],timeout=35)
def shell(*args):
    return adb('shell',*args).decode().strip()
assert os.getenv("GITHUB_ACTIONS") == "true" and shell("getprop","ro.kernel.qemu") == "1"
path = Path("evidence")
activity = "com.axiomos.launcher/dev.vitreo.launcher.MainActivity"
def capture(name):
    time.sleep(1.8)
    (path/(name+".png")).write_bytes(adb("exec-out","screencap","-p"))
    shell("uiautomator","dump","/sdcard/tree.xml")
    raw=adb("exec-out","cat","/sdcard/tree.xml")
    (path/(name+".xml")).write_bytes(raw)
    return list(ET.fromstring(raw).iter("node"))
def find(tree, label):
    for node in tree:
        if label in [node.get('text'), node.get('content-desc')]:
            return node
    raise AssertionError((label,[(n.get("text"),n.get("content-desc")) for n in tree][:50]))
def tap(tree,label):
    x,y,r,b=map(int,re.findall(r'\d+',find(tree,label).get('bounds')))
    shell("input","tap",(x+r)//2,(y+b)//2)
def back():
    shell("input","keyevent","BACK")
    time.sleep(2)
def widgets(tree):
    for prefix in ["Calendar,","Clock,"]:
        node=next(n for n in tree if n.get("content-desc","").startswith(prefix))
        x,y,r,b=map(int,re.findall(r'\d+',node.get("bounds")))
        assert abs((r-x)-(b-y)) <= 3, node.attrib
        print(prefix, node.get("bounds"),flush=True)
tree=capture("portrait")
widgets(tree)
tap(tree,"Recent apps")
panel=capture("empty")
find(panel,"Find an app")
find(panel,"Axiom Space")
back()
tap(tree,"Control Center")
controls=capture("controls")
assert any("brightness" in str(n.attrib).lower() for n in controls)
find(controls,"Choose keyboard")
tap(controls,"Open Notification Center")
notices=capture("notices")
find(notices,"Notification Center")
tap(notices,"Enable Notification Center")
access=capture("permission")
find(access,"Open Android Settings")
back()
back()
ime = "com.axiomos.launcher/dev.vitreo.launcher.keyboard.VitreoKeyboard"
shell("ime","enable",ime)
shell("ime","set",ime)
assert "VitreoKeyboard" in shell("settings","get","secure","default_input_method")
# A system app can also be called Search. Require the launcher's own shortcut.
tap(tree, "Search installed apps")
search=capture("spotlight")
assert any("EditText" in n.get("class","") and n.get("package") == "com.axiomos.launcher" for n in search)
find(search,"Suggestions")
assert "VitreoKeyboard" in shell("dumpsys","input_method")

shell("input","text","settings")
filtered=capture("results")
find(filtered,"Settings")
find(filtered,"Apps")
shell("input","text","zzzzzzz")
empty=capture("no-results")
find(empty,"No Results")
tap(empty,"Cancel")
time.sleep(2)
shell("am","start","-W","-n",activity)
tree=capture("before-launch")
tap(tree,"Settings")
time.sleep(2)
def settings_open():
    shell("uiautomator","dump","/sdcard/settings.xml")
    root = ET.fromstring(adb("exec-out","cat","/sdcard/settings.xml"))
    assert any(n.get("package") == "com.android.settings" for n in root.iter("node"))

settings_open()
shell("am","start","-W","-n",activity)
tree=capture("returned")
tap(tree,"Recent apps")
panel=capture("recent")
assert not any(n.get("text") == "Find an app" for n in panel)
find(panel,"Settings")
tap(panel,"Settings")
time.sleep(2)
settings_open()
shell("am","start","-W","-n",activity)
time.sleep(2)
shell("settings","put","system","font_scale","1.35")
time.sleep(3)
large=capture("large-type")
widgets(large)
find(large,"Control Center")
shell("settings","put","system","font_scale","1.0")
print("Home, widgets, switcher, controls, Spotlight, app launch, re-entry and large type passed")
