#!/usr/bin/env python3
from pathlib import Path
import sys, shutil
root=Path(sys.argv[1]);pkg=root/'app/src/main/java/br/com/cadernobiblico/pro'
def edit(path,changes):
    s=path.read_text(encoding='utf-8')
    for old,new in changes:
        if s.count(old)!=1:raise RuntimeError(f'{path.name}: expected unique match: {old[:120]}')
        s=s.replace(old,new,1)
    path.write_text(s,encoding='utf-8')
shutil.copyfile(Path(__file__).with_name('DailyHome.java'),pkg/'DailyHome.java')
p=pkg/'MainActivity.java';s=p.read_text(encoding='utf-8')
start=s.index(' void home(){')
end=s.index(' void bibleInstallOptions(){',start)
s=s[:start]+''' String homeDay="";
 void home(){
  base("home","");
  if(!bundledAttempted&&!locked&&!busy&&eleven.hasAsset()&&store.count()==0){bundledAttempted=true;eleven.installBundled();}
  DailyHome.render(this);
 }
'''+s[end:]
old='if(audio!=null)audio.resume();}'
assert s.count(old)==1
s=s.replace(old,'if(audio!=null)audio.resume();if(!locked&&!busy&&"home".equals(screen)&&!java.time.LocalDate.now().toString().equals(homeDay))home();',1)+''
# Close onResume, which is a compact single-line method.
s=s.replace('!java.time.LocalDate.now().toString().equals(homeDay))home();','!java.time.LocalDate.now().toString().equals(homeDay))home();}',1)
p.write_text(s,encoding='utf-8')
edit(pkg/'ModernUi.java',[
 ('ImageView arrow=new ImageView(a);arrow.setImageResource(R.drawable.reader_right);arrow.setColorFilter(a.NAVY);arrow.setAlpha(.55f);arrow.setScaleType(ImageView.ScaleType.CENTER_INSIDE);line.addView(arrow,new LinearLayout.LayoutParams(dp(32),dp(32)));',''),
 ('View divider=new View(a);divider.setBackgroundColor(a.privacy.getBoolean("dark",false)?0xff333333:0xffe2e2e2);results.addView(divider,new LinearLayout.LayoutParams(-1,dp(1)));n++;','n++;'),
 ('results.addView(line,new LinearLayout.LayoutParams(-1,dp(52)));','results.addView(line,new LinearLayout.LayoutParams(-1,dp(48)));')
])
# Preserve the previous dashboard and assistant via the More menu.
p=pkg/'StudyNine.java';s=p.read_text(encoding='utf-8')
anchor='a.dashboardLink("tools","Todas as ferramentas avançadas",a::toolsMenu);'
assert s.count(anchor)==1
p.write_text(s.replace(anchor,'a.dashboardLink("home","Painel completo e atalhos personalizados",a::homeDetailed);'+anchor),encoding='utf-8')
edit(pkg/'LibrarySafety.java',[('Caderno Bíblico Pro 19.0.8','Caderno Bíblico Pro 19.0.9')])
edit(root/'app/build.gradle',[("versionCode 53; versionName '19.0.8'","versionCode 54; versionName '19.0.9'")])
edit(root/'tests/seventeen_candidate.py',[("c.version(build)=='19.0.8'","c.version(build)=='19.0.9'")])
p=root/'app/src/androidTest/java/br/com/cadernobiblico/pro/LibrarySmoke.java'
edit(p,[
 ('"All 66 books in a single list");','''"All 66 books in a single list");
   check(ui(()->{android.widget.LinearLayout list=(android.widget.LinearLayout)a.root.findViewWithTag("bible-all-books");if(list.getChildCount()!=68)return false;for(int i=0;i<66;i++){android.view.View row=list.findViewWithTag("bible-book:"+i);if(!(row instanceof android.widget.LinearLayout)||((android.widget.LinearLayout)row).getChildCount()!=1)return false;}return true;}),"Natural book list has no arrows or separator rows");
   ui(()->{a.home();return null;});waitForIdleSync();
   check(ui(()->{DailyHome.Verse v=DailyHome.find(a,java.time.LocalDate.now());android.widget.TextView body=(android.widget.TextView)a.root.findViewWithTag("daily-verse-body");return v!=null&&body!=null&&body.getText().toString().equals(v.body)&&a.root.findViewWithTag("daily-open-chapter")!=null;}),"Daily verse uses actual installed Scripture");
   check(ui(()->{java.time.LocalDate day=java.time.LocalDate.now();DailyHome.Verse one=DailyHome.find(a,day),two=DailyHome.find(a,day),tomorrow=DailyHome.find(a,day.plusDays(1));return one!=null&&two!=null&&tomorrow!=null&&one.reference().equals(two.reference())&&!one.reference().equals(tomorrow.reference());}),"Daily verse stable today and changes tomorrow");
   ui(()->{a.root.findViewWithTag("daily-open-chapter").performClick();return null;});waitForIdleSync();
   check(ui(()->a.screen.equals("chapter")&&a.root.findViewWithTag("bible-passage")!=null),"Daily verse opens chapter");''')
])
print('19.0.9: início com versículo diário e lista bíblica sem setas.')
