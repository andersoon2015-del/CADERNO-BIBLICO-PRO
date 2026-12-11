#!/usr/bin/env python3
"""Apply the UI revision to the verified, original 18.1.0 ZIP."""
from pathlib import Path
import sys
root=Path(sys.argv[1])
pkg=root/'app/src/main/java/br/com/cadernobiblico/pro'
def edit(path,changes):
    s=path.read_text(encoding='utf-8')
    for old,new in changes:
        if s.count(old)!=1: raise RuntimeError(f'{path.name}: expected unique match: {old[:100]}')
        s=s.replace(old,new,1)
    path.write_text(s,encoding='utf-8')
home=''' void home(){
  base("home","Seu espaço de estudo • gratuito e offline");
  if(!bundledAttempted&&!locked&&!busy&&eleven.hasAsset()&&store.count()==0){bundledAttempted=true;eleven.installBundled();}
  boolean installed=store.count()>0;
  LinearLayout hero=panel(BUTTON);
  TextView title=text("Estude. Anote. Pregue.",24,Color.WHITE);title.setTypeface(null,1);hero.addView(title);
  hero.addView(text(installed?"Sua Bíblia está disponível offline.":"Sua jornada de estudo começa pela Bíblia.",15,Color.WHITE));
  Button primary=button(installed?"Abrir Bíblia":"Instalar Bíblia gratuita",()->{if(installed)bibleMenu();else bibleInstallOptions();});
  primary.setBackground(bg(Color.WHITE));primary.setTextColor(INK);hero.addView(primary);content.addView(hero,cardParams());
  section("ACESSO RÁPIDO");
  String[] ids={"notes","library","contextSearch","studyLibrary"};
  String[] titles={"Minhas pregações","Minha biblioteca","Pesquisar","Assistente bíblico"};
  for(int i=0;i<4;i+=2){LinearLayout row=new LinearLayout(this);row.setBaselineAligned(false);for(int j=i;j<i+2;j++){final int k=j;LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-1,1);lp.setMargins(dp(3),dp(3),dp(3),dp(3));row.addView(tile(ids[k],titles[k],()->{if(k==3)nine.assistant();else go(ids[k]);}),lp);}content.addView(row,new LinearLayout.LayoutParams(-1,-2));}
  section("CONTINUAR");
  if(installed)try(Cursor c=store.getReadableDatabase().rawQuery("SELECT h.book,h.chapter FROM history h WHERE EXISTS(SELECT 1 FROM verses v WHERE v.book=h.book AND v.chapter=h.chapter) ORDER BY h.updated DESC,h.rowid DESC LIMIT 1",null)){if(c.moveToFirst()){int b=c.getInt(0),ch=c.getInt(1);if(b>=0&&b<Bible.NAMES.length&&ch>0)dashboardLink("bible",Bible.NAMES[b]+" "+ch+" • última leitura",()->{book=b;chapter=ch;readChapter();});}}
  try(Cursor c=store.getReadableDatabase().rawQuery("SELECT id,title FROM notes WHERE "+Store.ACTIVE+" ORDER BY updated DESC,id DESC LIMIT 1",null)){if(c.moveToFirst()){long id=c.getLong(0);String name=c.getString(1);dashboardLink("notes",name.trim().isEmpty()?"Retomar última pregação":name,()->openSermon(id));}}
  dashboardLink("notes","+ Nova pregação",()->editor(0,"","",""));
  LinearLayout group=beginGroup("Mais opções e personalização",false);
  dashboardLink("plan","Plano de leitura",()->readingPlan());
  dashboardLink("studyLibrary","Projetos e estudos",()->eight.menu());
  dashboardLink("home","Painel completo e atalhos personalizados",()->homeDetailed());
  dashboardLink("tools","Configurações",()->privacySettings());
  dashboardLink("tools","Sobre e apoie este projeto",()->about());
  endGroup(group);
 }
 void bibleInstallOptions(){
  if(busy){toast("Aguarde a instalação atual.");return;}
  String[] options=eleven.hasAsset()?new String[]{"Instalar Bíblia incluída no aplicativo","Baixar Bíblia Livre pela internet","Importar arquivo USFX ZIP","Abrir página oficial de download"}:new String[]{"Baixar Bíblia Livre pela internet","Importar arquivo USFX ZIP","Abrir página oficial de download"};
  boolean asset=eleven.hasAsset();
  new AlertDialog.Builder(this).setTitle("Bíblia Livre • instalação gratuita").setItems(options,(d,i)->{if(asset&&i==0){eleven.installBundled();return;}int choice=i-(asset?1:0);if(choice==0)downloadBible();else if(choice==1)pick(13,"*/*");else externalSource("https://ebible.org/details.php?id=porbr2018");}).setNegativeButton("Cancelar",null).show();
 }
 void homeDetailed(){base("homeDetailed","Painel completo e atalhos personalizados");'''
