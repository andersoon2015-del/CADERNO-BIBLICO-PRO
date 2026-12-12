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
shutil.copyfile(Path(__file__).with_name('TranslationCatalog.java'),pkg/'TranslationCatalog.java')
p=pkg/'BibleReader.java';s=p.read_text(encoding='utf-8')
start=s.index(' void versions(){');end=s.index('\n',start)
s=s[:start]+' void versions(){TranslationCatalog.show(a,()->a.readChapter());}'+s[end:]
p.write_text(s,encoding='utf-8')
edit(pkg/'MainActivity.java',[
 ('heading("Central de conteúdo");','heading("Central de conteúdo");addButton("Traduções da Bíblia",()->TranslationCatalog.show(this,this::downloads));'),
 ('else if(screen.equals("privacy")||screen.equals("moreStudy")','else if(screen.equals("translationCatalog"))readChapter();else if(screen.equals("privacy")||screen.equals("moreStudy")')
])
edit(pkg/'MoreUi.java',[
 ('"Traduções, instalação e downloads",a::downloads);','"Traduções, instalação e downloads",a::downloads);')
])
edit(pkg/'LibrarySafety.java',[('Caderno Bíblico Pro 19.0.14','Caderno Bíblico Pro 19.0.15')])
edit(root/'app/build.gradle',[("versionCode 59; versionName '19.0.14'","versionCode 60; versionName '19.0.15'")])
edit(root/'tests/seventeen_candidate.py',[( "c.version(build)=='19.0.14'","c.version(build)=='19.0.15'")])
p=root/'app/src/androidTest/java/br/com/cadernobiblico/pro/LibrarySmoke.java'
edit(p,[
 ('"Carousel animation can be paused");','''"Carousel animation can be paused");
   check(ui(()->{
     android.database.sqlite.SQLiteDatabase db=a.store.getWritableDatabase();
     TranslationCatalog.ensure(db);
     return TranslationCatalog.PACKS.length==4&&TranslationCatalog.count(db,"poronbv")==0;
   }),"Optional editions are not preinstalled");
   ui(()->{TranslationCatalog.show(a,a::home);return null;});waitForIdleSync();
   check(ui(()->a.screen.equals("translationCatalog")),"Translation catalog accessible");
   // Synthetic package only in instrumentation; a failed import must roll back.
   java.io.ByteArrayOutputStream testBible=new java.io.ByteArrayOutputStream();
   try(java.util.zip.ZipOutputStream zip=new java.util.zip.ZipOutputStream(testBible)){
    zip.putNextEntry(new java.util.zip.ZipEntry("test.xml"));
    zip.write("<usfx><book id='GEN'><c id='1'/><v id='1'/>Teste<ve/></book></usfx>".getBytes(java.nio.charset.StandardCharsets.UTF_8));zip.closeEntry();
   }
   boolean rejected=false;
   try{TranslationCatalog.install(a.store.getWritableDatabase(),TranslationCatalog.PACKS[0],new java.io.ByteArrayInputStream(testBible.toByteArray()));}catch(Exception ex){rejected=true;}
   check(rejected&&TranslationCatalog.count(a.store.getWritableDatabase(),"poronbv")==0,"Incomplete package rejected without changing installed text");
   ui(()->{a.home();return null;});waitForIdleSync();''')
])
print('19.0.15: catálogo de traduções opcionais e validação antes da instalação.')
