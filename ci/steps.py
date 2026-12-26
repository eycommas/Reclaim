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

TODAY, GROUPS, STATS, SETTINGS = 'Today', 'Groups', 'Statistics', 'Settings'
def tab(name):
    b = [b for t, b, _ in nodes() if t == name]
    if not b: say('MISSING tab', name); shot('missing'); texts(); return
    click(max(b, key=lambda x: x[1])); time.sleep(1.5)
def home(first=None):
    first = first or TODAY; start()
    for _ in range(6):
        b = [b for t, b, _ in nodes() if t == first and b[1] > 1300]
        if b: click(b[0]); break
        back()
    top()
def newgroup(template, lock=False):
    home(); tab(GROUPS); tap('New group'); tap(template); tap('Continue')
    if lock: shot('setup-how')
    tap('Create group'); time.sleep(3)
def s_setup():
    install('new.apk'); perms(); start(); shot('onboarding'); tap('Skip setup', must=False); tap('Skip', scroll=0, must=False); service()
    for p in (YT, YM): sh(f'pm grant {p} android.permission.POST_NOTIFICATIONS')
    start(); time.sleep(3); shot('home-empty'); texts('home empty'); alive()
    sh(f'monkey -p {CON} -c android.intent.category.LAUNCHER 1'); time.sleep(70)
def s_groups():
    tab(GROUPS); shot('groups-empty')
    newgroup('Videos and games', True); shot('group-video'); texts('group'); sh('input swipe 360 1200 360 500 300'); time.sleep(1); shot('group-video-2')
    newgroup('Shopping'); newgroup('Gambling and porn'); newgroup('Social feeds'); home(); shot('home'); texts('home'); tab(GROUPS); shot('groups'); texts('groups')
    sh(f'monkey -p {YT} -c android.intent.category.LAUNCHER 1'); time.sleep(100); home(); time.sleep(2); shot('home-used'); texts('home used'); tab(GROUPS); shot('groups-used')
def s_page():
    tap('Videos and games'); shot('page'); tap('Turn gray'); shot('sheet-gray'); texts('sheet gray'); tap('Time', scroll=0); shot('pick-gray'); back()
    tap('How it works', scroll=0, must=False); shot('gray-settings'); back(1)
    tap('Break endless scrolling', scroll=3); shot('sheet-scroll'); back()
    tap('Wait before opening', scroll=4); shot('sheet-wait'); switch_first(); time.sleep(1); shot('sheet-wait-on'); texts('wait on'); back(); shot('page-wait-on')
    top(); tap('Edit', scroll=0); shot('sheet-edit'); texts('edit'); tap('How much', scroll=0, must=False); shot('budget'); back()
    top(); tap('More', scroll=0, must=False); shot('menu'); back()
def switch_first():
    b = [b for t, b, e in nodes() if e.get('checkable') == 'true']
    if b: click(b[-1])
    else: say('MISSING checkable')
def s_stats():
    home(); tab(STATS); time.sleep(4); shot('stats'); texts('stats')
    for m in ('unlocks', 'reels', 'screen'):
        if tap(m, scroll=0, must=False): shot('stats-' + m)
    sh('input swipe 360 1200 360 400 300'); time.sleep(1); shot('stats-2'); sh('input swipe 360 1200 360 400 300'); time.sleep(1); shot('stats-3'); texts('stats 3')
    top(); tap('7 days', scroll=0); shot('period'); texts('period'); tap('14 days', scroll=0); time.sleep(3); shot('stats-14')
    sh('input tap 600 640'); time.sleep(3); shot('stats-14-day'); tap('14 days', scroll=0); tap('7 days', scroll=0); time.sleep(3); shot('stats-7')
    tap('7 days', scroll=0); tap('Custom range', scroll=0); time.sleep(2); shot('custom'); back(); tap('Today', scroll=0); home(); tap('unlocks', scroll=0); shot('from-tile')
def s_settings():
    home(); tab(SETTINGS); shot('settings'); texts('settings')
    for i in range(2, 6): sh('input swipe 360 1200 360 420 300'); time.sleep(1); shot(f'settings-{i}')
    top(); tap('Emergency Brake'); shot('brake-off'); switch_first(); back(); top(); tap('Pause Button'); switch_first(); shot('pause-page'); back()
def s_moments():
    home(); sh('input swipe 360 1200 360 500 300'); time.sleep(1); tap('Pause', scroll=1); time.sleep(1); shot('paused'); tap('Resume', scroll=1); shot('resumed')
    tap('Emergency Brake', scroll=1); shot('brake-sheet'); texts('brake'); tap('30min', exact=False, scroll=0); time.sleep(2); shot('braking'); texts('braking'); tab(GROUPS); shot('groups-braking'); tap('Videos and games'); shot('page-braking'); back(); tab(TODAY)
    top(); tap('Brake', exact=False, scroll=0); time.sleep(1); shot('stop-refused'); sh('input swipe 360 1200 360 500 300'); tap('Brake is on', scroll=1); shot('brake-page'); tap('Undo', must=False); time.sleep(2)
    home(); tap('Running', scroll=0); time.sleep(2); shot('stopped'); texts('stopped'); tap('Start Reclaim', scroll=2); time.sleep(3); top(); shot('started'); alive()
def s_dark():
    sh('cmd uimode night yes'); time.sleep(3); home(); shot('dark-home'); tab(GROUPS); shot('dark-groups'); tap('Videos and games'); shot('dark-page'); back(); tab(STATS); time.sleep(3); shot('dark-stats'); tab(SETTINGS); shot('dark-settings')
    tap('Forest', scroll=1); tap('Pure black', scroll=1); tab(TODAY); top(); shot('black-forest'); tab(SETTINGS); tap('Pure black', scroll=1); tap('Sunset', scroll=1); tab(TODAY); shot('dark-sunset'); sh('cmd uimode night no'); time.sleep(3); shot('light-sunset'); tab(SETTINGS); tap('Automatic', scroll=1, must=False); shot('light-auto'); tap('Reclaim', scroll=0)
def s_turkish():
    global TODAY, GROUPS, STATS, SETTINGS
    sh(f'cmd locale set-app-locales {PKG} --user 0 --locales tr'); time.sleep(3); TODAY, GROUPS, STATS, SETTINGS = 'Bugün', 'Gruplar', 'İstatistik', 'Ayarlar'
    home(); time.sleep(2); shot('tr-home'); tab(GROUPS); shot('tr-groups'); tap('Videos and games'); shot('tr-page'); tap('Griye çevir'); shot('tr-sheet'); back(); tap('Düzenle', scroll=0); shot('tr-edit'); back(2)
    tab(STATS); time.sleep(3); shot('tr-stats'); tap('7 gün', scroll=0); shot('tr-period'); back(); tab(SETTINGS); shot('tr-settings')
    sh('settings put system font_scale 1.5'); time.sleep(3); home(); shot('tr-big-home'); tab(GROUPS); shot('tr-big-groups'); tap('Videos and games'); shot('tr-big-page'); back(); tab(STATS); time.sleep(3); shot('tr-big-stats'); sh('settings put system font_scale 1.0')
for name, f in (('setup', s_setup), ('groups', s_groups), ('page', s_page), ('stats', s_stats), ('settings', s_settings), ('moments', s_moments), ('dark', s_dark), ('turkish', s_turkish)): step(name, f)
