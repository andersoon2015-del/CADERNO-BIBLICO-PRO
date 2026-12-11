#!/usr/bin/env python3
"""19.0.1: fix the library crash caused by unregistered totalPages metadata."""
from pathlib import Path
import sys
root=Path(sys.argv[1])
pkg=root/'app/src/main/java/br/com/cadernobiblico/pro'
def edit(path, changes):
    s=path.read_text(encoding='utf-8')
    for old,new in changes:
        if s.count(old)!=1: raise RuntimeError(f'{path.name}: expected one match: {old[:120]}')
        s=s.replace(old,new,1)
    path.write_text(s,encoding='utf-8')
edit(pkg/'BookTools.java',[
    ('"author","category","favorite","page","visited"','"author","category","favorite","page","visited","totalPages"'),
    (' public static int page(String saved,int count)', ''' public static int totalPages(String saved){try{return Math.max(0,Integer.parseInt(saved));}catch(RuntimeException e){return 0;}}
 public static int page(String saved,int count)''')
])
edit(pkg/'ModernUi.java',[
    ('int total=Integer.parseInt(a.bookMeta(id,"totalPages","0")),page=Integer.parseInt(a.bookMeta(id,"page","0"));','int total=BookTools.totalPages(a.bookMeta(id,"totalPages","0")),page=BookTools.page(a.bookMeta(id,"page","0"),total);'),
    ('catch(NumberFormatException ignored){}','catch(RuntimeException e){android.util.Log.w("CadernoBiblico","Progresso do livro indisponível; capa preservada",e);}')
])
edit(pkg/'MainActivity.java',[
    ('void openBook(long id,int requested){try(Cursor c=','void openBook(long id,int requested){try(Cursor c='),
    ('readBook(id,title,pages,p);}}}', 'readBook(id,title,pages,p);}}catch(RuntimeException e){android.util.Log.e("CadernoBiblico","Falha ao abrir livro",e);fail(e);}}'),
    ('if(x>=0)return c.getString(x);','if(x>=0&&!c.isNull(x)&&!c.getString(x).trim().isEmpty())return c.getString(x);'),
    ('toast("Livro importado");if(screen.equals("library"))library();','if(isFinishing()||isDestroyed()||locked)return;toast("Livro importado");if(screen.equals("library"))library();')
])
edit(root/'tests/BookToolsTest.java',[
    (' ok(BookTools.page("100",4)==3);',''' // A newly imported book has no reading metadata yet; the shelf must not throw.
 ok(BookTools.key(2,"totalPages").equals("library.2.totalPages"));
 ok(BookTools.totalPages("0")==0);ok(BookTools.totalPages(null)==0);ok(BookTools.totalPages("invalid")==0);ok(BookTools.totalPages("-9")==0);
 ok(BookTools.totalPages("250")==250);ok(BookTools.totalPages("2147483648")==0);
 ok(BookTools.page("2147483647",250)==249);
 for(String field:new String[]{"author","category","favorite","page","visited","totalPages"})ok(BookTools.key(7,field).equals("library.7."+field));
 ok(BookTools.page("100",4)==3);''')
])
edit(root/'app/build.gradle',[("versionCode 45; versionName '19.0.0'","versionCode 46; versionName '19.0.1'")])
edit(root/'tests/seventeen_candidate.py',[("c.version(build)=='19.0.0'","c.version(build)=='19.0.1'")])
print('19.0.1: metadados de progresso corrigidos sem alterar os dados existentes.')
