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

import json, random, datetime as dt
def raw(x, y, wait=2): sh(f'input tap {x} {y}'); time.sleep(wait)   # without a dump: a dump switches every accessibility service off for a moment
def low(q):
    b = find(q, exact=False)
    if b: click(b); say('low tap', q)
    else: say('MISSING low', q); shot('missing')
    return b
def switch_first():
    b = [b for t, b, e in nodes() if e.get('checkable') == 'true']
    if b: click(b[-1])
    else: say('MISSING checkable')
def s_setup():
    install('new.apk'); perms(); start(); shot('onboarding'); tap('Skip setup', must=False); tap('Skip', scroll=0, must=False); service()
    for p in (YT, YM): sh(f'pm grant {p} android.permission.POST_NOTIFICATIONS')
def s_groups():
    newgroup('Videos and games'); newgroup('Gambling and porn'); newgroup('Social feeds'); home(); tab(GROUPS); tap('New group'); shot('templates'); tap('Gray, except the essentials', exact=False, scroll=6); tap('Continue'); tap('Create group'); time.sleep(3); top(); shot('page-gray')
    home(); tab(GROUPS); tap('Gambling and porn'); shot('page-locked'); back()
def s_history():
    home(); tab(SETTINGS); tap('Save settings to a file')
    box = [e.get('checked') for t, b, e in nodes() if e.get('checkable') == 'true']; say('box', box[-1:])
    if box and box[-1] == 'false': low('Include usage history')
    click(find('Save')); time.sleep(5); low('SAVE'); time.sleep(4); f = sh('ls /sdcard/Download/*.json').split()[-1]; say(f)
    adb('pull', f, '/tmp/b.json'); d = json.load(open('/tmp/b.json')); u = d['usage']; say({k: len(v) for k, v in u.items()}); random.seed(3)
    today = dt.date.today(); reels = u.get('reels') or {}
    for n in range(1, 90):
        day = (today - dt.timedelta(days=n)).isoformat(); w = 1.35 if (today - dt.timedelta(days=n)).weekday() > 4 else 1
        for p, m in ((YT, 52), ('com.android.chrome', 38), ('com.google.android.apps.messaging', 27), ('com.google.android.apps.maps', 15), (YM, 18), ('com.google.android.gm', 12)):
            t = int(m * w * random.uniform(.5, 1.5) * 60000); u['apps'].append([day, p, t, 6, random.randint(4, 30), random.randint(50, 900), random.randint(20000, 900000), random.randint(0, 3), random.randint(0, 5)])
        h = [0] * 7 + [random.randint(0, 6) for _ in range(16)] + [1]; u['device'].append([day, sum(h), h, h]); u['grayscale'].append([day, random.randint(5, 40) * 60000])
        c = random.randint(4, 60); reels[day] = {YT: [c, c * 21000]}
    reels[today.isoformat()] = {YT: [14, 14 * 21000]}
    u['reels'] = reels; json.dump(d, open('/tmp/b.json', 'w')); say(adb('push', '/tmp/b.json', f)[-80:])
    home(); tab(SETTINGS); tap('Restore settings from a file'); time.sleep(4); b = [b for t, b, _ in nodes() if t.startswith('reclaim-')]; click(b[-1]); time.sleep(4); shot('restore'); low('Restore and restart'); time.sleep(8); start(); service(); time.sleep(4); shot('restored')
def s_use():
    sh('input keyevent HOME'); time.sleep(3); sh(f'monkey -p {CON} -c android.intent.category.LAUNCHER 1'); time.sleep(40); sh(f'monkey -p {YT} -c android.intent.category.LAUNCHER 1'); time.sleep(150); start(); time.sleep(3); shot('home'); raw(270, 1470); shot('groups')
def s_page():
    home(); tab(GROUPS); tap('Videos and games'); shot('page'); tap('Break up doomscrolling', scroll=0); shot('sheet-scroll'); switch_first(); time.sleep(1); shot('sheet-scroll-on'); back()
    tap('Wait before opening', scroll=3); switch_first(); time.sleep(1); shot('sheet-wait-on'); back(); shot('page-on'); sh('input swipe 360 1200 360 300 300'); time.sleep(1); shot('page-scrolled')
    top(); tap('Edit', scroll=0); shot('sheet-edit'); tap('How much', scroll=0, must=False); shot('budget'); back(); top(); tap('More', scroll=0, must=False); shot('menu'); back(2)
