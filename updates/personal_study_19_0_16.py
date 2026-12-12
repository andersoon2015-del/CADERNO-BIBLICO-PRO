#!/usr/bin/env python3
"""Staged 19.0.16 revision. Apply after translation_catalog_19_0_15.py."""
from pathlib import Path
import sys,shutil
root=Path(sys.argv[1]);pkg=root/'app/src/main/java/br/com/cadernobiblico/pro'
def edit(path,changes):
    s=path.read_text(encoding='utf-8')
    for old,new in changes:
        if s.count(old)!=1:raise RuntimeError(f'{path.name}: expected one match: {old[:150]}')
        s=s.replace(old,new,1)
    path.write_text(s,encoding='utf-8')
def method(path,anchor,replacement):
    s=path.read_text(encoding='utf-8')
    start=s.index(anchor);end=s.index('\n',start)
    s=s[:start]+replacement+s[end:]
    path.write_text(s,encoding='utf-8')
shutil.copyfile(Path(__file__).with_name('PersonalBible.java'),pkg/'PersonalBible.java')
# Keep migration/activation code and credits for old downloads. No public catalog entry.
p=pkg/'TranslationCatalog.java';s=p.read_text(encoding='utf-8')
start=s.index(' static void show(');end=s.index(' static void preserveManual(',start)
s=s[:start]+''' static void show(MainActivity a,Runnable back){PersonalBible.show(a,back);}
'''+s[end:]
p.write_text(s,encoding='utf-8')
edit(p,[
 ('if(name.isEmpty()||isCatalog(name,credit))return;', '''if(name.isEmpty()||isCatalog(name,credit))return;
  try(Cursor c=d.rawQuery("SELECT DISTINCT pack FROM cbp_translation_pack WHERE pack LIKE 'personal.%'",null)){
   while(c.moveToNext()){String key=c.getString(0);if(name.equals(a.store.setting(key+".name",""))&&credit.equals(a.store.setting(key+".credit","")))return;}
  }''')
])
p=pkg/'MainActivity.java'
edit(p,[
 ('void readChapter(String focus){try{','void readChapter(String focus){PersonalBible.mainOnly(this);try{'),
 ('void home(){\n  base("home","");','void home(){\n  PersonalBible.mainOnly(this);base("home","");'),
 ('void compareChapter(String focus){','void compareChapter(String focus){PersonalBible.mainOnly(this);'),
 ('Uri u=data.getData();if(req==71)', 'Uri u=data.getData();if(req==72){PersonalBible.importPdf(this,u);return;}if(req==71)'),
 ('addButton("Traduções da Bíblia",()->TranslationCatalog.show(this,this::downloads));','addButton("Minhas Bíblias",()->PersonalBible.show(this,this::downloads));'),
 ('Exigir credencial do Android ao abrir o app','Bloquear aplicativo'),
 ('Permitir biometria forte (Android 11+)','Usar biometria'),
 ('Impedir capturas de tela e prévia de recentes','Proteger a tela'),
 ('Permitir downloads e abertura de fontes externas','Permitir acesso à internet'),
 ('label("Ao abrir ou voltar após o tempo escolhido, o aplicativo exige autenticação. A biometria forte com credencial alternativa requer Android 11 ou superior; em versões anteriores, usa PIN, padrão ou senha.");','label("Proteja o acesso com a senha ou biometria do aparelho.");'),
 ('label("Desativar esta opção impede novos downloads iniciados pelo app e links externos da central. Não controla outros aplicativos nem interrompe downloads em andamento; o seletor de arquivos do Android pode mostrar fontes em nuvem.");','label("Controla novos downloads e links externos do aplicativo.");')
])
# Preserve the existing privacy controls; shorten the copy without changing behavior.
# Replace the old list of version-numbered modules with selected practical entry points.
method(p,' void toolsMenu(){',''' void toolsMenu(){
  MoreUi ui=new MoreUi(this);ui.start("tools","Ferramentas de estudo","");
  LinearLayout study=ui.group("ESTUDAR");
  ui.item(study,"tools-passage","bible","Estudo por passagem","",five::askPassage);
  ui.item(study,"tools-panorama","studyLibrary","Panorama dos livros","",five::panorama);
  ui.item(study,"tools-topics","studyLibrary","Temas e personagens","",this::topics);
  ui.item(study,"tools-comments","studyLibrary","Comentários e dicionário","",this::studyLibrary);
  ui.item(study,"tools-words","contextSearch","Estudo de palavras","",this::wordStudies);
  ui.item(study,"tools-atlas","library","Atlas bíblico","",this::atlas);
  ui.item(study,"tools-search","contextSearch","Localizar referências","",five::citations);
  LinearLayout work=ui.group("ORGANIZAR");
  ui.item(work,"tools-projects","studyLibrary","Projetos de estudo","",eight::menu);
  ui.item(work,"tools-plans","plan","Planos de leitura","",advanced::plans);
  ui.item(work,"tools-maps","notes","Mapas mentais","",advanced::maps);
  ui.item(work,"tools-notes","verseNotes","Anotações","",this::verseNotes);
  ui.item(work,"tools-favorites","favorites","Favoritos e destaques","",this::favorites);
  ui.item(work,"tools-history","bible","Histórico","",this::history);
  LinearLayout more=ui.group("OUTROS RECURSOS");
  ui.item(more,"tools-assistant","studyLibrary","Assistente bíblico","",nine::assistant);
  ui.item(more,"tools-access","tools","Acessibilidade","",ten::menu);
  ui.item(more,"tools-recordings","notes","Gravações","",()->audio.open(0));
  ui.item(more,"tools-config","tools","Configurações","",this::privacySettings);
 }''')