edit(pkg/'MainActivity.java',[
 (' void home(){base("home","Seu espaço de estudo • offline primeiro");',home),
 ('if(store.count()==0){label("Instale o pacote gratuito uma vez usando sua internet.");addButton("Guia bíblico: personagens, épocas e lugares",()->guide());addButton("Estudo de palavras — Strong inicial",()->wordStudies());addButton("Atlas bíblico esquemático",()->atlas());addButton("Preparação de pregações",()->preparation());addButton("Central de conteúdo",()->downloads());return;}', '''if(store.count()==0){LinearLayout card=panel(surface());card.addView(text("Sua Bíblia ainda não está instalada",20,NAVY));card.addView(text("Instale gratuitamente uma vez. Depois, leia sem internet.",15,NAVY));card.addView(button("Instalar Bíblia",()->bibleInstallOptions()));content.addView(card,cardParams());dashboardLink("downloads","Central de traduções e arquivos",()->downloads());LinearLayout group=beginGroup("Estudar enquanto a Bíblia não está instalada",false);dashboardLink("studyLibrary","Guia bíblico",()->guide());dashboardLink("studyLibrary","Estudo de palavras — Strong inicial",()->wordStudies());dashboardLink("studyLibrary","Atlas bíblico esquemático",()->atlas());dashboardLink("notes","Preparação de pregações",()->preparation());endGroup(group);return;}'''),
 ('addButton("Buscar palavra ou frase",()->search());addButton("Favoritos e destaques",()->favorites());addButton("Minhas anotações bíblicas",()->verseNotes());addButton("Histórico de leitura",()->history());addButton("Gerenciar segunda tradução",()->alternateSetup());addButton("Preferências de leitura",()->readingSettings(()->bibleMenu()));label(Bible.CREDIT);}', '''dashboardLink("search","Buscar palavra ou frase",()->search());LinearLayout group=beginGroup("Favoritos, anotações e preferências",false);dashboardLink("favorites","Favoritos e destaques",()->favorites());dashboardLink("verseNotes","Minhas anotações bíblicas",()->verseNotes());dashboardLink("bible","Histórico de leitura",()->history());dashboardLink("downloads","Gerenciar segunda tradução",()->alternateSetup());dashboardLink("tools","Preferências de leitura",()->readingSettings(()->bibleMenu()));label(Bible.CREDIT);endGroup(group);}'''),
 ('heading(Bible.NAMES[book]+" "+chapter);addButton("Consultar outra referência",()->ten.reference());', '''heading(Bible.NAMES[book]+" "+chapter);LinearLayout quick=new LinearLayout(this);quick.addView(button("Livro / capítulo",()->bibleMenu()),new LinearLayout.LayoutParams(0,-2,1));quick.addView(button("Ajustar leitura",()->readingSettings(()->readChapter(focus))),new LinearLayout.LayoutParams(0,-2,1));content.addView(quick);LinearLayout studyActions=beginGroup("Ferramentas deste capítulo",false);addButton("Consultar outra referência",()->ten.reference());'''),
 ('addButton("Escolher livro / capítulo",()->bibleMenu());addButton("Centro de estudo deste capítulo"', 'addButton("Centro de estudo deste capítulo"'),
 ('addButton("Preferências de leitura",()->readingSettings(()->readChapter(focus)));LinearLayout nav=', 'endGroup(studyActions);LinearLayout nav='),
 ('heading("Minhas pregações");addButton("Gravações de áudio",()->audio.open(0));addButton("Recuperar última edição",()->ten.recover());addButton("+ Nova pregação",()->editor(0,"","",""));', '''heading("Minhas pregações");addButton("+ Nova pregação",()->editor(0,"","",""));LinearLayout actions=beginGroup("Importação, modelos e histórico",false);addButton("Gravações de áudio",()->audio.open(0));addButton("Recuperar última edição",()->ten.recover());'''),
 ('addButton("Lixeira",()->sermonTrash());EditText q=edit("Pesquisar título, texto, pasta ou etiqueta"', 'addButton("Lixeira",()->sermonTrash());endGroup(actions);EditText q=edit("Pesquisar título, texto, pasta ou etiqueta"'),
 ('heading("Biblioteca teológica");addButton("+ Importar PDF, EPUB ou TXT",()->pick(12,"*/*"));', '''heading("Minha biblioteca");addButton("+ Importar livro pessoal",()->pick(12,"*/*"));dashboardLink("studyLibrary","Acervo gratuito e fontes oficiais",()->resourceCatalog());'''),
 ('addButton("Catálogo de fontes gratuitas",()->resourceCatalog());endGroup(libraryParent);','endGroup(libraryParent);'),
 ('heading("Central de conteúdo");addButton("Central de acervos e estado da instalação"', '''heading("Bíblias e conteúdos");if(store.count()==0){label("Bíblia não instalada");addButton("Instalar Bíblia gratuita",()->bibleInstallOptions());}else{dashboardLink("bible","Bíblia instalada • abrir leitura",()->bibleMenu());}LinearLayout advancedContent=beginGroup("Importações e gerenciamento de acervos",false);addButton("Central de acervos e estado da instalação"'''),
 ('addButton("Gerenciar segunda tradução",()->alternateSetup());}\n void downloadBible()', 'addButton("Gerenciar segunda tradução",()->alternateSetup());endGroup(advancedContent);}\n void downloadBible()'),
 ])
