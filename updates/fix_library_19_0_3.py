#!/usr/bin/env python3
from pathlib import Path
import sys,shutil
root=Path(sys.argv[1]);pkg=root/'app/src/main/java/br/com/cadernobiblico/pro'
def edit(path,changes):
    s=path.read_text(encoding='utf-8')
    for old,new in changes:
        if s.count(old)!=1:raise RuntimeError(f'{path.name}: expected one match: {old[:100]}')
        s=s.replace(old,new,1)
    path.write_text(s,encoding='utf-8')
shutil.copyfile(Path(__file__).with_name('LibraryShelf.java'),pkg/'LibraryShelf.java')
edit(pkg/'MainActivity.java',[
 ('final ModernUi modern=new ModernUi(this);','final ModernUi modern=new ModernUi(this);\n volatile long shelfFocusId=0;'),
 ('try{modern.library();}catch(RuntimeException e)','try{new LibraryShelf(this).show();}catch(RuntimeException e)'),
 ('void importBook(Uri u)throws Exception{','long importBook(Uri u)throws Exception{'),
 ('store.getWritableDatabase().insertOrThrow("books",null,v);}catch(Exception e){target.delete();throw e;}}','return store.getWritableDatabase().insertOrThrow("books",null,v);}catch(Exception e){target.delete();throw e;}}'),
 ('try{importBook(u);runOnUiThread(()->{busy=false;progress.dismiss();if(isFinishing()||isDestroyed()||locked)return;toast("Livro importado");if(screen.equals("library"))library();});}catch(Exception e){runOnUiThread(()->{busy=false;progress.dismiss();fail(e);});}', '''try{long imported=importBook(u);runOnUiThread(()->{busy=false;progress.dismiss();if(isFinishing()||isDestroyed()||locked)return;shelfFocusId=imported;library();toast("Livro importado e disponível na biblioteca");});}catch(LibraryShelf.Duplicate e){runOnUiThread(()->{busy=false;progress.dismiss();if(isFinishing()||isDestroyed()||locked)return;shelfFocusId=e.id;library();toast("Este livro já está na biblioteca. Exibindo exemplar salvo.");});}catch(Exception e){runOnUiThread(()->{busy=false;progress.dismiss();fail(e);});}''')
])
edit(pkg/'StudyThirteen.java',[
 ('SELECT title,path FROM books','SELECT title,path,id FROM books'),
 ('throw new IOException("Livro idêntico já importado: "+c.getString(0))','throw new LibraryShelf.Duplicate(c.getLong(2),c.getString(0))')
])
edit(pkg/'StudySeven.java',[
 ('if(source==null)a.importBook(u);else{','if(source==null){try{a.shelfFocusId=a.importBook(u);}catch(LibraryShelf.Duplicate e){a.shelfFocusId=e.id;}}else{')
])
edit(root/'app/build.gradle',[("versionCode 47; versionName '19.0.2'","versionCode 48; versionName '19.0.3'")])
edit(root/'tests/seventeen_candidate.py',[("c.version(build)=='19.0.2'","c.version(build)=='19.0.3'")])
# Existing safe mode is preserved; users can switch back without losing books.
p=pkg/'LibrarySafety.java';s=p.read_text(encoding='utf-8').replace('Caderno Bíblico Pro 19.0.2','Caderno Bíblico Pro 19.0.3')
p.write_text(s,encoding='utf-8')
p=root/'app/src/androidTest/java/br/com/cadernobiblico/pro/LibrarySmoke.java'
edit(p,[
 ('private long importOne(MainActivity a,File file)throws Exception{', '''private void visible(MainActivity a,long id,String title,boolean tap)throws Exception{
  waitForIdleSync();
  check(ui(()->{
   android.view.View v=a.root.findViewWithTag("shelf-title:"+id);
   android.view.View card=a.root.findViewWithTag("shelf-book:"+id);
   if(!(v instanceof android.widget.TextView)||card==null||!v.isShown()||v.getWidth()<=0||v.getHeight()<=0||!((android.widget.TextView)v).getText().toString().contains(title))return false;
   android.view.ViewParent parent=card.getParent();while(parent!=null&&!(parent instanceof android.widget.ScrollView))parent=parent.getParent();
   if(parent instanceof android.widget.ScrollView){android.graphics.Rect r=new android.graphics.Rect(0,0,card.getWidth(),card.getHeight());card.requestRectangleOnScreen(r,true);}
   return true;
  }),"Title has nonzero visible layout: "+title);
  waitForIdleSync();
  check(ui(()->{android.view.View v=a.root.findViewWithTag("shelf-title:"+id);android.graphics.Rect r=new android.graphics.Rect();return v!=null&&v.getGlobalVisibleRect(r)&&r.width()>0&&r.height()>0;}),"Title actually on screen: "+title);
  if(tap){check(ui(()->a.root.findViewWithTag("shelf-book:"+id).performClick()),"Tap actual book card");waitForIdleSync();}
 }
 private long importOne(MainActivity a,File file)throws Exception{'''),
 ('"Grid survived import "+file.getName());return id;','"Grid survived import "+file.getName());visible(a,id,file.getName(),false);return id;'),
 ('for(long id:new long[]{tid,eid,pid}){ui(()->{a.openBook(id,-1);return null;});','''// Duplicate must reveal the existing title, not add another copy.
   check(importOne(a,pdf)==pid,"Duplicate reveals same book");
   for(long id:new long[]{tid,eid,pid}){visible(a,id,id==tid?"smoke.txt":id==eid?"smoke.epub":"smoke.pdf",true);'''),
 ('"Reopened with all three books");ui(()->{reopened.openBook(pid,-1);return null;});','"Reopened with all three books");visible(reopened,tid,"smoke.txt",false);visible(reopened,eid,"smoke.epub",false);visible(reopened,pid,"smoke.pdf",true);')
])
print('19.0.3: estante, duplicados e testes de visibilidade integrados.')
