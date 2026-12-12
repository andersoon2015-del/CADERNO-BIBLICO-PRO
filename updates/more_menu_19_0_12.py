#!/usr/bin/env python3
from pathlib import Path
import sys,shutil
root=Path(sys.argv[1]);pkg=root/'app/src/main/java/br/com/cadernobiblico/pro'
def edit(path,changes):
    s=path.read_text(encoding='utf-8')
    for old,new in changes:
        if s.count(old)!=1:raise RuntimeError(f'{path.name}: expected one match: {old[:120]}')
        s=s.replace(old,new,1)
    path.write_text(s,encoding='utf-8')
shutil.copyfile(Path(__file__).with_name('MoreUi.java'),pkg/'MoreUi.java')
p=pkg/'StudyNine.java';s=p.read_text(encoding='utf-8')
start=s.index(' void menu(){')
end=s.index('\n void assistant(){',start)
s=s[:start]+' void menu(){MoreUi.show(a);}'+s[end:]
p.write_text(s,encoding='utf-8')
edit(pkg/'MainActivity.java',[
 ('void privacySettings(){base("privacy","Preferências deste aparelho • não incluídas no backup");heading("Personalização e segurança");','void privacySettings(){MoreUi.settings(this);}\n void privacyDetail(){base("privacyDetail","");heading("Aparência e privacidade");'),
 ('addButton("Preferências da Bíblia",()->readingSettings(()->privacySettings()));addButton("Armazenamento local",()->storageInfo());addButton("Backup e restauração",()->backup());addButton("Sobre e apoie este projeto",()->about());}', 'label("Estas preferências pertencem a este aparelho.");}'),
 ('else if(screen.equals("home"))super.onBackPressed();else home();','else if(screen.equals("privacy")||screen.equals("moreStudy")||screen.equals("morePlans")||screen.equals("moreMinistry"))nine.menu();else if(screen.equals("privacyDetail")||screen.equals("storage")||screen.equals("nineMaintenance")||screen.equals("homeDetailed")||screen.equals("tools"))privacySettings();else if(screen.equals("home"))super.onBackPressed();else home();')
])
# Modern launcher icon: adaptive icon + fallback vector. No cross.
res=root/'app/src/main/res'
drawing='''<path android:fillColor="#0D2029" android:pathData="M23,38 Q38,33 54,44 Q70,33 85,38 L85,77 Q68,74 54,83 Q39,74 23,77 Z"/>
<path android:fillColor="#F7F2E8" android:pathData="M26,32 Q41,29 53,39 L53,76 Q41,68 26,70 Z"/>
<path android:fillColor="#E8E2D5" android:pathData="M55,39 Q68,29 82,32 L82,70 Q67,68 55,76 Z"/>
<path android:strokeColor="#A8B2AC" android:strokeWidth="1.6" android:strokeLineCap="round" android:pathData="M33,43 Q41,43 46,47 M33,51 Q41,51 46,55 M33,59 Q41,59 46,63 M62,47 Q67,43 75,43 M62,55 Q67,51 75,51 M62,63 Q67,59 75,59"/>
<path android:fillColor="#C5A467" android:pathData="M69,30 L76,30 L76,55 L72.5,51 L69,55 Z"/>'''
vector='<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="108dp" android:height="108dp" android:viewportWidth="108" android:viewportHeight="108">'
(res/'drawable/ic_launcher_foreground.xml').write_text(vector+drawing+'</vector>',encoding='utf-8')
(res/'drawable/ic_launcher.xml').write_text(vector+'<path android:fillColor="#203743" android:pathData="M0,0 H108 V108 H0 Z"/>'+drawing+'</vector>',encoding='utf-8')
(res/'drawable-v26').mkdir(exist_ok=True)
(res/'drawable-v26/ic_launcher.xml').write_text('<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android"><background android:drawable="@color/cbp_launcher_background"/><foreground android:drawable="@drawable/ic_launcher_foreground"/></adaptive-icon>',encoding='utf-8')
(res/'values/cbp_launcher.xml').write_text('<resources><color name="cbp_launcher_background">#203743</color></resources>',encoding='utf-8')
# More menu and preferences smoke checks.
edit(pkg/'LibrarySafety.java',[('Caderno Bíblico Pro 19.0.11','Caderno Bíblico Pro 19.0.12')])
edit(root/'app/build.gradle',[("versionCode 56; versionName '19.0.11'","versionCode 57; versionName '19.0.12'")])
edit(root/'tests/seventeen_candidate.py',[("c.version(build)=='19.0.11'","c.version(build)=='19.0.12'")])
p=root/'app/src/androidTest/java/br/com/cadernobiblico/pro/LibrarySmoke.java'
edit(p,[
 ('"Clean sermon list available");','''"Clean sermon list available");
   ui(()->{a.nine.menu();return null;});waitForIdleSync();
   check(ui(()->a.root.findViewWithTag("more-study")!=null&&a.root.findViewWithTag("more-plan")!=null&&a.root.findViewWithTag("more-settings")!=null&&a.root.findViewWithTag("more-about")!=null&&a.root.findViewWithTag("settings-downloads")==null&&a.root.findViewWithTag("settings-dashboard")==null&&a.root.findViewWithTag("settings-advanced")==null),"More prioritizes study without maintenance links");
   ui(()->{a.root.findViewWithTag("more-settings").performClick();return null;});waitForIdleSync();
   check(ui(()->a.root.findViewWithTag("settings-downloads")!=null&&a.root.findViewWithTag("settings-dashboard")!=null&&a.root.findViewWithTag("settings-advanced")!=null&&a.root.findViewWithTag("settings-maintenance")!=null),"Secondary features accessible in settings");
   ui(()->{a.root.findViewWithTag("settings-privacy").performClick();return null;});waitForIdleSync();
   check(ui(()->a.screen.equals("privacyDetail")),"Existing privacy and security options retained");
   ui(()->{a.onBackPressed();return null;});waitForIdleSync();
   check(ui(()->a.screen.equals("privacy")),"Privacy back returns to settings");
   check(ui(()->a.getDrawable(R.drawable.ic_launcher) instanceof android.graphics.drawable.AdaptiveIconDrawable),"New adaptive launcher icon");''')
])
print('19.0.12: menu Mais reorganizado, manutenção em configurações e ícone adaptativo sem cruz.')
