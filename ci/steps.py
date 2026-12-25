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
def newgroup(app, limit=None, lock=True):
    home(); tap('New group'); tap('Start empty')
    if app: tap(app)
    tap('Continue')
    if limit: tap(limit)
    if lock: tap('Lock')
    tap('Create group'); time.sleep(3)

def s_setup():
    install('old.apk'); perms(); start(); tap('Skip setup', must=False); tap('Skip', scroll=0, must=False); service()
    tap('New group'); tap('Videos and games'); tap('Continue'); tap('Create group'); back(1)
    sh(f'monkey -p {CON} -c android.intent.category.LAUNCHER 1'); time.sleep(130)
    install('transition.apk'); start(); shot('home-after-update'); alive()
def s_seed():
    newgroup(None, '30 min', lock=False); top()
    b = find('no apps or websites yet', exact=False); sh(f'input tap {b[0]+90} {b[3]-22}'); time.sleep(2)
    shot('app-list'); tap('Contacts'); shot('app-list-2'); back(1); time.sleep(4); top(); shot('seeded-group'); texts('seeded group')
def s_group_settings():
    tap('Feature settings'); tap('Wait and lock'); shot('fs-lock'); texts('fs lock'); back(1); time.sleep(1); shot('after-back')
    for k in ('Turn gray', 'Break "Doom Scrolling"', 'Hide parts of apps'):
        if not find('These settings hold', exact=False): top(); tap('Feature settings')
        tap(k); shot('fs-' + k.split()[0].lower()); texts(k); sh('input swipe 360 1250 360 450 300'); time.sleep(1); shot('fs2-' + k.split()[0].lower()); back(1); time.sleep(1)
def s_locks():
    newgroup('YouTube'); top(); shot('group-yt'); newgroup('YouTube Music'); home(); sh('input swipe 360 1150 360 500 350'); time.sleep(1); shot('home-groups'); texts('home groups')
    openapp(YT, 'yt-locked'); openapp(YM, 'music-locked')
def s_pause():
    home(); tap('Pause Button'); shot('pause-off'); texts('pause')
    sw = [b for t, b, e in nodes() if e.get('checkable') == 'true']; say('switches', len(sw))
    if sw: click(sw[0])
    time.sleep(2); shot('pause-on'); texts('pause on'); top()
    tap('Affected groups'); shot('pause-groups'); texts('affected groups')
    tap('YouTube Music', must=False); shot('pause-groups-2'); tap('Save', scroll=0, must=False) or tap('OK', scroll=0, must=False) or tap('Done', scroll=0, must=False)
    top(); shot('pause-set'); texts('pause set')
    sh('input keyevent HOME'); time.sleep(6); notif()
    sh('cmd statusbar expand-notifications'); time.sleep(2); shot('shade'); tap('Pause', scroll=0, must=False); time.sleep(2); shot('shade-paused'); sh('cmd statusbar collapse')
    openapp(YT, 'yt-while-paused'); openapp(YM, 'music-while-paused')
    home(); shot('home-paused'); texts('home paused')
    sh('cmd statusbar expand-notifications'); time.sleep(2); tap('Resume', scroll=0, must=False); time.sleep(2); sh('cmd statusbar collapse')
    openapp(YT, 'yt-after-resume')
def s_about():
    home(); tap('About & settings'); shot('about'); texts('about')
    tap('Check now', exact=False); time.sleep(6); shot('update-checked'); say([t for t, _, _ in nodes() if 'latest' in t.lower() or 'GitHub' in t or 'version' in t.lower()])
    tap('Pin the notification'); shot('pinned'); sh('input keyevent HOME'); time.sleep(6); notif()
    for i in range(2):
        sh('cmd statusbar expand-notifications'); time.sleep(2); shot('pin-before'); b = find('Reclaim', exact=False)
        if b: y = (b[1] + b[3]) // 2; sh(f'input swipe 120 {y} 700 {y} 120')
        time.sleep(1); shot('pin-after'); time.sleep(4); say('after swipe:'); notif()
    sh('cmd statusbar collapse')
def s_backup():
    home(); tap('About & settings'); tap('Save settings to a file'); shot('export-dialog'); texts('export'); tap('Include usage history', scroll=0); shot('export-dialog-2'); tap('Save', scroll=0); time.sleep(4); shot('saf'); texts('saf')
    tap('SAVE', scroll=0, must=False); time.sleep(4); shot('exported'); say(sh('ls -la /sdcard/Download /sdcard/Documents'))
    sh('cp /sdcard/Download/*.json /sdcard/x.json'); adb('pull', '/sdcard/x.json', f'{OUT}/backup.json')
    tap('Restore settings from a file'); time.sleep(4); shot('saf-open'); texts('saf open'); tap('reclaim-', exact=False, scroll=0, must=False); time.sleep(4); shot('restore-preview'); texts('restore')
    tap('Restore and restart', scroll=0, must=False); time.sleep(8); shot('restored'); start(); time.sleep(3); shot('restored-home'); alive()
def s_turkish():
    say(sh(f'cmd locale set-app-locales {PKG} --user 0 --locales tr')); home(); shot('tr-home')
    tap('Duraklatma Düğmesi', must=False) or tap('Duraklat', exact=False); shot('tr-pause'); texts('tr pause'); home()
    tap('Hakkında', exact=False); shot('tr-about-1'); sh('input swipe 360 1250 360 350 300'); time.sleep(1); shot('tr-about-2'); sh('input swipe 360 1250 360 350 300'); time.sleep(1); shot('tr-about-3'); tap('Ayarları bir dosyaya kaydet', must=False); shot('tr-export')
for name, f in (('setup', s_setup), ('seed', s_seed), ('group settings', s_group_settings), ('locks', s_locks), ('pause', s_pause), ('about', s_about), ('backup', s_backup), ('turkish', s_turkish)): step(name, f)
