def perms():
    sh(f'appops set {PKG} GET_USAGE_STATS allow; appops set {PKG} SYSTEM_ALERT_WINDOW allow')
    for p in ('POST_NOTIFICATIONS', 'WRITE_SECURE_SETTINGS'): say(p, sh(f'pm grant {PKG} android.permission.{p}') or 'granted')

# --- 3.9.3 with a group and some use
install('old.apk'); perms(); start(); shot('old-start')
tap('Skip setup', must=False); tap('Skip', scroll=0, must=False); time.sleep(1); service(); shot('old-home'); alive()
say('launcher apps', sh('cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.LAUNCHER | grep / | tr "\\n" " "'))
tap('New group'); tap('Videos and games'); shot('old-new-what'); tap('Continue'); shot('old-new-how'); tap('Create group'); shot('old-group'); texts('old group')
back(2)
sh('monkey -p com.google.android.contacts -c android.intent.category.LAUNCHER 1'); time.sleep(130)
crashes('3.9.3')

# --- the update that changes the key, then one signed with the new key alone
ok = install('transition.apk'); say(sh(f'dumpsys package {PKG} | grep -E "versionName|signatures|PackageSignatures"'))
start(); shot('new-home'); texts('home after update'); alive(); crashes('after transition')
say('old key after rotation must fail:'); install('oldkey.apk')
say('new key alone must work:'); install('newkey.apk'); start(); shot('new-home-2'); alive(); crashes('after new key')

# --- a new group shows today's use
top(); tap('New group'); tap('Start empty'); shot('what'); texts('what')
if not tap('Contacts', must=False): say('no Contacts in list')
tap('Continue'); shot('how'); texts('how'); tap('30', exact=False, scroll=0, must=False); shot('how2')
tap('Create group'); time.sleep(3); top(); shot('new-group'); texts('new group')
# --- feature settings of this group
for k in ('Wait and lock', 'Turn gray', 'Break doom scrolling'):
    if tap('Feature settings', exact=True): shot('fs-list'); texts('list')
    break