edit(pkg/'StudyNine.java',[
 ('a.heading("Central de ferramentas");a.dashboardLink("contextSearch","Pesquisar fontes bíblicas",()->a.twelve.search(""));a.dashboardLink("studyLibrary","Assistente bíblico",this::assistant);a.dashboardLink("studyLibrary","Continuar estudos",a.thirteen::ongoing);LinearLayout parent=a.beginGroup("Estudar a Palavra",true);',
  'a.heading("Mais");a.dashboardLink("downloads","Bíblias e conteúdos",a::downloads);a.dashboardLink("tools","Configurações e privacidade",a::privacySettings);a.dashboardLink("studyLibrary","Continuar estudos",a.thirteen::ongoing);LinearLayout parent=a.beginGroup("Estudar a Palavra",false);a.dashboardLink("contextSearch","Pesquisar fontes bíblicas",()->a.twelve.search(""));a.dashboardLink("studyLibrary","Assistente bíblico",this::assistant);'),
 ('a.addButton("Todos os módulos e ferramentas anteriores",a::toolsMenu);a.addButton("Sobre e apoie este projeto",a::about);','a.dashboardLink("tools","Todas as ferramentas avançadas",a::toolsMenu);a.dashboardLink("tools","Sobre e apoie este projeto",a::about);'),
 ('a.addButton("Conversar com o acervo local",()->a.seven.chat(new ArrayList<>(),""));a.addButton("Retomar conversa e memória local",a.thirteen::memory);a.addButton("Pesquisa ampliada com fontes",()->a.twelve.search(""));a.addButton("Esboço por passagem",a.thirteen::outline);','a.addButton("Conversar com o acervo local",()->a.seven.chat(new ArrayList<>(),""));a.dashboardLink("contextSearch","Pesquisa ampliada com fontes",()->a.twelve.search(""));LinearLayout group=a.beginGroup("Ferramentas de estudo e preparação",false);a.addButton("Retomar conversa e memória local",a.thirteen::memory);a.addButton("Esboço por passagem",a.thirteen::outline);'),
 ('a.addButton("Modelo generativo experimental",()->a.localAi(""));a.addButton("Gerenciar modelos",a.seven::models);}', 'a.endGroup(group);group=a.beginGroup("IA generativa experimental",false);a.addButton("Modelo generativo experimental",()->a.localAi(""));a.addButton("Gerenciar modelos",a.seven::models);a.endGroup(group);}')
 ])
edit(root/'app/build.gradle',[("versionCode 43; versionName '18.1.0'","versionCode 44; versionName '18.2.0'")])
edit(root/'tests/seventeen_candidate.py',[("c.version(build)=='18.1.0'","c.version(build)=='18.2.0'")])
(root/'gradle.properties').write_text("android.useAndroidX=true\n",encoding='utf-8')
print('Interface 18.2.0 aplicada; todos os pontos de integração conferidos.')
