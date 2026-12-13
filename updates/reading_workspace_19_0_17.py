#!/usr/bin/env python3
"""Apply after contextual_study_19_0_17.py; no build triggered."""
from pathlib import Path
import re,sys,shutil
root=Path(sys.argv[1]);pkg=root/'app/src/main/java/br/com/cadernobiblico/pro'
def edit(p,changes):
    s=p.read_text(encoding='utf-8')
    for old,new in changes:
        if s.count(old)!=1:raise RuntimeError(f'{p.name}: expected one match: {old[:140]}')
        s=s.replace(old,new,1)
    p.write_text(s,encoding='utf-8')
def method(s,signature,replacement):
    start=s.index(signature);opening=s.index('{',start);depth=0
    tokens=re.compile(r'"(?:\\.|[^"\\])*"|\'(?:\\.|[^\'\\])*\'|//[^\n]*|/\*[\s\S]*?\*/|[{}]')
    for m in tokens.finditer(s,opening):
        if m.group()=='{':depth+=1
        elif m.group()=='}':
            depth-=1
            if depth==0:return s[:start]+replacement+s[m.end():]
    raise RuntimeError('Unbalanced method '+signature)
shutil.copyfile(Path(__file__).with_name('ReadingWorkspace.java'),pkg/'ReadingWorkspace.java')
p=pkg/'MainActivity.java';s=p.read_text(encoding='utf-8')
s=method(s,'void readingPlan(){','''String planOrigin="home",notebookOrigin="chapter";
 ReadingWorkspace notebookWorkspace;
 boolean notebookReader=false;
 void readingPlan(){
  if(!"plan".equals(screen)&&!"planReading".equals(screen))planOrigin="home".equals(screen)?"home":"morePlans".equals(screen)?"morePlans":"nineMenu";
  new ReadingWorkspace(this).plan();
 }
 void backFromPlan(){if("home".equals(planOrigin))home();else if("morePlans".equals(planOrigin))new MoreUi(this).plans();else nine.menu();}
''')
s=method(s,'void verseNotes(){','''void verseNotes(){
  if(!"verseNotes".equals(screen)&&!"notebookDetail".equals(screen))notebookOrigin="chapter".equals(screen)?"chapter":"tools".equals(screen)?"tools":"nineMenu";
  notebookWorkspace=new ReadingWorkspace(this);notebookWorkspace.notebook();
 }
 void backFromNotebook(){if("chapter".equals(notebookOrigin))readChapter();else if("tools".equals(notebookOrigin))toolsMenu();else nine.menu();}
''')
s=method(s,'void editVerseNote(int b,int ch,String v,Runnable after){','void editVerseNote(int b,int ch,String v,Runnable after){ReadingWorkspace.editor(this,b,ch,v,after);}')
# Clear the special reader return when explicitly selecting a bottom navigation destination.
s=s.replace('void go(String id){if(locked)return;flush();','void go(String id){if(locked)return;notebookReader=false;flush();',1)
anchor='if(("studyPassagePick".equals(screen)||"studyPassageResult".equals(screen))&&studyFlow!=null)'
assert s.count(anchor)==1
s=s.replace(anchor,'''if("planReading".equals(screen)){new ReadingWorkspace(this).plan();return;}
 if("plan".equals(screen)){backFromPlan();return;}
 if("notebookDetail".equals(screen)&&notebookWorkspace!=null){notebookWorkspace.notebook();return;}
 if("verseNotes".equals(screen)){backFromNotebook();return;}
 if("chapter".equals(screen)&&notebookReader&&notebookWorkspace!=null){notebookReader=false;notebookWorkspace.detail();return;}
 if("tenAccess".equals(screen)){new MoreUi(this).plans();return;}
 if("fiveBooks".equals(screen)){new MoreUi(this).study();return;}
 if("fiveBook".equals(screen)){five.panorama();return;}
 '''+anchor,1)
p.write_text(s,encoding='utf-8')
p=pkg/'DailyHome.java'
edit(p,[
 ('"SELECT id,title FROM notes WHERE "+Store.ACTIVE+" ORDER BY updated DESC,id DESC LIMIT 1"','"SELECT n.id,n.title FROM notes n LEFT JOIN sermon_meta m ON n.id=m.note_id WHERE COALESCE(m.trashed,0)=0 AND COALESCE(m.status,\'Rascunho\')=\'Rascunho\' ORDER BY n.updated DESC,n.id DESC LIMIT 1"'),
 ('name==null||name.trim().isEmpty()?"Retomar última pregação":name,()->SermonWorkspace.preview(a,id)','name==null||name.trim().isEmpty()?"Continuar rascunho":name+" · Rascunho",()->a.openSermon(id)')
])
# No new mental-map workflow in the editor. Previously saved entries remain untouched.
p=pkg/'SermonWorkspace.java'
edit(p,[('if(low.contains("assistente integrado")','if(low.contains("mapa mental")||low.contains("assistente integrado")')])
# Add a useful direct notebook route without another generic dashboard.
p=pkg/'MoreUi.java'
edit(p,[('  item(secondary,"study-more","tools","Referências e materiais"','  item(secondary,"study-notes","verseNotes","Minhas anotações","Consulte seus registros",a::verseNotes);\n  item(secondary,"study-more","tools","Referências e materiais"')])
p=pkg/'MainActivity.java'
edit(p,[('"chapter".equals(screen)?"chapter":"tools".equals(screen)?"tools":"nineMenu"','"chapter".equals(screen)?"chapter":"tools".equals(screen)?"tools":"moreStudy".equals(screen)?"moreStudy":"nineMenu"'),
 ('else if("tools".equals(notebookOrigin))toolsMenu();else nine.menu();','else if("tools".equals(notebookOrigin))toolsMenu();else if("moreStudy".equals(notebookOrigin))new MoreUi(this).study();else nine.menu();')])
