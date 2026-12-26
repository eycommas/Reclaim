YT, YM, CON = 'com.google.android.youtube', 'com.google.android.apps.youtube.music', 'com.google.android.contacts'
def perms():
    sh(f'appops set {PKG} GET_USAGE_STATS allow; appops set {PKG} SYSTEM_ALERT_WINDOW allow')
    for p in ('POST_NOTIFICATIONS', 'WRITE_SECURE_SETTINGS'): sh(f'pm grant {PKG} android.permission.{p}')
def openapp(p, name, wait=9):
    sh('input keyevent HOME'); time.sleep(5)
    sh(f'monkey -p {p} -c android.intent.category.LAUNCHER 1'); time.sleep(wait); shot(name)
    w = sh("dumpsys window windows | grep -E 'Window #|mViewVisibility' | grep -c reclaimapp"); f = sh("dumpsys window | grep -E 'mCurrentFocus|mFocusedApp'")
    say('OPEN', name, '| reclaim windows', w, '|', f.replace('\n', ' ')[:260], '| gray', sh('settings get secure accessibility_display_daltonizer_enabled'))
def step(name, f):
    say(f'\n=== {name}')
    try: f()
    except Exception as e: say('STEP FAILED', name, repr(e)); shot('failed')
    crashes(name)
def home():
    sh('am force-stop com.google.android.documentsui'); start()
    for _ in range(6):
        t = [a for a, _, _ in nodes()]
        if 'Your groups' in t or 'Grupların' in t or 'About & settings' in t or 'Hakkında ve ayarlar' in t: break
        back()
    top()
PAUSE = f'{PKG}/com.flx_apps.digitaldetox.system_integration.PauseTileService'
def switch(label):
    for i in range(8):
        b = [b for t, b, _ in nodes() if t == label and b[3] < 1330]
        if b: b = b[0]; sh(f'input tap 640 {(b[1]+b[3])//2 + 10}'); time.sleep(1.5); say('switch', label); return True
        sh('input swipe 360 1050 360 650 350'); time.sleep(.9)
    say('MISSING switch', label); shot('missing'); return False
def newgroup(app, lock=True):
    home(); tap('New group'); tap('Start empty'); tap(app); tap('Continue')
    if lock: switch('Lock')
    shot('how'); tap('Create group'); time.sleep(3)
def pause(): 
    sh('cmd statusbar expand-settings'); time.sleep(3); say('tile', sh(f'cmd statusbar click-tile {PAUSE}')); time.sleep(3); shot('tiles'); sh('cmd statusbar collapse'); time.sleep(1)

def s_setup():
    install('newkey.apk'); perms(); start(); tap('Skip setup', must=False); tap('Skip', scroll=0, must=False); service()
    for p in (YT, YM): sh(f'pm grant {p} android.permission.POST_NOTIFICATIONS')
    sh(f'monkey -p {CON} -c android.intent.category.LAUNCHER 1'); time.sleep(45)
def s_locks():
    newgroup('YouTube'); newgroup('YouTube Music'); home(); shot('home-groups'); texts('home groups')
    openapp(YT, 'yt-locked'); openapp(YM, 'music-locked'); openapp(CON, 'contacts-free')
def s_pause():
    home(); tap('Pause Button'); b = [b for t, b, e in nodes() if e.get('checkable') == 'true']; click(b[0]); time.sleep(1)
    for _ in range(3): sh('input swipe 360 1200 360 400 300')
    time.sleep(1); tap('Advanced', scroll=0); 
    for _ in range(2): sh('input swipe 360 1200 360 400 300')
    time.sleep(1); shot('pause-advanced')
    b = [b for t, b, _ in nodes() if t == 'Affected groups'][-1]; click(b); shot('groups-dialog'); texts('dialog')
    tap('Group 2', scroll=0); shot('groups-dialog-2')
    for k in ('Save', 'OK', 'Done', 'Close'):
        if tap(k, scroll=0, must=False): break
    shot('pause-set'); texts('pause set')
    say(sh(f'cmd statusbar add-tile {PAUSE}')); time.sleep(2); sh('input keyevent HOME'); time.sleep(6); pause()
    openapp(YT, 'yt-while-paused'); openapp(YM, 'music-while-paused')
    home(); shot('home-paused'); texts('home paused'); sh('input keyevent HOME'); time.sleep(6); pause()
    openapp(YT, 'yt-after-resume'); openapp(YM, 'music-after-resume')
def swipe_away(tag):
    sh('cmd statusbar expand-notifications'); time.sleep(3); shot(tag + '-before'); sh('input swipe 150 764 715 764 120')
    time.sleep(.4); shot(tag + '-just-after'); time.sleep(4); shot(tag + '-after'); say(tag, 'after swipe:'); r = notif(); sh('cmd statusbar collapse'); return r
def s_pin():
    sh('input keyevent HOME'); time.sleep(5); notif(); swipe_away('unpinned')
    home(); tap('About & settings'); switch('Pin the notification'); shot('pinned'); sh('input keyevent HOME'); time.sleep(6); notif(); swipe_away('pinned'); swipe_away('pinned-again')
