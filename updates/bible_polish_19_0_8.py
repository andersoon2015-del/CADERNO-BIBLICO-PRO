#!/usr/bin/env python3
from pathlib import Path
import sys
root=Path(sys.argv[1]);pkg=root/'app/src/main/java/br/com/cadernobiblico/pro'
def edit(path,changes):
    s=path.read_text(encoding='utf-8')
    for old,new in changes:
        if s.count(old)!=1:raise RuntimeError(f'{path.name}: expected one match: {old[:120]}')
        s=s.replace(old,new,1)
    path.write_text(s,encoding='utf-8')
res=root/'app/src/main/res/drawable'
paths={
 'reader_speaker':'M3,9 H7 L12,4 V20 L7,15 H3 Z M16,9 Q19,12 16,15 M19,5 Q25,12 19,19',
 'reader_left':'M14.5,5 L7.5,12 L14.5,19',
 'reader_right':'M9.5,5 L16.5,12 L9.5,19',
 'reader_play':'M8,5 L19,12 L8,19 Z',
 'reader_stop':'M7,7 H17 V17 H7 Z',
 'reader_more':'M5,12 H5.1 M12,12 H12.1 M19,12 H19.1',
 'reader_globe':'M12,3 A9,9 0,1 0,12 21 A9,9 0,1 0,12 3 M3,12 H21 M12,3 C7,7 7,17 12,21 M12,3 C17,7 17,17 12,21'
}
for name,path in paths.items():
    fill='#FFFFFFFF' if name in ('reader_play','reader_stop') else '#00000000'
    stroke='3' if name=='reader_more' else '1.9'
    (res/(name+'.xml')).write_text('<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="24dp" android:height="24dp" android:viewportWidth="24" android:viewportHeight="24"><path android:pathData="'+path+'" android:fillColor="'+fill+'" android:strokeColor="#FFFFFFFF" android:strokeWidth="'+stroke+'" android:strokeLineCap="round" android:strokeLineJoin="round"/></vector>',encoding='utf-8')