# The helper above replaces a single original compact Java method with a multiline method.
p=pkg/'BibleReader.java'
edit(p,[('void versions(){TranslationCatalog.show(a,()->a.readChapter());}','void versions(){PersonalBible.show(a,()->a.readChapter());}')])
method(p,' void more(View anchor){',''' void more(View anchor){a.modern.menu(anchor,new String[]{"Aparência da leitura","Favoritos e destaques","Anotações","Estudo da passagem","Histórico","Créditos"},new Runnable[]{()->a.readingSettings(()->a.readChapter()),a::favorites,a::verseNotes,()->a.five.chapter(new References.Ref(book,chapter,0,0)),a::history,()->new AlertDialog.Builder(a).setTitle(version).setMessage(credit).setPositiveButton("Fechar",null).show()});}''')
# More: focus on use rather than internal project architecture.
p=pkg/'MoreUi.java'
edit(p,[
 ('row.setMinimumHeight(dp(64))','row.setMinimumHeight(dp(56))'),
 ('"Passagens, pesquisa e formação bíblica"','"Passagens e referências"'),
 ('"Consulte seu acervo local"','"Encontre referências"'),
 ('  item(g,"study-theology","studyLibrary","Formação teológica","Estudos e materiais organizados",a.six::menu);\n  item(g,"study-collection","library","Acervo bíblico ampliado","Guias e referências",a.eleven::menu);','''  item(g,"study-panorama","studyLibrary","Panorama dos livros","Contexto e temas",a.five::panorama);
  item(g,"study-guides","library","Guias e referências","Personagens, lugares e temas",a::guide);
  item(g,"study-more","tools","Outras ferramentas","",a::toolsMenu);'''),
 ('"Aparência e segurança","Tema, bloqueio e permissões"','"Privacidade e segurança","Bloqueio e permissões"'),
 ('"Preferências da Bíblia","Fonte e leitura"','"Aparência da Bíblia","Fonte e tema"'),
 ('"Bíblias e conteúdos","Traduções, instalação e downloads",a::downloads','"Minhas Bíblias","Importar arquivos pessoais",()->PersonalBible.show(a,a::privacySettings)'),
 ('"Gerenciar acervos","Importações e fontes"','"Importar conteúdos",""'),
 ('"Manutenção e diagnóstico","Verificar arquivos, falhas e compatibilidade"','"Manutenção",""'),
 ('"Ferramentas avançadas","Módulos adicionais de estudo"','"Ferramentas de estudo",""'),
 ('"Painel completo","Atalhos personalizados e recursos anteriores"','"Painel completo",""')
])
p=pkg/'StudyNine.java'
edit(p,[
 ('"Conversar com o acervo local"','"Pesquisar materiais de estudo"'),
 ('"Retomar conversa e memória local"','"Retomar conversa"'),
 ('"IA generativa experimental"','"Recursos experimentais"')
])
# Less technical copy. Do not hide copyright notices or warnings about generated material.
# Style the editor without changing its EditText objects, save watchers or existing handlers.
p=pkg/'SermonWorkspace.java'
edit(p,[
 ('a.heading("Editar pregação");host.addView(a.titleEdit,new LinearLayout.LayoutParams(-1,-2));','''boolean dark=a.privacy.getBoolean("dark",false);
  int paper=dark?0xff181a1b:0xfff7f7f3,ink=dark?0xfff1f1ef:0xff20262a,card=dark?0xff242728:0xffffffff;
  a.root.setBackgroundColor(paper);
  a.heading("Editar pregação");
  a.titleEdit.setTextSize(23);a.titleEdit.setTypeface(null,Typeface.BOLD);a.titleEdit.setTextColor(ink);
  a.titleEdit.setBackground(a.bg(card));a.titleEdit.setPadding(a.dp(12),a.dp(10),a.dp(12),a.dp(10));
  host.addView(a.titleEdit,new LinearLayout.LayoutParams(-1,-2));'''),
 ('  host.addView(a.bodyEdit,new LinearLayout.LayoutParams(-1,-2));host.addView(a.outlineEdit,new LinearLayout.LayoutParams(-1,-2));','''  for(EditText field:new EditText[]{a.bodyEdit,a.outlineEdit}){
   field.setTextColor(ink);field.setTextSize(18);field.setTypeface(Typeface.SERIF);field.setLineSpacing(a.dp(5),1.12f);
   field.setBackground(a.bg(card));field.setPadding(a.dp(16),a.dp(16),a.dp(16),a.dp(20));
   field.setGravity(Gravity.TOP|Gravity.START);field.setMinHeight(a.dp(240));field.setHorizontallyScrolling(false);
   host.addView(field,new LinearLayout.LayoutParams(-1,-2));
  }'''),
 ('action.addView(arrange,new LinearLayout.LayoutParams(0,a.dp(44),1));action.addView(more,new LinearLayout.LayoutParams(0,a.dp(44),1));host.addView(action);','''action.addView(arrange,new LinearLayout.LayoutParams(0,a.dp(48),1));action.addView(more,new LinearLayout.LayoutParams(0,a.dp(48),1));host.addView(action,2);
  TextView hint=a.text("Edite o texto ou organize o esboço.",13,ink);hint.setAlpha(.72f);hint.setPadding(a.dp(4),a.dp(8),a.dp(4),a.dp(8));host.addView(hint,4);''')
])
# Pulpit menu: one typography dialog and a true outline index, no synthetic topics.
p=pkg/'SermonView.java';s=p.read_text(encoding='utf-8')
start=s.index('  more.setOnClickListener(v->a.modern.menu(more,new String[]{"Aumentar letra"')
end=s.index('\n }\n}',start)
s=s[:start]+'''  more.setOnClickListener(v->a.modern.menu(more,new String[]{"Tamanho da letra",dark[0]?"Modo claro":"Modo escuro","Ir para um tópico","Ir para o começo",running[0]?"Pausar cronômetro":"Cronômetro","Ocultar cronômetro","Voltar"},new Runnable[]{
   ()->new AlertDialog.Builder(a).setTitle("Tamanho da letra").setItems(new String[]{"Diminuir","Aumentar"},(d,i)->a.pulpitFont(reading,i==0?-2:2)).setNegativeButton("Fechar",null).show(),
   ()->{dark[0]=!dark[0];a.privacy.edit().putBoolean("pulpit.dark",dark[0]).apply();theme.run();},
   ()->{ArrayList<String> labels=new ArrayList<>();ArrayList<Integer> positions=new ArrayList<>();int offset=0;
    for(String line:text.split("\\\\n",-1)){if(!line.trim().isEmpty()&&Organizer.layoutHeading(line.trim())){labels.add(line.trim());positions.add(offset);}offset+=line.length()+1;}
    if(labels.isEmpty()){a.toast("Nenhum título de tópico identificado.");return;}
    new AlertDialog.Builder(a).setTitle("Tópicos").setItems(labels.toArray(new String[0]),(d,i)->{if(reading.getLayout()!=null){int row=reading.getLayout().getLineForOffset(positions.get(i));scroll.smoothScrollTo(0,body.getTop()+reading.getTop()+reading.getLayout().getLineTop(row));}}).setNegativeButton("Fechar",null).show();
   },
   ()->scroll.smoothScrollTo(0,0),
   ()->{timer.setVisibility(View.VISIBLE);if(running[0])stop.run();else{timer.setBase(SystemClock.elapsedRealtime()-elapsed[0]);timer.start();running[0]=true;a.pausePulpit=stop;}},
   ()->{stop.run();elapsed[0]=0;timer.setVisibility(View.GONE);},
   ()->{if(fromPreview)SermonWorkspace.preview(a,id);else a.editor(id,title,original,outline);}
  }));'''+s[end:]
