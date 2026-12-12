#!/usr/bin/env python3
from pathlib import Path
import sys,shutil
root=Path(sys.argv[1]);pkg=root/'app/src/main/java/br/com/cadernobiblico/pro'
def edit(path,changes):
    s=path.read_text(encoding='utf-8')
    for old,new in changes:
        if s.count(old)!=1:raise RuntimeError(f'{path.name}: expected unique match: {old[:120]}')
        s=s.replace(old,new,1)
    path.write_text(s,encoding='utf-8')
shutil.copyfile(Path(__file__).with_name('BibleReader.java'),pkg/'BibleReader.java')
p=pkg/'MainActivity.java';s=p.read_text(encoding='utf-8')
start=s.index(' void readChapter(String focus){')
end=s.index(' void verseActions(',start)
legacy=s[start:end].replace('void readChapter(String focus)','void readChapterLegacy(String focus)',1)
s=s[:start]+''' void readChapter(String focus){try{new BibleReader(this).show(focus);}catch(RuntimeException e){LibrarySafety.record(e,"bible / reader",false);readChapterLegacy(focus);}}
 void resumeBible(){
  if(store.count()==0){bibleMenu();return;}
  try{int b=Integer.parseInt(store.setting("bible.reader.book","0")),ch=Integer.parseInt(store.setting("bible.reader.chapter","1"));if(b>=0&&b<Bible.NAMES.length&&ch>0){book=b;chapter=ch;}}catch(NumberFormatException ignored){}
  readChapter();
 }
'''+legacy+s[end:]
s=s.replace('case "bible":bibleMenu();break;','case "bible":resumeBible();break;',1)
s=s.replace('Uri u=data.getData();if(busy)', 'Uri u=data.getData();if(req==71){try{BibleReader.exportImage(this,u);}catch(Exception e){fail(e);}return;}if(busy)',1)
p.write_text(s,encoding='utf-8')
edit(pkg/'StudyFour.java',[
 ('void speakChapter(int book,int ch){String text=chapterText(book,ch);','void speakChapter(int book,int ch){speakText(book,ch,chapterText(book,ch));}\n void speakText(int book,int ch,String text){')
])
edit(pkg/'Journal.java',[
 (' private void edit(long id,String kind,String title,String body,String date,String refs,String answered){',' void prayerFromVerse(String ref){edit(0,JournalTools.KINDS[1],"Oração — "+ref,"",LocalDate.now().toString(),ref,"");}\n private void edit(long id,String kind,String title,String body,String date,String refs,String answered){')
])
edit(pkg/'BibleReader.java',[
 ('tile(actions,"Orar","♡",()->a.journal.open());','tile(actions,"Orar","♡",()->a.journal.prayerFromVerse(reference(v)));')
])
edit(pkg/'ModernUi.java',[
 ('item.setMinimumHeight(dp(56))','item.setMinimumHeight(dp(58))'),
 ('FrameLayout disk=new FrameLayout(a);disk.setBackground(circle(active?(a.privacy.getBoolean("dark",false)?0xff41484e:0xffe4e7e8):Color.TRANSPARENT));','FrameLayout disk=new FrameLayout(a);disk.setBackground(circle(active?(a.privacy.getBoolean("dark",false)?0xff41484e:0xffe4e7e8):Color.TRANSPARENT));'),
 ('FrameLayout.LayoutParams ip=new FrameLayout.LayoutParams(dp(23),dp(23),Gravity.CENTER);','FrameLayout.LayoutParams ip=new FrameLayout.LayoutParams(dp(26),dp(26),Gravity.CENTER);'),
 ('action(t,"Capítulo "+ch,()->{a.book=b;a.chapter=ch;a.readChapter();});row.addView(t,lp);','action(t,"Capítulo "+ch,()->{a.book=b;a.chapter=ch;a.readChapter();});t.setOnLongClickListener(v->{chooseVerse(b,ch);return true;});row.addView(t,lp);'),
 (' void readingHeader(String focus){',''' void chooseVerse(int b,int ch){
  String table=!a.store.setting("alternate_name","").isEmpty()&&a.store.setting("bible.reader.version","primary").equals("alternate")?"alternate":"verses";ArrayList<String> numbers=new ArrayList<>();
  try(Cursor c=a.store.getReadableDatabase().rawQuery("SELECT verse FROM "+table+" WHERE book=? AND chapter=? ORDER BY CAST(verse AS INTEGER),verse",new String[]{""+b,""+ch})){while(c.moveToNext())numbers.add(c.getString(0));}
  if(numbers.isEmpty()){a.toast("Capítulo indisponível nesta tradução.");return;}
  new AlertDialog.Builder(a).setTitle(Bible.NAMES[b]+" "+ch+" — versículo").setItems(numbers.toArray(new String[0]),(d,i)->{a.book=b;a.chapter=ch;a.readChapter(numbers.get(i));}).setNegativeButton("Cancelar",null).show();
 }
 void readingHeader(String focus){''')
])
# Use rounded, consistent line icons; keep the app's five destinations.
res=root/'app/src/main/res/drawable'
paths={
 'nav_home':'M3,10 L12,3 L21,10 M5,9 V20 Q5,21 6,21 H9 V15 Q9,14 10,14 H14 Q15,14 15,15 V21 H18 Q19,21 19,20 V9',
 'nav_bible':'M6,3 H18 Q21,3 21,6 V18 Q21,21 18,21 H6 Q3,21 3,18 V6 Q3,3 6,3 M7,17 H17 M8,8 H16 M12,6 V13',
 'nav_notes':'M7,3 H19 Q21,3 21,5 V19 Q21,21 19,21 H7 Q5,21 5,19 V5 Q5,3 7,3 M3,7 H7 M3,12 H7 M3,17 H7 M10,8 H17 M10,12 H17 M10,16 H15',
 'nav_library':'M4,4 H8 V20 H4 Z M10,4 H14 V20 H10 Z M16,5 L20,4 L23,19 L19,20 Z',
 'nav_tools':'M5,4 H9 Q10,4 10,5 V9 Q10,10 9,10 H5 Q4,10 4,9 V5 Q4,4 5,4 M15,4 H19 Q20,4 20,5 V9 Q20,10 19,10 H15 Q14,10 14,9 V5 Q14,4 15,4 M5,14 H9 Q10,14 10,15 V19 Q10,20 9,20 H5 Q4,20 4,19 V15 Q4,14 5,14 M15,14 H19 Q20,14 20,15 V19 Q20,20 19,20 H15 Q14,20 14,19 V15 Q14,14 15,14',
 'nav_search':'M10,3 A7,7 0,1 0,10 17 A7,7 0,1 0,10 3 M15,15 L21,21'
}
for name,path in paths.items():
    (res/(name+'.xml')).write_text('<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="24dp" android:height="24dp" android:viewportWidth="24" android:viewportHeight="24"><path android:pathData="'+path+'" android:fillColor="#00000000" android:strokeColor="#FFFFFFFF" android:strokeWidth="1.8" android:strokeLineCap="round" android:strokeLineJoin="round"/></vector>',encoding='utf-8')