# Assertions are staged for the next authorized compilation.
p=root/'app/src/androidTest/java/br/com/cadernobiblico/pro/LibrarySmoke.java'
edit(p,[('"Selection back returns to tools");','''"Selection back returns to tools");
   long previousPlan=ui(()->a.store.plan());
   ui(()->{a.store.settingPut("reading_plan","0");new MoreUi(a).plans();a.readingPlan();return null;});waitForIdleSync();
   check(ui(()->a.root.findViewWithTag("plan-summary")!=null&&a.root.findViewWithTag("plan-read-next")!=null),"Reading plan progress and next passage");
   ui(()->{a.root.findViewWithTag("plan-read-next").performClick();return null;});waitForIdleSync();
   check(ui(()->a.screen.equals("planReading")&&a.root.findViewWithTag("plan-mark-read")!=null),"Read selected plan passage without leaving plan flow");
   ui(()->{a.root.findViewWithTag("plan-mark-read").performClick();return null;});waitForIdleSync();
   check(ui(()->a.screen.equals("plan")&&ReadingPlan.done(a.store.plan(),0)),"Explicit reading completion persisted");
   ui(()->{a.store.settingPut("reading_plan",""+previousPlan);a.onBackPressed();return null;});waitForIdleSync();
   check(ui(()->a.screen.equals("morePlans")),"Plan returns to originating menu");''')])
print('19.0.17: plano de leitura, anotações paginadas, rascunhos no início e retornos locais.')

# Exercise the actual current home queries rather than the retired dashboard.
(root/'tests/dashboard_sqlite.py').write_text(r'''import sqlite3,re
from pathlib import Path
root=Path(__file__).resolve().parent.parent
pkg=root/'app/src/main/java/br/com/cadernobiblico/pro'
home=(pkg/'DailyHome.java').read_text()
shelf=(pkg/'HomeShelf.java').read_text()
store=(pkg/'Store.java').read_text()
db=sqlite3.connect(':memory:')
for sql in re.findall(r'd\.execSQL\("(CREATE TABLE [^"]+)"\)',store):db.execute(sql)
def query(src,prefix):
    return next(q for q in re.findall(r'rawQuery\("([^"\n]+)"',src) if q.startswith(prefix))
bible=query(home,'SELECT h.book,h.chapter FROM history h')
books=query(shelf,'SELECT id,title,path,kind FROM books')
draft=query(home,'SELECT n.id,n.title FROM notes n LEFT JOIN sermon_meta')
assert db.execute(bible).fetchall()==[]
assert db.execute(books).fetchall()==[]
assert db.execute(draft).fetchall()==[]
db.executemany('INSERT INTO history VALUES(?,?,?)',[(1,1,1),(2,2,3),(3,3,9)])
db.executemany('INSERT INTO verses VALUES(?,?,?,?,?)',[(1,1,'1','a','a'),(2,2,'1','b','b')])
assert db.execute(bible).fetchall()==[(2,2)]
db.execute('DELETE FROM verses WHERE book=2')
assert db.execute(bible).fetchall()==[(1,1)]
db.executemany('INSERT INTO books VALUES(?,?,?,?,?)',[(i,str(i),'p','txt','') for i in range(1,6)])
assert [r[0] for r in db.execute(books)]==[5,4,3,2,1]
db.execute('DELETE FROM books WHERE id=3')
assert [r[0] for r in db.execute(books)]==[5,4,2,1]
db.executemany('INSERT INTO notes VALUES(?,?,?,?,?)',[(i,str(i),'','',i) for i in range(1,6)])
db.execute('INSERT INTO sermon_meta(note_id,trashed) VALUES(5,1)')
db.execute("INSERT INTO sermon_meta(note_id,status) VALUES(4,'Finalizada')")
assert db.execute(draft).fetchall()==[(3,'3')]
db.execute("INSERT INTO sermon_meta(note_id,status) VALUES(3,'Finalizada')")
assert db.execute(draft).fetchall()==[(2,'2')]
db.execute("UPDATE sermon_meta SET status='Rascunho' WHERE note_id=4")
assert db.execute(draft).fetchall()==[(4,'4')]
db.execute("UPDATE sermon_meta SET status='Finalizada' WHERE note_id=4")
db.execute("INSERT INTO sermon_meta(note_id,status) VALUES(1,'Finalizada'),(2,'Finalizada')")
assert db.execute(draft).fetchall()==[]
print('Inicio SQLite: leitura recente, livros e filtro de rascunhos aprovados.')
''',encoding='utf-8')
