#!/usr/bin/env python3
from pathlib import Path
import sys,shutil
root=Path(sys.argv[1]);pkg=root/'app/src/main/java/br/com/cadernobiblico/pro'
def edit(path,changes):
    s=path.read_text(encoding='utf-8')
    for old,new in changes:
        if s.count(old)!=1:raise RuntimeError(f'{path.name}: expected one match: {old[:150]}')
        s=s.replace(old,new,1)
    path.write_text(s,encoding='utf-8')
shutil.copyfile(Path(__file__).with_name('HomeShelf.java'),pkg/'HomeShelf.java')
res=root/'app/src/main/res/drawable'
(res/'home_book_placeholder.xml').write_text('<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="48dp" android:height="48dp" android:viewportWidth="48" android:viewportHeight="48"><path android:strokeColor="#78898D" android:strokeWidth="2" android:strokeLineCap="round" android:strokeLineJoin="round" android:fillColor="#00000000" android:pathData="M24,12 Q16,7 7,10 V35 Q16,32 24,37 Q32,32 41,35 V10 Q32,7 24,12 Z M24,12 V37 M12,16 H19 M12,22 H19 M29,16 H36 M29,22 H36"/></vector>',encoding='utf-8')
edit(pkg/'DailyHome.java',[
 ('  a.heading("Início");','  a.heading("Início");'),
 ('  a.homeDay=day.toString();','  a.homeDay=day.toString();\n  HomeShelf.render(a);'),
 ('  a.section("PARA HOJE");\n  a.dashboardLink("plan","Devocional",a.ten::daily);\n  a.dashboardLink("plan","Plano de leitura",a::readingPlan);\n  a.dashboardLink("contextSearch","Pesquisar",a::contextualSearch);','  HomeShelf.shortcuts(a);'),
 ('row.addView(read,new LinearLayout.LayoutParams(0,a.dp(44),1));','row.addView(read,new LinearLayout.LayoutParams(0,a.dp(48),1));'),
 ('row.addView(share,new LinearLayout.LayoutParams(0,a.dp(44),1));','row.addView(share,new LinearLayout.LayoutParams(0,a.dp(48),1));')
])
edit(pkg/'LibrarySafety.java',[('Caderno Bíblico Pro 19.0.13','Caderno Bíblico Pro 19.0.14')])
edit(root/'app/build.gradle',[("versionCode 58; versionName '19.0.13'","versionCode 59; versionName '19.0.14'")])
edit(root/'tests/seventeen_candidate.py',[("c.version(build)=='19.0.13'","c.version(build)=='19.0.14'")])
p=root/'app/src/androidTest/java/br/com/cadernobiblico/pro/LibrarySmoke.java'
edit(p,[
 ('"Daily verse opens chapter");','''"Daily verse opens chapter");
   ui(()->{a.home();return null;});waitForIdleSync();
   check(ui(()->a.root.findViewWithTag("home-study")!=null&&a.root.findViewWithTag("home-new-sermon")!=null&&a.root.findViewWithTag("home-reading-plan")!=null),"Home has clear study and preparation shortcuts");
   ui(()->{a.store.settingPut("home.books.auto","1");a.home();return null;});waitForIdleSync();
   check(ui(()->a.root.findViewWithTag("home-book-carousel") instanceof android.widget.HorizontalScrollView&&a.root.findViewWithTag("home-book:"+pid)!=null&&a.root.findViewWithTag("home-book:"+eid)!=null),"Home carousel shows actual imported books");
   long coverDeadline=android.os.SystemClock.elapsedRealtime()+15000;boolean homeCover=false;
   while(android.os.SystemClock.elapsedRealtime()<coverDeadline){
    homeCover=ui(()->{android.widget.LinearLayout cell=(android.widget.LinearLayout)a.root.findViewWithTag("home-book:"+eid);android.widget.ImageView image=(android.widget.ImageView)cell.getChildAt(0);return "Capa do livro".contentEquals(image.getContentDescription())&&image.getDrawable() instanceof android.graphics.drawable.BitmapDrawable&&image.getColorFilter()==null;});
    if(homeCover)break;android.os.SystemClock.sleep(150);
   }
   check(homeCover,"Home carousel preserves real cover");
   ui(()->{a.root.findViewWithTag("home-carousel-toggle").performClick();return null;});waitForIdleSync();
   check(ui(()->"0".equals(a.store.setting("home.books.auto","1"))),"Carousel animation can be paused");
   ui(()->{a.root.findViewWithTag("home-book:"+pid).performClick();return null;});waitForIdleSync();
   check(ui(()->a.screen.equals("pdf")),"Home cover opens its own book");
   ui(()->{a.store.settingPut("home.books.auto","1");a.home();return null;});waitForIdleSync();''')
])
print('19.0.14: carrossel local com capas reais, controle de movimento e atalhos de estudo.')
