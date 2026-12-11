#!/usr/bin/env python3
"""Apply approved UI to the 18.2 source tree; no database migration."""
from pathlib import Path
import sys,shutil,re
root=Path(sys.argv[1])
pkg=root/'app/src/main/java/br/com/cadernobiblico/pro'
def once(s,old,new):
    if s.count(old)!=1: raise ValueError('Expected one occurrence: '+old[:130])
    return s.replace(old,new,1)
p=pkg/'MainActivity.java'
s=p.read_text(encoding='utf-8')
s=once(s,'public class MainActivity extends Activity {','public class MainActivity extends Activity {\n final ModernUi modern=new ModernUi(this);')
s=once(s,' void bottomNav(String page){',' void bottomNav(String page){modern.bottom(page);}\n void bottomNavLegacy(String page){')
s=once(s,' void bibleMenu(){',' void bibleMenu(){modern.bible();}\n void bibleMenuLegacy(){')
s=once(s,' void library(){',' void library(){modern.library();}\n void libraryLegacy(){')
# Preserve the existing verse loop and contextual actions, replace the button-heavy header.
start=s.index(' void readChapter(String focus){')
end=s.index('int size=BibleReading.size(',start)
s=s[:start]+' void readChapter(String focus){base("chapter","Bíblia Livre • leitura offline");modern.readingHeader(focus);'+s[end:]
s=once(s,'View target=null;int[] focusRange=BibleReading.interval(focus);','String theme=store.setting("modern.reading","system");int pageColor=night?INK:theme.equals("sepia")?0xfff2e8d2:theme.equals("light")?0xfffaf9f6:PAPER;int verseColor=night?Color.WHITE:theme.equals("sepia")?0xff594529:theme.equals("light")?INK:NAVY;View target=null;int[] focusRange=BibleReading.interval(focus);')
s=once(s,'size,highlight!=0?INK:night?Color.WHITE:NAVY);','size,highlight!=0?INK:verseColor);')
s=once(s,'else if(night)line.setBackground(bg(INK));','else line.setBackground(bg(pageColor));')
s=once(s,'label(Bible.CREDIT);addButton("Anterior",()->moveChapter(false));addButton("Próximo",()->moveChapter(true));scrollTo(target);','LinearLayout nav=new LinearLayout(this);nav.addView(button("‹ Anterior",()->moveChapter(false)),new LinearLayout.LayoutParams(0,-2,1));nav.addView(button("Próximo ›",()->moveChapter(true)),new LinearLayout.LayoutParams(0,-2,1));content.addView(nav);scrollTo(target);')
# Keep the sermon filters and all previous actions in the existing group, add a fixed FAB.
s=once(s,'heading("Minhas pregações");addButton("+ Nova pregação",()->editor(0,"","",""));LinearLayout actions=beginGroup("Importação, modelos e histórico",false);','heading("Minhas pregações");LinearLayout actions=beginGroup("Importação, modelos e histórico",false);addButton("+ Nova pregação",()->editor(0,"","",""));')
start=s.index(' void notes(){');end=s.index('\n',start)
line=s[start:end]
line=once(line,'content.addView(results);render.run();}','content.addView(results);render.run();modern.sermonAdd();}')
s=s[:start]+line+s[end:]
s=once(s,'else if(screen.equals("reader")||screen.equals("pdf")||screen.equals("resourceCatalog"))library();','else if(screen.equals("chapter")||screen.equals("bibleChapters"))bibleMenu();else if(screen.equals("reader")||screen.equals("pdf")||screen.equals("resourceCatalog"))library();')
# Read progress: denominator is saved only after opening the real file.
s=once(s,'bookPut(id,"page",""+page);bookPut(id,"visited",""+System.currentTimeMillis());','bookPut(id,"page",""+page);bookPut(id,"totalPages",""+pages.size());bookPut(id,"visited",""+System.currentTimeMillis());')
s=once(s,'bookPut(activeBookId,"page",""+pdfPage);','bookPut(activeBookId,"page",""+pdfPage);bookPut(activeBookId,"totalPages",""+n);bookPut(activeBookId,"visited",""+System.currentTimeMillis());')
s=once(s,'"favorite","page","visited"','"favorite","page","visited","totalPages"')
p.write_text(s,encoding='utf-8')
p=pkg/'Dashboard.java';s=p.read_text(encoding='utf-8')
s=once(s,'"home","bible","notes","library","tools","search"','"home","bible","chapter","bibleChapters","notes","library","tools","search"')
p.write_text(s,encoding='utf-8')
p=root/'app/build.gradle';s=p.read_text(encoding='utf-8');p.write_text(once(s,"versionCode 44; versionName '18.2.0'","versionCode 45; versionName '19.0.0'"),encoding='utf-8')
p=root/'tests/seventeen_candidate.py';s=p.read_text(encoding='utf-8');p.write_text(once(s,"c.version(build)=='18.2.0'","c.version(build)=='19.0.0'"),encoding='utf-8')
shutil.copyfile(Path(__file__).with_name('ModernUi.java'),pkg/'ModernUi.java')
# Do not show invented progress: only show it for a known page total.
p=pkg/'ModernUi.java';s=p.read_text(encoding='utf-8')
s=once(s,'action(cell,title,()->a.openBook(id,-1));','''if(grid){try{int total=Integer.parseInt(a.bookMeta(id,"totalPages","0")),page=Integer.parseInt(a.bookMeta(id,"page","0"));if(total>0){ProgressBar progress=new ProgressBar(a,null,android.R.attr.progressBarStyleHorizontal);progress.setMax(total);progress.setProgress(Math.min(total,Math.max(0,page+1)));progress.setContentDescription("Progresso da leitura");cell.addView(progress,new LinearLayout.LayoutParams(-1,dp(6)));}}catch(NumberFormatException ignored){}}action(cell,title,()->a.openBook(id,-1));''')
p.write_text(s,encoding='utf-8')
print('Interface 19.0.0 aplicada; integração e pontos de substituição conferidos.')