edit(pkg/'BibleReader.java',[
 ('TextView passage,play,sound;','TextView passage; ImageView play;'),
 (' void show(String focus){',''' ImageView glyph(int resource,String desc,Runnable action){
  ImageView icon=new ImageView(a);icon.setImageResource(resource);icon.setColorFilter(ink);icon.setScaleType(ImageView.ScaleType.CENTER_INSIDE);icon.setPadding(dp(10),dp(10),dp(10),dp(10));click(icon,desc,action);return icon;
 }
 GradientDrawable endShape(boolean left){GradientDrawable d=new GradientDrawable();d.setColor(pill);float r=dp(24);d.setCornerRadii(left?new float[]{r,r,0,0,0,0,r,r}:new float[]{0,0,r,r,r,r,0,0});return d;}
 void show(String focus){'''),
 ('ImageView speaker=new ImageView(a);speaker.setImageResource(android.R.drawable.ic_lock_silent_mode_off);speaker.setColorFilter(ink);speaker.setPadding(dp(9),dp(9),dp(9),dp(9));click(speaker,"Ouvir ou parar capítulo",this::audio);','ImageView speaker=glyph(R.drawable.reader_speaker,"Ouvir ou parar capítulo",this::audio);speaker.setTag("bible-audio-icon");'),
 ('ImageView search=a.dashboardIcon("search",ink);search.setPadding(dp(10),dp(10),dp(10),dp(10));click(search,"Pesquisar Bíblia",this::search);','ImageView search=glyph(R.drawable.nav_search,"Pesquisar Bíblia",this::search);'),
 ('TextView more=control("⋯","Mais opções",()->{});','ImageView more=glyph(R.drawable.reader_more,"Mais opções",()->{});'),
 ('translation.setPadding(dp(9),0,dp(9),0);','translation.setPadding(dp(9),0,dp(9),0);android.graphics.drawable.Drawable globe=a.getDrawable(R.drawable.reader_globe).mutate();globe.setTint(ink);globe.setBounds(0,0,dp(17),dp(17));translation.setCompoundDrawables(globe,null,null,null);translation.setCompoundDrawablePadding(dp(5));'),
 ('play=control("▶","Reproduzir leitura",this::audio);','play=glyph(R.drawable.reader_play,"Reproduzir leitura",this::audio);play.setTag("bible-play-icon");'),
 ('TextView previous=control("‹","Capítulo anterior",()->move(false));previous.setBackground(bg(pill,14));','ImageView previous=glyph(R.drawable.reader_left,"Capítulo anterior",()->move(false));previous.setBackground(endShape(true));previous.setTag("bible-previous");'),
 ('p.setMargins(dp(5),0,dp(2),0);','p.setMargins(dp(5),0,dp(1),0);'),
 ('place.setBackground(bg(pill,12));','place.setBackgroundColor(pill);'),
 ('TextView next=control("›","Próximo capítulo",()->move(true));next.setBackground(bg(pill,14));','ImageView next=glyph(R.drawable.reader_right,"Próximo capítulo",()->move(true));next.setBackground(endShape(false));next.setTag("bible-next");'),
 ('np.setMargins(dp(2),0,0,0);','np.setMargins(dp(1),0,0,0);'),
 ('playing=true;play.setText("■");','playing=true;play.setImageResource(R.drawable.reader_stop);')
])
p=pkg/'BibleReader.java';s=p.read_text(encoding='utf-8')
assert s.count('play.setText("▶")')==2
p.write_text(s.replace('play.setText("▶")','play.setImageResource(R.drawable.reader_play)'),encoding='utf-8')
# One continuous, named list; testament headings are not filters.
p=pkg/'ModernUi.java';s=p.read_text(encoding='utf-8')
start=s.index('  LinearLayout tabs=new LinearLayout(a);Button at=compactTab(')
end=s.index(' void chapters(int b)',start)
s=s[:start]+'''  EditText q=a.edit("Buscar livro","",false);styleSearch(q);
  LinearLayout results=new LinearLayout(a);results.setOrientation(1);results.setTag("bible-all-books");a.content.addView(results,new LinearLayout.LayoutParams(-1,-2));
  Runnable render=()->{
   results.removeAllViews();String term=Organizer.fold(q.getText().toString().trim());int last=-1,n=0;
   for(int b=0;b<Bible.NAMES.length;b++){
    if(!term.isEmpty()&&!Organizer.fold(Bible.NAMES[b]).contains(term)&&!Organizer.fold(PT_BOOKS[b]).contains(term)&&!Organizer.fold(Bible.CODES[b]).contains(term))continue;
    int section=b<39?0:1;if(section!=last){
     TextView label=a.text(section==0?"Antigo Testamento":"Novo Testamento",13,a.NAVY);label.setTypeface(null,Typeface.BOLD);label.setPadding(dp(12),dp(16),dp(12),dp(8));label.setAlpha(.7f);results.addView(label,new LinearLayout.LayoutParams(-1,-2));last=section;
    }
    final int index=b;LinearLayout line=new LinearLayout(a);line.setGravity(Gravity.CENTER_VERTICAL);line.setPadding(dp(12),0,dp(10),0);line.setTag("bible-book:"+b);
    TextView name=a.text(Bible.NAMES[b],17,a.NAVY);name.setGravity(Gravity.CENTER_VERTICAL);name.setMaxLines(2);line.addView(name,new LinearLayout.LayoutParams(0,-1,1));
    ImageView arrow=new ImageView(a);arrow.setImageResource(R.drawable.reader_right);arrow.setColorFilter(a.NAVY);arrow.setAlpha(.55f);arrow.setScaleType(ImageView.ScaleType.CENTER_INSIDE);line.addView(arrow,new LinearLayout.LayoutParams(dp(32),dp(32)));
    action(line,Bible.NAMES[b],()->chapters(index));results.addView(line,new LinearLayout.LayoutParams(-1,dp(52)));
    View divider=new View(a);divider.setBackgroundColor(a.privacy.getBoolean("dark",false)?0xff333333:0xffe2e2e2);results.addView(divider,new LinearLayout.LayoutParams(-1,dp(1)));n++;
   }
   if(n==0)results.addView(a.text("Nenhum livro encontrado.",15,a.NAVY));
  };
  watch(q,render);render.run();
 }
'''+s[end:]
# Chapter choices should reflect the currently selected translation, rather than always the primary.
old='rawQuery("SELECT DISTINCT chapter FROM verses WHERE book=? ORDER BY chapter",new String[]{""+b})'
new='rawQuery("SELECT DISTINCT chapter FROM "+(!a.store.setting("alternate_name","").isEmpty()&&a.store.setting("bible.reader.version","primary").equals("alternate")?"alternate":"verses")+" WHERE book=? ORDER BY chapter",new String[]{""+b})'
assert s.count(old)==1
p.write_text(s.replace(old,new),encoding='utf-8')
edit(pkg/'LibrarySafety.java',[('Caderno Bíblico Pro 19.0.7','Caderno Bíblico Pro 19.0.8')])
edit(root/'app/build.gradle',[("versionCode 52; versionName '19.0.7'","versionCode 53; versionName '19.0.8'")])
edit(root/'tests/seventeen_candidate.py',[("c.version(build)=='19.0.7'","c.version(build)=='19.0.8'")])
p=root/'app/src/androidTest/java/br/com/cadernobiblico/pro/LibrarySmoke.java'
edit(p,[
 ('"Compact Bible book grid");','''"Continuous Bible book list");
   check(ui(()->{android.view.View all=a.root.findViewWithTag("bible-all-books");if(all==null)return false;for(int i=0;i<66;i++)if(all.findViewWithTag("bible-book:"+i)==null)return false;return true;}),"All 66 books in a single list");'''),
 ('"New Bible reader visible");','''"New Bible reader visible");
   check(ui(()->a.root.findViewWithTag("bible-audio-icon") instanceof android.widget.ImageView&&a.root.findViewWithTag("bible-play-icon") instanceof android.widget.ImageView&&a.root.findViewWithTag("bible-previous") instanceof android.widget.ImageView&&a.root.findViewWithTag("bible-next") instanceof android.widget.ImageView&&a.root.findViewWithTag("bible-chapter-picker").getBackground() instanceof android.graphics.drawable.ColorDrawable),"Vector controls and straight center");
   ui(()->{a.root.findViewWithTag("bible-chapter-picker").performClick();return null;});waitForIdleSync();
   check(ui(()->a.root.findViewWithTag("bible-book:65")!=null),"Picker includes Apocalypse without switching tabs");
   ui(()->{a.root.findViewWithTag("bible-book:65").performClick();return null;});waitForIdleSync();
   check(ui(()->a.screen.equals("bibleChapters")),"Book opens chapter picker");
   ui(()->{a.book=0;a.chapter=1;a.readChapter();return null;});waitForIdleSync();''')
])
print('19.0.8: controles vetoriais, barra unificada e lista contínua de 66 livros.')
