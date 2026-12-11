#!/usr/bin/env python3
from pathlib import Path
import sys, shutil
root=Path(sys.argv[1]); pkg=root/'app/src/main/java/br/com/cadernobiblico/pro'
def edit(path,changes):
    s=path.read_text(encoding='utf-8')
    for old,new in changes:
        if s.count(old)!=1: raise RuntimeError(f'{path.name}: expected one match: {old[:110]}')
        s=s.replace(old,new,1)
    path.write_text(s,encoding='utf-8')
shutil.copyfile(Path(__file__).with_name('LibrarySafety.java'),pkg/'LibrarySafety.java')
edit(pkg/'MainActivity.java',[
 ('super.onCreate(b);if(dark)', 'super.onCreate(b);LibrarySafety.install(this);LibrarySafety.stage("startup");if(dark)'),
 ('if(privacy.getBoolean("lock",false))lockScreen();else home();}', 'if(privacy.getBoolean("lock",false))lockScreen();else{home();LibrarySafety.afterStart(this);}}'),
 ('screen=page;getWindow()', 'screen=page;LibrarySafety.stage(page);getWindow()'),
 ('void library(){modern.library();}', 'void library(){if(LibrarySafety.safe()){LibrarySafety.list(this);return;}try{modern.library();}catch(RuntimeException e){LibrarySafety.record(e,"library / grid",false);LibrarySafety.list(this);}}'),
 ('String name(Uri u){try(Cursor c=', 'String name(Uri u){if("file".equals(u.getScheme())&&u.getPath()!=null)return new File(u.getPath()).getName();try(Cursor c='),
 ('void importBook(Uri u)throws Exception{String title=', 'void importBook(Uri u)throws Exception{LibrarySafety.operation("importBook");String title='),
 ('if(screen.equals("library"))library();', 'if(screen.equals("library"))library();'),
 ('void closePdf(){if(pdf!=null){pdf.close();pdf=null;}', 'void closePdf(){if(pdf!=null){try{pdf.close();}catch(RuntimeException e){LibrarySafety.record(e,"pdf / close",false);}finally{pdf=null;}}'),
 ('int w=Math.min(1200,Math.max(200,getResources().getDisplayMetrics().widthPixels-dp(32)));int he=Math.min(2400,', 'int w=Math.min(900,Math.max(200,getResources().getDisplayMetrics().widthPixels-dp(32)));int he=Math.min(1600,'),
 ('}catch(Exception e){fail(e);}addButton("Biblioteca",()->library());}', '}catch(Exception e){LibrarySafety.record(e,"pdf / render",false);fail(e);}catch(OutOfMemoryError e){LibrarySafety.record(e,"pdf / memory",false);closePdf();toast("Memória insuficiente para esta página. Volte à biblioteca.");}addButton("Biblioteca",()->library());}'),
 ('android.util.Log.e("CadernoBiblico","Falha ao abrir livro",e);fail(e);', 'LibrarySafety.record(e,"reader / openBook",false);fail(e);'),
 ('if(isFinishing()||isDestroyed()||locked)return;toast("Livro importado");', 'if(isFinishing()||isDestroyed()||locked)return;toast("Livro importado");')
])
# Guard deferred render callbacks, limit the grid to manageable batches, keep safe list available.
edit(pkg/'ModernUi.java',[
 ('"Pesquisar no acervo","Fontes gratuitas"', '"Pesquisar no acervo","Fontes gratuitas","Modo seguro / lista simples","Diagnóstico local"'),
 ('()->a.twelve.search(""),()->a.resourceCatalog()}));a.content.addView(header);','()->a.twelve.search(""),()->a.resourceCatalog(),()->{LibrarySafety.safe(true);a.library();},()->LibrarySafety.report(a)}));a.content.addView(header);'),
 ('Runnable render=()->{results.removeAllViews();boolean grid=', 'int[] limit={60};Runnable render=()->{if(!a.screen.equals("library"))return;try{results.removeAllViews();boolean grid='),
 ('if(n%cols==0){row=new LinearLayout(a);', 'if(n>=limit[0]){results.addView(a.button("Mais livros",()->{limit[0]+=60;libraryRender[0].run();}));break;}if(n%cols==0){row=new LinearLayout(a);'),
 ('int[] limit={60};Runnable render=', 'int[] limit={60};final Runnable[] libraryRender={null};Runnable render='),
 ('action(cell,title,()->a.openBook(id,-1));','action(cell,title,()->LibrarySafety.open(a,id));'),
 ('if(n==0)results.addView(a.text("Nenhum livro por aqui. Use + para adicionar seus materiais.",16,a.NAVY));};','if(n==0)results.addView(a.text("Nenhum livro por aqui. Use + para adicionar seus materiais.",16,a.NAVY));}catch(RuntimeException e){LibrarySafety.record(e,"library / render",false);LibrarySafety.list(a);}};libraryRender[0]=render;'),
 ('watch(q,render);filter.setOnItemSelectedListener', 'watch(q,()->{limit[0]=60;render.run();});filter.setOnItemSelectedListener')
])
edit(pkg/'StudySeven.java',[
 ('a.heading("Diagnóstico local");ActivityManager', 'a.heading("Diagnóstico local");a.addButton("Copiar relatório de falhas",()->LibrarySafety.report(a));ActivityManager')
])
edit(pkg/'StudyNine.java',[
 ('a.dashboardLink("tools","Sobre e apoie este projeto",a::about);','a.dashboardLink("tools","Diagnóstico de falhas",()->LibrarySafety.report(a));a.dashboardLink("tools","Sobre e apoie este projeto",a::about);')
])
edit(root/'app/build.gradle',[
 ("versionCode 46; versionName '19.0.1'","versionCode 47; versionName '19.0.2'; testInstrumentationRunner 'br.com.cadernobiblico.pro.LibrarySmoke'")])
edit(root/'tests/seventeen_candidate.py',[("c.version(build)=='19.0.1'","c.version(build)=='19.0.2'")])
dest=root/'app/src/androidTest/java/br/com/cadernobiblico/pro';dest.mkdir(parents=True,exist_ok=True)
shutil.copyfile(Path(__file__).with_name('LibrarySmoke.java'),dest/'LibrarySmoke.java')
print('19.0.2: recuperação local, diagnóstico e testes Android integrados.')
