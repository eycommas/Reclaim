"""Drives the release build on an emulator. Work branch only, never merged."""
import os, re, subprocess as sp, sys, time, xml.etree.ElementTree as E
OUT = sys.argv[1]; APKS = sys.argv[2]; os.makedirs(OUT, exist_ok=True)
PKG = 'com.reclaimapp'
SVC = PKG + '/com.flx_apps.digitaldetox.system_integration.DetoxDroidAccessibilityService'
log = open(f'{OUT}/log.txt', 'w'); n = 0
def say(*a):
    t = ' '.join(str(x) for x in a); print(t, flush=True); log.write(t + '\n'); log.flush()
def adb(*a, t=90):
    try: r = sp.run(['adb', *a], capture_output=True, text=True, timeout=t); return (r.stdout + r.stderr).strip()
    except sp.TimeoutExpired: return 'TIMEOUT'
def sh(c, t=90): return adb('shell', c, t=t)
def shot(name):
    global n; n += 1; f = f'{OUT}/{n:02d}-{name}'
    open(f + '.png', 'wb').write(sp.run(['adb', 'exec-out', 'screencap', '-p'], capture_output=True).stdout)
    if name.startswith('readme'): say('shot', name); return
    sp.run(['convert', f + '.png', '-resize', '50%', '-quality', '80', f + '.jpg']); os.remove(f + '.png'); say('shot', f'{n:02d}-{name}')
def nodes():
    for _ in range(4):
        sh('uiautomator dump /sdcard/w.xml'); x = sh('cat /sdcard/w.xml')
        try: root = E.fromstring(x[x.index('<?xml'):] if '<?xml' in x else x); break
        except Exception: time.sleep(1.5)
    else: return []
    r = []
    for e in root.iter('node'):
        b = list(map(int, re.findall(r'-?\d+', e.get('bounds', '[0,0][0,0]'))))
        r.append(((e.get('text') or e.get('content-desc') or '').strip(), b, e))
    return r
def texts(name=None):
    t = [a for a, _, _ in nodes() if a]; say('TEXT', name or '', '|', ' ¦ '.join(t)[:2600]); return t
def find(q, exact=True):
    for t, b, e in nodes():
        if (t.lower() == q.lower()) if exact else (q.lower() in t.lower()):
            if b[2] > b[0] and b[3] > b[1]: return b
def click(b): sh(f'input tap {(b[0]+b[2])//2} {(b[1]+b[3])//2}'); time.sleep(1.6)
def tap(q, exact=True, scroll=8, must=True):
    for i in range(scroll + 1):
        b = find(q, exact)
        if b and b[3] < (1500 if i < scroll else 1561): click(b); say('tap', q); return True
        if i < scroll: sh('input swipe 360 1150 360 560 350'); time.sleep(.9)
    say('MISSING' if must else 'not there', q)
    if must: shot('missing'); texts('missing')
    return False
def back(k=1):
    for _ in range(k): sh('input keyevent BACK'); time.sleep(1.2)
def top():
    for _ in range(4): sh('input swipe 360 500 360 1350 150')
    time.sleep(.8)
def start(): sh(f'am start -W -n {PKG}/com.flx_apps.digitaldetox.MainActivity'); time.sleep(4)
def install(f, *a): r = adb('install', '-r', *a, f'{APKS}/{f}', t=240); say('INSTALL', f, '->', r[-160:]); return 'Success' in r
def service(on=True):
    sh(f'settings put secure enabled_accessibility_services {SVC if on else "null"}'); sh(f'settings put secure accessibility_enabled {int(on)}'); time.sleep(3)
def alive(): say('service bound:', 'DetoxDroidAccessibilityService' in sh('dumpsys accessibility | grep -A3 "Bound services"') or sh('dumpsys accessibility | grep -i "bound services" -A4'))
def crashes(tag):
    c = sh('logcat -b crash -d'); c = '\n'.join(l for l in c.splitlines() if l.strip() and 'beginning of' not in l)
    say('CRASHES', tag, len(re.findall('FATAL', c))); open(f'{OUT}/crash.txt', 'a').write(f'== {tag}\n{c}\n')
def notif():
    d = sh('dumpsys notification --noredact'); k = d.find(f'pkg={PKG}'); say('notification shown:', k >= 0); return k >= 0

sh('wm size 720x1560; wm density 300; settings put system screen_off_timeout 1800000; svc power stayon true')
for s in ('window_animation_scale', 'transition_animation_scale', 'animator_duration_scale'): sh(f'settings put global {s} 0')
sh('input keyevent 82')
exec(open(os.path.join(os.path.dirname(__file__), 'steps.py')).read())
sh('logcat -d > /sdcard/l.txt'); adb('pull', '/sdcard/l.txt', f'{OUT}/logcat.txt')