edit(pkg/'LibrarySafety.java',[('Caderno Bíblico Pro 19.0.6','Caderno Bíblico Pro 19.0.7')])
edit(root/'app/build.gradle',[("versionCode 51; versionName '19.0.6'","versionCode 52; versionName '19.0.7'")])
edit(root/'tests/seventeen_candidate.py',[("c.version(build)=='19.0.6'","c.version(build)=='19.0.7'")])
p=root/'app/src/androidTest/java/br/com/cadernobiblico/pro/LibrarySmoke.java'
edit(p,[
 ('"Compact Bible book grid");','''"Compact Bible book grid");
   ui(()->{a.book=0;a.chapter=1;a.readChapter();return null;});waitForIdleSync();
   check(ui(()->a.root.findViewWithTag("bible-passage") instanceof android.widget.TextView&&a.root.findViewWithTag("bible-chapter-controls")!=null),"New Bible reader visible");
   check(ui(()->{android.widget.TextView t=(android.widget.TextView)a.root.findViewWithTag("bible-passage");android.text.Spanned sp=(android.text.Spanned)t.getText();android.text.style.ClickableSpan[] spans=sp.getSpans(0,sp.length(),android.text.style.ClickableSpan.class);if(spans.length<2)return false;spans[1].onClick(t);return a.root.findViewWithTag("bible-verse-panel").getVisibility()==android.view.View.VISIBLE;}),"Verse selection opens contextual panel");
   ui(()->{a.store.settingPut("bible_night","1");a.readChapter();return null;});waitForIdleSync();
   check(ui(()->((android.widget.TextView)a.root.findViewWithTag("bible-passage")).getCurrentTextColor()==0xfff1f1f0),"Dark Bible theme");
   ui(()->{a.store.settingPut("bible_night","0");a.readChapter();return null;});waitForIdleSync();
   check(ui(()->((android.widget.TextView)a.root.findViewWithTag("bible-passage")).getCurrentTextColor()==0xff202224),"Light Bible theme");
   ui(()->{a.store.getWritableDatabase().execSQL("INSERT INTO alternate(book,chapter,verse,body) VALUES(0,1,'1','TESTE DE TRADUÇÃO LOCAL')");a.store.settingPut("alternate_name","TESTE");a.store.settingPut("bible.reader.version","alternate");a.readChapter();return null;});waitForIdleSync();
   check(ui(()->((android.widget.TextView)a.root.findViewWithTag("bible-passage")).getText().toString().contains("TESTE DE TRADUÇÃO LOCAL")),"Installed alternate translation actually changes text");
   ui(()->{a.store.removeAlternate();a.store.settingPut("bible.reader.version","primary");a.readChapter();return null;});waitForIdleSync();''')
])
print('19.0.7: leitura bíblica, ações contextuais, tradução selecionável e ícones integrados.')