def s_stats():
    home(); tab(STATS); time.sleep(4); shot('stats')
    for p in ('7 days', '14 days', '30 days', 'This month', '3 months'):
        cur = [t for t, b, _ in nodes() if t in ('7 days', '14 days', '30 days', 'This month', '3 months') and b[1] < 420]; tap(cur[0], scroll=0); tap(p, scroll=0); time.sleep(5); shot('stats-' + p.replace(' ', '-')); texts(p)
    raw(300, 640, 4); shot('stats-week-picked'); sh('input swipe 360 1200 360 300 300'); time.sleep(1); shot('stats-scrolled'); sh('input swipe 360 1200 360 300 300'); time.sleep(1); shot('stats-details')
    top(); tap('3 months', scroll=0); tap('14 days', scroll=0); time.sleep(4); raw(420, 640, 5); shot('stats-day'); texts('day'); tap('unlocks', scroll=0); shot('stats-day-unlocks'); tap('reels', scroll=0); shot('stats-day-reels')
    tap('Sort by', scroll=2, must=False); shot('sort'); back(); top(); tap('Today', scroll=0); time.sleep(3)
def s_settings():
    home(); tab(SETTINGS); shot('settings'); sh('input swipe 360 1200 360 420 300'); time.sleep(1); shot('settings-2')
    tap('Pause Button'); switch_first(); back(); tap('Emergency Brake'); switch_first(); shot('brake-page'); back()
def s_moments():
    home(); time.sleep(8); shot('moment-0'); sh('input swipe 360 1200 360 300 300'); time.sleep(2); raw(190, 1210); shot('paused'); raw(270, 1470); shot('groups-paused'); raw(110, 1470); sh('input swipe 360 1200 360 300 300'); time.sleep(1); raw(190, 1210); shot('resumed')
    raw(528, 1210); shot('brake-sheet'); raw(139, 1181, 3); shot('braking'); raw(270, 1470); shot('groups-braking'); raw(300, 300); shot('page-braking'); sh('input keyevent BACK'); time.sleep(2); raw(110, 1470); sh('input swipe 360 500 360 1350 150'); time.sleep(1); shot('today-braking'); raw(560, 160, 1); shot('stop-refused'); time.sleep(5)
    sh('input swipe 360 1200 360 300 300'); time.sleep(2); raw(528, 1210); shot('brake-running'); tap('Undo', must=False); time.sleep(2); sh('input keyevent BACK'); time.sleep(8); sh('input swipe 360 500 360 1350 150'); time.sleep(1); shot('undone'); raw(588, 160, 4); shot('stopped'); sh('input swipe 360 1200 360 300 300'); time.sleep(1); shot('stopped-2'); raw(360, 1210, 4); shot('started-again'); alive()
def s_dark():
    sh('cmd uimode night yes'); time.sleep(3); home(); shot('dark-home'); tab(SETTINGS); top(); tap('Pure black', scroll=1); tap('Sunset', scroll=1); shot('black-settings'); tab(TODAY); shot('black-home'); tab(STATS); time.sleep(3); shot('black-stats'); tab(SETTINGS); top(); tap('Pure black', scroll=1); tap('Grape', scroll=1); tab(GROUPS); shot('dark-grape')
    sh('cmd uimode night no'); time.sleep(3); shot('light-grape'); home(); tab(SETTINGS); top(); tap('Auto', scroll=1); tab(TODAY); shot('light-auto'); tab(SETTINGS); top(); tap('Reclaim', scroll=0)
def s_turkish():
    global TODAY, GROUPS, STATS, SETTINGS
    sh(f'cmd locale set-app-locales {PKG} --user 0 --locales tr'); time.sleep(3); TODAY, GROUPS, STATS, SETTINGS = 'Bugün', 'Gruplar', 'İstatistik', 'Ayarlar'
    home(); time.sleep(2); shot('tr-home'); tab(GROUPS); shot('tr-groups'); tap('Videos and games'); shot('tr-page'); back(); tap('Gambling and porn'); shot('tr-locked'); back(); tab(STATS); time.sleep(4); shot('tr-stats'); tap('14 gün', scroll=0); time.sleep(4); shot('tr-stats-14'); tab(SETTINGS); shot('tr-settings')
    sh('settings put system font_scale 1.5'); time.sleep(3); home(); shot('tr-big-home'); tab(GROUPS); tap('Videos and games'); shot('tr-big-page'); sh('settings put system font_scale 1.0')

def gray(): return sh('settings get secure accessibility_display_daltonizer_enabled')
def s_gray():
    # no dumps in here: each one switches the service off and on
    for i in range(6):
        sh(f'monkey -p {CON if i % 2 else "com.android.chrome"} -c android.intent.category.LAUNCHER 1'); time.sleep(6); a = gray(); start(); time.sleep(.4 + .5 * (i % 3)); b = gray(); time.sleep(3); say('other app gray', a, '| Reclaim', b, gray())
    sh(f'am start -n {CON}/com.android.contacts.activities.PeopleActivity'); time.sleep(1); sh('input keyevent BACK'); time.sleep(2); start(); time.sleep(2); say('after a quick switch', gray())
    sh('input keyevent KEYCODE_POWER'); time.sleep(3); sh('input keyevent KEYCODE_WAKEUP'); time.sleep(1); sh('wm dismiss-keyguard'); time.sleep(4); say('after the lock screen', gray()); shot('after-lock')
    sh('cmd statusbar expand-notifications'); time.sleep(2); sh('cmd statusbar collapse'); time.sleep(3); say('after the shade', gray())