def s_update():
    home(); tap('About & settings')
    for i in range(8):
        b = find('Check now')
        if b and b[3] < 1450: break
        sh('input swipe 360 1050 360 650 350'); time.sleep(1)
    x, y = (b[0] + b[2]) // 2, (b[1] + b[3]) // 2
    sh(f'input tap {x} {y}'); shot('check-0'); time.sleep(1); shot('check-1'); time.sleep(1); shot('check-2')
    sh('svc wifi disable; svc data disable'); time.sleep(5); sh(f'input tap {x} {y}'); time.sleep(1); shot('check-offline'); time.sleep(1); shot('check-offline-2'); sh('svc wifi enable; svc data enable')
    say(sh(f'dumpsys jobscheduler | grep -A40 "{PKG}" | grep -iE "PERIODIC|Required constraints" | head'))
def low(q):
    b = find(q, exact=False)
    if b: click(b); say('low tap', q)
    else: say('MISSING low', q); shot('missing')
    return b
def s_backup():
    home(); tap('About & settings'); tap('Save settings to a file'); shot('export')
    box = [e.get('checked') for t, b, e in nodes() if e.get('checkable') == 'true']; say('box', box[-1:])
    if box and box[-1] == 'false': low('Include usage history')
    b = find('Save'); click(b); time.sleep(5); low('SAVE'); time.sleep(4); shot('exported'); say(sh('ls -la /sdcard/Download'))
    sh('cp /sdcard/Download/*.json /sdcard/x.json'); adb('pull', '/sdcard/x.json', f'{OUT}/backup.json')
    home(); say('clearing app data', sh(f'pm clear {PKG}')); perms(); start(); tap('Skip setup', must=False); tap('Skip', scroll=0, must=False); service(); time.sleep(2); shot('cleared-home')
    tap('About & settings'); tap('Restore settings from a file'); time.sleep(4); shot('open-file'); b = [b for t, b, _ in nodes() if t.startswith('reclaim-')][-1]; click(b); time.sleep(4); shot('restore-preview'); texts('restore')
    low('Restore and restart'); time.sleep(8); start(); time.sleep(3); top(); shot('restored-home'); texts('restored home'); service(); alive()
    tap('More', must=False); time.sleep(2); shot('restored-usage')
def s_turkish():
    sh(f'cmd locale set-app-locales {PKG} --user 0 --locales tr'); time.sleep(2); home(); shot('tr-home')
    tap('Duraklat', exact=False); shot('tr-pause')
    for _ in range(4): sh('input swipe 360 1200 360 400 300')
    time.sleep(1); shot('tr-pause-2'); low('Gelişmiş'); 
    for _ in range(2): sh('input swipe 360 1200 360 400 300')
    time.sleep(1); shot('tr-pause-3')

def s_migrate():
    install('old.apk'); perms(); start(); tap('Skip setup', must=False); tap('Skip', scroll=0, must=False); service()
    tap('New group'); tap('Videos and games'); tap('Continue'); tap('Create group'); top()
    tap('Feature settings'); tap('Break "Doom Scrolling"'); tap('Strict'); shot('old-strict'); back(2); top(); tap('Feature settings'); tap('Hide parts of apps', must=False); texts('old hide'); shot('old-hide')
    tap('YouTube: hide the feed', exact=False, must=False); back(3); home(); shot('old-home')
    install('transition.apk'); home(); tap('Videos and games'); top(); shot('migrated-group'); texts('migrated group')
    tap('Feature settings'); tap('Break "Doom Scrolling"'); shot('migrated-strict'); tap('Relaxed'); back(1); top(); tap('Feature settings'); tap('Hide parts of apps'); shot('migrated-hide'); say('checked', [(e.get('checked')) for t, b, e in nodes() if e.get('checkable') == 'true'])
    home(); tap('New group'); tap('Start empty'); tap('YouTube Music'); tap('Continue'); tap('Create group'); top(); tap('Feature settings'); tap('Break "Doom Scrolling"'); shot('new-group-strict'); say('new group', [(e.get('checked')) for t, b, e in nodes() if e.get('checkable') == 'true'])
    home(); tap('Videos and games'); top(); tap('Feature settings'); tap('Break "Doom Scrolling"'); shot('old-group-relaxed'); say('old group', [(e.get('checked')) for t, b, e in nodes() if e.get('checkable') == 'true'])
def s_reset():
    adb('uninstall', PKG); s_setup(); newgroup('YouTube'); newgroup('YouTube Music')
    home(); tap('Pause Button'); b = [b for t, b, e in nodes() if e.get('checkable') == 'true']; click(b[0])

def s_update_path():
    say('android', sh('getprop ro.build.version.release'))
    install('old.apk'); perms(); start(); tap('Skip setup', must=False); tap('Skip', scroll=0, must=False); service()
    tap('New group'); tap('Videos and games'); tap('Continue'); tap('Create group')
    sh(f'monkey -p {CON} -c android.intent.category.LAUNCHER 1'); time.sleep(130)
    install('transition.apk'); say(sh(f'dumpsys package {PKG} | grep -E "versionName|PackageSignatures"')); alive(); home(); shot('transition'); texts('after transition'); crashes('transition')
    install('oldkey.apk'); install('newkey.apk'); say(sh(f'dumpsys package {PKG} | grep -E "versionName|PackageSignatures"')); alive(); home(); shot('newkey'); texts('after newkey')
def s_seed2():
    tap('New group'); tap('Start empty'); tap('Continue'); tap('30 min'); tap('Create group'); time.sleep(3); top()
    b = find('no apps or websites yet', exact=False); sh(f'input tap {b[0]+90} {b[3]-22}'); time.sleep(2); tap('Contacts'); back(1); time.sleep(4); top(); shot('seeded'); texts('seeded')
for name, f in (('update path', s_update_path), ('seed', s_seed2)): step(name, f)
