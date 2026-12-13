#!/usr/bin/env python3
"""Apply after sermon_actions_19_0_17.py. Staged without starting a build."""
from pathlib import Path
import sys,shutil
root=Path(sys.argv[1]);pkg=root/'app/src/main/java/br/com/cadernobiblico/pro';res=root/'app/src/main/res/drawable'
def edit(path,changes):
    s=path.read_text(encoding='utf-8')
    for old,new in changes:
        if s.count(old)!=1:raise RuntimeError(f'{path.name}: expected one match: {old[:150]}')
        s=s.replace(old,new,1)
    path.write_text(s,encoding='utf-8')
shutil.copyfile(Path(__file__).with_name('SettingsUi.java'),pkg/'SettingsUi.java')
for name,geometry in {
 'settings_sun':'M12,8 A4,4 0 1,0 12,16 A4,4 0 1,0 12,8 M12,2 V5 M12,19 V22 M2,12 H5 M19,12 H22 M5,5 L7,7 M17,17 L19,19 M5,19 L7,17 M17,7 L19,5',
 'settings_moon':'M20,15 A9,9 0 0,1 9,4 A9,9 0 1,0 20,15 Z'
}.items():
    (res/(name+'.xml')).write_text(f'<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="24dp" android:height="24dp" android:viewportWidth="24" android:viewportHeight="24"><path android:fillColor="#00000000" android:strokeColor="#203743" android:strokeWidth="1.8" android:strokeLineCap="round" android:strokeLineJoin="round" android:pathData="{geometry}"/></vector>',encoding='utf-8')
p=pkg/'MainActivity.java';s=p.read_text(encoding='utf-8')
# Replace complete methods by scanning balanced Java braces, ignoring comments/strings.
import re
def replace_method(s,signature,replacement):
    start=s.index(signature);opening=s.index('{',start);depth=0
    tokens=re.compile(r'"(?:\\.|[^"\\])*"|\'(?:\\.|[^\'\\])*\'|//[^\n]*|/\*[\s\S]*?\*/|[{}]')
    for m in tokens.finditer(s,opening):
        if m.group()=='{':depth+=1
        elif m.group()=='}':
            depth-=1
            if depth==0:return s[:start]+replacement+s[m.end():]
    raise RuntimeError('Unbalanced method '+signature)
s=replace_method(s,'void privacyDetail(){','void privacyDetail(){SettingsUi.privacy(this);}')
s=replace_method(s,'void readingSettings(Runnable after){','void readingSettings(Runnable after){SettingsUi.reading(this,after);}')
# Retire old dashboard implementation without clearing preferences/history.
s=replace_method(s,'void homeDetailed(){','void homeDetailed(){home();}')
assert s.count('DailyHome.render(this);')==1
s=s.replace('DailyHome.render(this);','SettingsUi.welcome(this);DailyHome.render(this);')
# Theme changes use Activity recreation so native widgets also adopt the theme.
# Preserve the settings destination, without bypassing authentication.
assert s.count('super.onSaveInstanceState(b);')==1
s=s.replace('super.onSaveInstanceState(b);','super.onSaveInstanceState(b);if("privacyDetail".equals(screen))b.putBoolean("returnAppearance",true);')
assert s.count('if(privacy.getBoolean("lock",false))lockScreen();else{home();LibrarySafety.afterStart(this);}')==1
s=s.replace('if(privacy.getBoolean("lock",false))lockScreen();else{home();LibrarySafety.afterStart(this);}','if(privacy.getBoolean("lock",false))lockScreen();else{if(b!=null&&b.getBoolean("returnAppearance",false))privacyDetail();else home();LibrarySafety.afterStart(this);}')
p.write_text(s,encoding='utf-8')
edit(pkg/'MoreUi.java',[
 ('  item(advanced,"settings-dashboard","home","Painel completo","",a::homeDetailed);\n',''),
 ('"Privacidade e segurança","Bloqueio e permissões"','"Aparência e privacidade","Tema, proteção e downloads"')
])
# Keep screen protection optional on initial use and preserve current settings.
# The automatic devotional is removed by the preceding staged patch.
p=root/'app/src/androidTest/java/br/com/cadernobiblico/pro/LibrarySmoke.java'
edit(p,[
 ('a.root.findViewWithTag("settings-dashboard")!=null','a.root.findViewWithTag("settings-dashboard")==null'),
 ('"Existing privacy and security options retained");','''"Existing privacy and security options retained");
   check(ui(()->a.root.findViewWithTag("privacy-lock") instanceof android.widget.Switch&&a.root.findViewWithTag("privacy-capture") instanceof android.widget.Switch&&a.root.findViewWithTag("privacy-internet") instanceof android.widget.Switch),"Compact native privacy controls available");
   ui(()->{a.privacy.edit().remove("initial_privacy_configured").apply();a.home();return null;});waitForIdleSync();
   check(ui(()->a.root.findViewWithTag("initial-privacy")!=null&&a.root.findViewWithTag("initial-capture") instanceof android.widget.Switch&&a.root.findViewWithTag("initial-download") instanceof android.widget.Switch),"Optional first-use privacy setup");
   ui(()->{a.privacy.edit().putBoolean("initial_privacy_configured",true).apply();a.home();return null;});waitForIdleSync();
   check(ui(()->a.root.findViewWithTag("initial-privacy")==null),"Initial setup hidden after choice");
   ui(()->{a.privacyDetail();return null;});waitForIdleSync();''')
])
print("19.0.17: aparência compacta, configuração inicial opcional e painel completo retirado.")
