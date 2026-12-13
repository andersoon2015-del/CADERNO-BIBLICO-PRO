#!/usr/bin/env python3
"""Apply after settings_polish_19_0_17.py."""
from pathlib import Path
import sys,shutil
root=Path(sys.argv[1]);pkg=root/'app/src/main/java/br/com/cadernobiblico/pro'
def edit(p,changes):
    s=p.read_text(encoding='utf-8')
    for old,new in changes:
        if s.count(old)!=1:raise RuntimeError(f'{p.name}: expected one match: {old[:140]}')
        s=s.replace(old,new,1)
    p.write_text(s,encoding='utf-8')
def block(p,start,end,replacement):
    s=p.read_text(encoding='utf-8')
    i=s.index(start);j=s.index(end,i+len(start))
    p.write_text(s[:i]+replacement+s[j:],encoding='utf-8')
for file in ('StudyFlow.java','JournalUi.java'):
    shutil.copyfile(Path(__file__).with_name(file),pkg/file)
block(pkg/'MoreUi.java',' void study(){',' void ministry(){',''' void study(){
  start("moreStudy","Estudar","");
  LinearLayout g=group("BÍBLIA");
  item(g,"study-passage","bible","Estudo por passagem","Escolha livro, capítulo e versículo",()->StudyFlow.begin(a));
  item(g,"study-search","contextSearch","Encontrar versículos","Por palavra ou referência",()->StudyFlow.dialog(a,"",null));
  item(g,"study-panorama","studyLibrary","Panorama dos livros","Contexto e temas",a.five::panorama);
  LinearLayout secondary=group("CONSULTAR");
  item(secondary,"study-more","tools","Referências e materiais","Comentários, dicionário e mapas",a::toolsMenu);
 }
 void plans(){
  start("morePlans","Plano de leitura","");
  LinearLayout g=group("LEITURA");
  item(g,"plan-reading","plan","Plano de leitura","Acompanhe seu progresso",a::readingPlan);
  item(g,"plan-profile","tools","Acessibilidade","",a.ten::access);
 }
''')
edit(pkg/'MoreUi.java',[('"Plano de estudo e leitura","Organize sua rotina de estudos"','"Plano de leitura","Acompanhe sua leitura"')])
p=pkg/'MainActivity.java'
s=p.read_text(encoding='utf-8')
i=s.index('void toolsMenu(){');j=s.index('\n }',i)+3
s=s[:i]+'''void toolsMenu(){
  MoreUi ui=new MoreUi(this);ui.start("tools","Referências e materiais","");
  LinearLayout g=ui.group("CONSULTAR");
  ui.item(g,"tools-comments","studyLibrary","Comentários e dicionário","",this::studyLibrary);
  ui.item(g,"tools-words","contextSearch","Estudo de palavras","",this::wordStudies);
  ui.item(g,"tools-atlas","atlas","Atlas bíblico","",this::atlas);
 }'''+s[j:]
p.write_text(s,encoding='utf-8')
edit(p,[('void homeDetailed(){home();}','void homeDetailed(){home();}\n StudyFlow studyFlow;'),
 ('if(locked){finish();return;}','''if(locked){finish();return;}
 if(("studyPassagePick".equals(screen)||"studyPassageResult".equals(screen))&&studyFlow!=null){studyFlow.back();return;}
 if(java.util.Arrays.asList("studyLibrary","words","atlas","fiveBooks","fiveBook","topics").contains(screen)){if("fiveBook".equals(screen))five.panorama();else if("fiveBooks".equals(screen))new MoreUi(this).study();else toolsMenu();return;}
 if("tools".equals(screen)){new MoreUi(this).study();return;}
 if("journal".equals(screen)){nine.menu();return;}
 ''')])