def drag(x, y, y2, ms=1200): sh(f'input swipe {x} {y} {x} {y2} {ms}'); time.sleep(1.5)
def hold(x, y): sh(f'input swipe {x} {y} {x} {y} 900'); time.sleep(1.5)
def rows(): return {t: b for t, b, _ in nodes() if t in ('Screen time', 'Screen unlocks', 'Reels and short videos', 'Group that runs out first', 'The next two groups', 'Pause Button', 'Emergency Brake')}
def s_edit():
    home(); time.sleep(3); shot('home-new'); hold(300, 800); shot('editor'); r = rows(); say({k: v for k, v in r.items()}); a = r['Emergency Brake']; b = r['Screen time']
    drag(64, a[1], b[1]); shot('editor-dragged'); r = rows(); hold_y = r['Reels and short videos'][1]
    sh(f'input tap 650 {hold_y}'); time.sleep(1); shot('editor-hidden'); say(sorted(rows().items(), key=lambda x: x[1][1])); tap('Done', scroll=0); time.sleep(2); shot('home-own')
    start(); sh(f'am force-stop {PKG}'); time.sleep(2); start(); service(); time.sleep(4); shot('home-own-restarted'); sh('input swipe 360 1200 360 300 300'); time.sleep(1); tap('Edit home page', scroll=1); tap('Back to how it was', scroll=1); shot('editor-reset'); back(); shot('home-reset')
def s_cards():
    home(); tab(STATS); time.sleep(4)
    for p in ('Today', '14 days'):
        if p != 'Today':
            cur = [t for t, b, _ in nodes() if t in ('7 days', '14 days', '30 days', 'This month', '3 months') and b[1] < 420]; tap(cur[0], scroll=0); tap(p, scroll=0); time.sleep(4)
        for i in range(9 if p != 'Today' else 7): shot(f'card-{p[:2]}-{i}'); sh('input swipe 620 640 100 640 200'); time.sleep(1.6)
        raw(300, 640); shot('card-tapped'); tap('unlocks', scroll=0); time.sleep(2); shot('card-back')
def s_mascot():
    home(); tab(SETTINGS)
    for p in ('Reclaim', 'Sunset', 'Forest', 'Grape', 'Graphite'):
        top(); tap(p, scroll=0) if p != 'Reclaim' else None
        for _ in range(6): sh('input swipe 360 1200 360 300 150')
        time.sleep(1.2); shot('mascot-' + p)
    sh('cmd uimode night yes'); time.sleep(3); shot('mascot-dark'); sh('cmd uimode night no'); time.sleep(2); top(); tap('Reclaim', scroll=0)
def s_readme():
    sh('settings put global reclaim_demo 1; settings put global sysui_demo_allowed 1; wm size 1080x2340; wm density 440; cmd alarm set-timezone Asia/Bangkok'); time.sleep(8)
    d = 'am broadcast -a com.android.systemui.demo -e command '
    def demo():
        for c in ('enter', 'clock -e hhmm 1940', 'battery -e level 100 -e plugged false', 'network -e wifi show -e level 4 -e fully true', 'notifications -e visible false'): sh(d + c)
        time.sleep(1)
    global raw_y
    sh(f'am force-stop {PKG}'); time.sleep(1); start(); service(); demo()
    def snap(n): demo(); shot('readme-' + n)
    def low_tab(name):
        x = {'Today': 175, 'Groups': 420, 'Statistics': 663, 'Settings': 905}[name]; raw(x, 2190, 4)   # the dump stops the service for a moment
    def swipe(): sh('input swipe 930 960 150 960 200'); time.sleep(1.6)
    time.sleep(8); snap('today'); low_tab('Groups'); snap('groups'); tap('Social feeds', scroll=0); time.sleep(6); snap('group'); back(); tap('Shopping', scroll=0); time.sleep(6); snap('locked'); back()
    low_tab('Statistics'); snap('stats-today'); cur = [t for t, b, _ in nodes() if t in ('7 days', '14 days', '30 days', 'This month', '3 months') and b[1] < 640]; tap(cur[0], scroll=0); time.sleep(3); tap('14 days'); time.sleep(6); snap('stats')
    for i in range(7): swipe(); snap(f'stats-{i + 1}')
    low_tab('Settings'); snap('settings'); low_tab('Today'); sh('input swipe 500 1100 500 1100 900'); time.sleep(5); snap('edit'); tap('Done', must=False); time.sleep(3); low_tab('Settings'); tap('Midnight', scroll=0); sh('cmd uimode night yes'); time.sleep(4); low_tab('Today'); time.sleep(5); snap('dark-today'); low_tab('Groups'); snap('dark-groups'); low_tab('Statistics'); snap('dark-stats')
    low_tab('Settings'); tap('Sunset', scroll=0); low_tab('Today'); time.sleep(4); snap('sunset-today'); low_tab('Settings'); tap('Forest', scroll=0); sh('cmd uimode night no'); time.sleep(4); low_tab('Today'); time.sleep(4); snap('forest-today'); low_tab('Settings'); tap('Grape', scroll=0); low_tab('Today'); time.sleep(4); snap('grape-today'); tap('Reclaim', scroll=0, must=False)