p.write_text(s,encoding='utf-8')
edit(pkg/'LibrarySafety.java',[('Caderno Bíblico Pro 19.0.15','Caderno Bíblico Pro 19.0.16')])
edit(root/'app/build.gradle',[("versionCode 60; versionName '19.0.15'","versionCode 61; versionName '19.0.16'")])
edit(root/'tests/seventeen_candidate.py',[( "c.version(build)=='19.0.15'","c.version(build)=='19.0.16'")])
# Add focused tests for the personal import, without downloading external material.
p=root/'app/src/androidTest/java/br/com/cadernobiblico/pro/LibrarySmoke.java'
edit(p,[
 ('"Translation catalog accessible");','''"Translation catalog accessible");
   check(ui(()->a.root.findViewWithTag("personal-primary")!=null&&a.root.findViewWithTag("personal-pdf")!=null&&a.root.findViewWithTag("personal-usfx")!=null),"Only primary Bible and personal import shown");
   PersonalBible.Parser parser=new PersonalBible.Parser();
   parser.page("Gênesis\\\\nCapítulo 1\\\\n1 Texto de teste A\\\\n2 Texto de teste B");
   check(parser.rows.size()==2,"Explicit book, chapter and verse numbers recognized");
   parser.page("Gênesis 1:1 Outro texto de teste");
   check(parser.rows.size()==1&&parser.conflicts.size()==1,"Conflicting reference rejected rather than merged");
   PersonalBible.Parser wrapped=new PersonalBible.Parser();wrapped.page("Gênesis 1:3 Linha incompleta\\\\ncontinuação sem referência");
   check(wrapped.rows.isEmpty(),"Ambiguous wrapped text rejected");''')
])
print('19.0.16: Bíblia principal e importação pessoal; estudo, privacidade, editor e púlpito simplificados.')