edit(pkg/'BibleReader.java',[
 ('()->a.five.chapter(new References.Ref(book,chapter,0,0))','()->StudyFlow.direct(a,new References.Ref(book,chapter,0,0))'),
 ('()->a.nine.verse(book,chapter,v.id,v.body)','()->{int[] range=BibleReading.interval(v.id);if(range!=null)StudyFlow.direct(a,new References.Ref(book,chapter,range[0],range[1]));}')
])
edit(pkg/'HomeShelf.java',[('false,a::contextualSearch);','false,()->StudyFlow.dialog(a,"",null));')])
edit(pkg/'SermonWorkspace.java',[
 ('String s=b.getText().toString();String low=Organizer.fold(s);','''String s=b.getText().toString();String low=Organizer.fold(s);
   if(low.contains("assistente integrado")||low.contains("dialogar")||low.contains("conversar com")||low.contains("visao teologica guiada"))continue;'''),
 ('host.setFocusableInTouchMode(true);host.requestFocus();','StudyFlow.attachEditor(a,host);\n  host.setFocusableInTouchMode(true);host.requestFocus();')
])
# Retain existing journal persistence and prayer entry points.
p=pkg/'Journal.java'
block(p,' void open(){',' void confirmLeave(',' void open(){new JournalUi(a,this).open();}\n')
s=p.read_text(encoding='utf-8')
i=s.index(' private void edit(long id,String kind,String title,String body,String date,String refs,String answered){')
s=s[:i]+''' private void edit(long id,String kind,String title,String body,String date,String refs,String answered){new JournalUi(a,this).edit(id,kind,title,body,date,refs,answered);}
}
'''
p.write_text(s,encoding='utf-8')
edit(pkg/'SermonView.java',[('TextView caption=a.text(state+(f.isEmpty()?"":" · "+f),13,a.NAVY);','TextView caption=a.text((state.equals("Finalizada")?"Pronta para pregar":state)+(f.isEmpty()?"":" · "+f),13,a.NAVY);')])
# Unify legacy study shortcuts that are still invoked from existing readers.
p=pkg/'StudyFive.java';s=p.read_text(encoding='utf-8')
i=s.index(' void askPassage(){');j=s.index('\n',i)
s=s[:i]+' void askPassage(){StudyFlow.begin(a);}'+s[j:]
p.write_text(s,encoding='utf-8')
p=pkg/'StudyNine.java';s=p.read_text(encoding='utf-8')
i=s.index(' void assistant(){');j=s.index('\n',i)
s=s[:i]+' void assistant(){StudyFlow.dialog(a,"",null);}'+s[j:]
p.write_text(s,encoding='utf-8')
# Keep the editor tool labels brief and hide redundant review/chat entry points.
p=pkg/'SermonWorkspace.java'
edit(p,[('"Assistentes e revisão"','"Revisar texto"')])
# Tests are staged, not run. Exercise actual storage/navigation without external services.
p=root/'app/src/androidTest/java/br/com/cadernobiblico/pro/LibrarySmoke.java'
edit(p,[
 ('"Editor toolbar uses spaced independent actions");','''"Editor toolbar uses spaced independent actions");
   check(ui(()->a.root.findViewWithTag("editor-reference-assist")!=null),"Inline reference assistance");
   check(StudyFlow.queryFrom("Estudar João 3:16",18).contains("3:16"),"Reference recognition while writing");
   check(StudyFlow.chapterCount(0)==50&&StudyFlow.chapterCount(18)==150,"Canonical chapter selection");'''),
 ('"Initial setup hidden after choice");','''"Initial setup hidden after choice");
   ui(()->{a.book=0;a.chapter=1;new MoreUi(a).study();StudyFlow.begin(a);return null;});waitForIdleSync();
   check(ui(()->a.screen.equals("studyPassagePick")&&a.root.findViewWithTag("study-pick-book")!=null&&a.root.findViewWithTag("study-pick-chapter")!=null),"Passage selection");
   ui(()->{a.root.findViewWithTag("study-open").performClick();return null;});waitForIdleSync();
   check(ui(()->a.screen.equals("studyPassageResult")&&a.root.findViewWithTag("study-result-text")!=null),"Actual Scripture in study");
   ui(()->{a.onBackPressed();return null;});waitForIdleSync();
   check(ui(()->a.screen.equals("studyPassagePick")),"Study back returns to selection");
   ui(()->{a.onBackPressed();return null;});waitForIdleSync();
   check(ui(()->a.screen.equals("moreStudy")),"Selection back returns to tools");
   ui(()->{a.journal.prayerFromVerse("João 3:16");return null;});waitForIdleSync();
   check(ui(()->a.root.findViewWithTag("journal-title")!=null&&a.root.findViewWithTag("journal-body")!=null&&a.root.findViewWithTag("journal-save")!=null),"Simplified diary editor");''')
])

print('19.0.17: estudo contextual, diário e navegação.')