def s_groups2():
    newgroup('Videos and games'); newgroup('Social feeds'); newgroup('Shopping'); newgroup('Gambling and porn')
def s_graygroup():
    home(); tab(GROUPS); tap('New group'); tap('Gray, except the essentials', exact=False, scroll=6); tap('Continue'); tap('Create group'); time.sleep(3)
def s_history2():
    s_history()

def s_settings2():
    home(); tab(SETTINGS); time.sleep(1); shot('settings'); sh('input swipe 360 1200 360 900 600'); time.sleep(1); shot('settings-scrolled'); sh('input swipe 360 1200 360 500 600'); time.sleep(1); shot('settings-gone')
    tap('Pause Button'); switch_first(); back(); tap('Emergency Brake'); switch_first(); back()
def s_edit2():
    home(); time.sleep(2); shot('home'); sh('input swipe 360 1100 360 700 600'); time.sleep(1); shot('home-scrolled'); sh('input swipe 360 1200 360 400 300'); time.sleep(1); shot('home-bottom'); top(); hold(300, 1100); shot('editor'); r = rows(); say(r)
    drag(64, r['Emergency Brake'][1], r['Group that runs out first'][1] - 60); drag(64, r['Reels and short videos'][1], r['Screen time'][1] - 60); sh(f'input tap 650 {r["The next two groups"][1]}'); time.sleep(1); shot('editor-own'); tap('Done', scroll=0); time.sleep(2); shot('home-own')
    hold(300, 1100); 
    for q in ('Screen time', 'Screen unlocks', 'Reels and short videos'): sh(f'input tap 650 {rows()[q][1]}'); time.sleep(.6)
    shot('editor-none'); tap('Done', scroll=0); time.sleep(1); shot('home-none'); tap('Edit home page', scroll=3); tap('Back to how it was', scroll=2); tap('Done', scroll=2, must=False)
def s_stats2():
    home(); tap('reels', scroll=0); time.sleep(3); shot('stats-from-reels'); tab(TODAY); tap('unlocks', scroll=0); time.sleep(3); shot('stats-from-unlocks'); tap('screen', scroll=0); time.sleep(2); tap('7 days', scroll=0); time.sleep(4); shot('stats-7-direct')
    tap('Which period?', scroll=0); time.sleep(1); shot('stats-arrow'); tap('30 days', scroll=0); time.sleep(4); sh('input swipe 620 640 100 640 200'); time.sleep(1.6); shot('stats-30-unlocks'); sh('input swipe 620 640 100 640 200'); time.sleep(1.6); shot('stats-30-reels'); tap('Today', scroll=0); time.sleep(3); shot('stats-today-again'); tap('30 days', scroll=0); time.sleep(3); shot('stats-30-again')
def s_dark2():
    sh('cmd uimode night yes'); time.sleep(3); home(); shot('dark-home'); tab(SETTINGS); time.sleep(1); shot('dark-settings'); tap('Pure black', scroll=1); tab(TODAY); time.sleep(1); shot('black-home'); tab(SETTINGS); top(); tap('Pure black', scroll=1)
    sh('cmd uimode night no'); time.sleep(3); shot('light-settings'); tab(TODAY); time.sleep(1); shot('light-home'); tab(GROUPS); time.sleep(1); shot('light-groups'); tap('Gambling and porn'); time.sleep(2); shot('locked-icons'); back(); tab(TODAY); time.sleep(2); shot('back-home')
for name, f in (('setup', s_setup), ('groups', s_groups2), ('history', s_history2), ('readme', s_readme)): step(name, f)
sh('settings put global reclaim_demo 0; am broadcast -a com.android.systemui.demo -e command exit; cmd uimode night no; cmd alarm set-timezone UTC; wm size 720x1560; wm density 300'); time.sleep(6); sh(f'am force-stop {PKG}'); start(); service(); home(); tab(SETTINGS); top(); tap('Reclaim', scroll=1)
for name, f in (('settings', s_settings2), ('edit', s_edit2), ('stats', s_stats2), ('dark', s_dark2), ('moments', s_moments), ('turkish', s_turkish)): step(name, f)
