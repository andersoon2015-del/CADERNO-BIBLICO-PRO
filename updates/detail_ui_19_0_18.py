#!/usr/bin/env python3
"""Apply after reading_workspace_19_0_17.py. Keep existing storage and actions."""
from pathlib import Path
import re,sys,shutil
root=Path(sys.argv[1]);pkg=root/'app/src/main/java/br/com/cadernobiblico/pro';res=root/'app/src/main/res/drawable'
def edit(p,changes):
    s=p.read_text(encoding='utf-8')
    for old,new in changes:
        if s.count(old)!=1:raise RuntimeError(f'{p.name}: expected one match: {old[:130]}')
        s=s.replace(old,new,1)
    p.write_text(s,encoding='utf-8')
def method(p,signature,replacement):
    s=p.read_text(encoding='utf-8');start=s.index(signature);opening=s.index('{',start);depth=0
    tokens=re.compile(r'"(?:\\.|[^"\\])*"|\'(?:\\.|[^\'\\])*\'|//[^\n]*|/\*[\s\S]*?\*/|[{}]')
    for m in tokens.finditer(s,opening):
        if m.group()=='{':depth+=1
        elif m.group()=='}':
            depth-=1
            if depth==0:
                p.write_text(s[:start]+replacement+s[m.end():],encoding='utf-8');return
    raise RuntimeError('Unbalanced method '+signature)
shutil.copyfile(Path(__file__).with_name('DetailUi.java'),pkg/'DetailUi.java')
(res/'audio_stop.xml').write_text('<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="24dp" android:height="24dp" android:viewportWidth="24" android:viewportHeight="24"><path android:fillColor="#203743" android:pathData="M6,6 H18 V18 H6 Z"/></vector>',encoding='utf-8')
p=pkg/'MainActivity.java'
method(p,'void studyLibrary(){','void studyLibrary(){DetailUi.library(this);}')
method(p,'void wordStudies(){','void wordStudies(){DetailUi.words(this);}')
method(p,'void atlas(){','void atlas(){DetailUi.atlas(this);}')
method(pkg/'StudySeven.java','void panel(){','void panel(){DetailUi.ministry(this,a);}')
method(pkg/'StudyNine.java','void maintenance(){','void maintenance(){DetailUi.maintenance(this,a);}')
# Preserve access to the original diagnostics and ministry data; return to the correct section.
p=pkg/'MainActivity.java'
edit(p,[('if("planReading".equals(screen))','''if("sevenPanel".equals(screen)){new MoreUi(this).ministry();return;}
 if(java.util.Arrays.asList("nineFiles","sevenDiagnostics","thirteenHealth","twelveCompat").contains(screen)){nine.maintenance();return;}
 if("planReading".equals(screen))''')])
# Short about page. Full history, publication plans, credits and permissions remain expandable.
p=pkg/'ProjectSupportScreen.java'
edit(p,[
 ('a.base("about", "Versão " + version + " • Gratuito e offline");','a.base("about", "");\n        a.heading("Sobre o aplicativo");'),
 ('"Uma ferramenta. Um propósito.", 25','"Caderno Bíblico Pro", 23'),
 ('hero.addView(a.text("Estudar, ensinar e compartilhar a Palavra.", 15, Color.WHITE));','hero.addView(a.text("Versão " + version + " · Gratuito e offline", 13, Color.WHITE));'),
 ('''        a.heading("Nossa história");
        a.label(ProjectSupport.PURPOSE);
        a.section("NOSSO PROPÓSITO");
        a.label(ProjectSupport.MISSION);
        a.section("PUBLICAÇÃO E ATUALIZAÇÕES");
        a.label(ProjectSupport.PUBLICATION);
        a.section("BIBLIOTECA EM CONSTANTE EXPANSÃO");
        a.label(ProjectSupport.COLLECTION);
        a.section("IDEALIZADOR E DESENVOLVEDOR");
        a.label(ProjectSupport.DEVELOPER);''','''        DetailUi ui=new DetailUi(a);
        ui.caption(a.content,"Leitura bíblica, estudos e preparação de mensagens, em um só lugar.");
        LinearLayout details=ui.group(a.content,"Projeto");
        ui.row(details,"info","Desenvolvedor",ProjectSupport.DEVELOPER,null);
        ui.row(details,"info","Nossa história","",()->new AlertDialog.Builder(a).setTitle("Nossa história").setMessage(ProjectSupport.PURPOSE+"\\n\\n"+ProjectSupport.MISSION).setPositiveButton("Fechar",null).show());
        ui.row(details,"download","Publicação e atualizações","Em fase de testes",()->new AlertDialog.Builder(a).setTitle("Publicação e atualizações").setMessage(ProjectSupport.PUBLICATION).setPositiveButton("Fechar",null).show());
        ui.row(details,"library","Biblioteca e licenças","",()->new AlertDialog.Builder(a).setTitle("Biblioteca e licenças").setMessage(ProjectSupport.COLLECTION).setPositiveButton("Fechar",null).show());'''),
 ('a.section("APOIE ESTE PROJETO");\n        a.label(ProjectSupport.INVITATION);\n        a.label(ProjectSupport.FREE);','a.section("Apoio voluntário");\n        ui.caption(a.content,ProjectSupport.FREE);\n        LinearLayout support=ui.group(a.content,"");\n        ui.row(support,"info","Como apoiar","",()->new AlertDialog.Builder(a).setTitle("Apoie este projeto").setMessage(ProjectSupport.INVITATION).setPositiveButton("Fechar",null).show());'),
 ('a.section("OUTRAS FORMAS DE APOIAR");\n        a.label("Compartilhe o propósito do projeto, sugira melhorias e ajude a identificar problemas. Obrigado por fazer parte desta caminhada!");\n        a.addButton("Compartilhar o propósito", () -> {','LinearLayout shareGroup=ui.group(a.content,"Compartilhar");\n        ui.row(shareGroup,"info","Compartilhar o projeto","", () -> {')
])
# Recorder: retain explicit permission, lifecycle, storage, and validation. Only one active control is shown.
p=pkg/'AudioNotes.java'
edit(p,[
 ('private boolean refresh;private boolean attached;','private boolean refresh;private boolean attached;private String origin="notes";'),
 ('a.base("audio","Áudio local • microfone apenas nesta tela");note=noteId;','if(!"audio".equals(a.screen))origin=a.screen;a.base("audio","");note=noteId;'),
 ('a.heading("Gravações de pregações");','a.heading("Gravações");DetailUi ui=new DetailUi(a);'),
 ('if(note>0){a.label("Pregação vinculada: "+defaultTitle);a.addButton("Voltar à pregação",this::back);}else a.label("Todas as gravações, inclusive as vinculadas a uma pregação.");','if(note>0)ui.caption(a.content,"Pregação: "+defaultTitle);'),
 ('a.label("Grave somente com autorização das pessoas envolvidas. Ao sair desta tela ou bloquear o celular, o áudio válido é salvo e a gravação termina. Limite: 2 horas ou 100 MB por arquivo.");','''LinearLayout help=ui.group(a.content,"");ui.row(help,"info","Sobre a gravação","Áudio salvo no aparelho",()->new AlertDialog.Builder(a).setTitle("Antes de gravar").setMessage("Grave somente com autorização das pessoas envolvidas. Ao sair desta tela ou bloquear o celular, a gravação termina e o áudio válido é salvo. Limite: 2 horas ou 100 MB por arquivo.").setPositiveButton("Entendi",null).show());
  ui.caption(a.content,"Grave com autorização. A gravação termina ao sair ou bloquear a tela.");'''),
 ('input=a.edit("Título da nova gravação",defaultTitle,false);status=a.text("Pronto para gravar",16,a.NAVY);a.content.addView(status);start=a.button("Iniciar gravação",this::requestStart);stop=a.button("Parar e salvar",()->{finish(true);open(note);});stop.setEnabled(false);a.content.addView(start,a.cardParams());a.content.addView(stop,a.cardParams());','''LinearLayout recording=ui.group(a.content,"Nova gravação");input=ui.search("Título da gravação");input.setText(defaultTitle);recording.addView(input);status=ui.text("Pronto para gravar",14,ui.muted,true);status.setGravity(Gravity.CENTER);status.setPadding(0,a.dp(14),0,a.dp(8));recording.addView(status);
  start=a.button("Gravar",this::requestStart);stop=a.button("Parar e salvar",()->{finish(true);open(note);});DetailUi.audioButton(a,start,false);DetailUi.audioButton(a,stop,true);start.setTag("audio-start");stop.setTag("audio-stop");stop.setEnabled(false);stop.setVisibility(View.GONE);
  LinearLayout.LayoutParams startParams=new LinearLayout.LayoutParams(-1,a.dp(54));startParams.bottomMargin=a.dp(12);recording.addView(start,startParams);LinearLayout.LayoutParams stopParams=new LinearLayout.LayoutParams(-1,a.dp(54));stopParams.bottomMargin=a.dp(12);recording.addView(stop,stopParams);'''),
 ('a.label(t+" • "+AudioTools.duration(d)+"\\n"+new java.text.SimpleDateFormat("dd/MM/yyyy HH:mm",Locale.getDefault()).format(new Date(date))+(linked.isEmpty()?"":" • "+linked));a.addButton("Ouvir / pausar",()->play(path));a.addButton("Renomear ou excluir",()->options(id,t,path));','''LinearLayout item=ui.group(a.content,"");ui.row(item,"recording",t,AudioTools.duration(d)+" · "+new java.text.SimpleDateFormat("dd/MM/yyyy HH:mm",Locale.getDefault()).format(new Date(date))+(linked.isEmpty()?"":"\\n"+linked),()->play(path));
    ui.row(item,"tools","Opções","Renomear ou excluir",()->options(id,t,path));'''),
 ('void back(){long n=note;leave();if(n>0)a.openSermon(n);else a.notes();}','void back(){long n=note;leave();if(n>0)a.openSermon(n);else if("moreMinistry".equals(origin))new MoreUi(a).ministry();else if("nineFiles".equals(origin))a.nine.inventory();else a.notes();}'),
 ('start.setEnabled(false);stop.setEnabled(true);input.setEnabled(false);tick.run();','start.setEnabled(false);stop.setEnabled(true);if(!attached){start.setVisibility(View.GONE);stop.setVisibility(View.VISIBLE);}input.setEnabled(false);tick.run();'),
 ('if(start!=null)start.setEnabled(true);if(stop!=null)stop.setEnabled(false);','if(start!=null){start.setEnabled(true);start.setVisibility(View.VISIBLE);}if(stop!=null){stop.setEnabled(false);if(!attached)stop.setVisibility(View.GONE);}')
])
# Maintain map geometry rather than stretching it to the screen aspect ratio.
edit(pkg/'AtlasView.java',[('c.save();c.scale(w/360f,h/430f);','c.save();float scale=Math.min(w/360f,h/430f);c.translate((w-360f*scale)/2f,(h-430f*scale)/2f);c.scale(scale,scale);')])
edit(pkg/'LibrarySafety.java',[('Caderno Bíblico Pro 19.0.17','Caderno Bíblico Pro 19.0.18')])
edit(root/'app/build.gradle',[("versionCode 62; versionName '19.0.17'","versionCode 63; versionName '19.0.18'")])
edit(root/'tests/seventeen_candidate.py',[("c.version(build)=='19.0.17'","c.version(build)=='19.0.18'")])
print('19.0.18: sobre, gravações, ministério, manutenção, biblioteca de estudos, palavras e atlas refinados.')

# Keep previous regression tests, adding smoke coverage for the redesigned entry screens.
p=root/'app/src/androidTest/java/br/com/cadernobiblico/pro/LibrarySmoke.java'
edit(p,[('"Plan returns to originating menu");','''"Plan returns to originating menu");
   ui(()->{a.studyLibrary();return null;});waitForIdleSync();
   check(ui(()->a.root.findViewWithTag("study-library-query")!=null&&a.root.findViewWithTag("study-library-results")!=null),"Compact study library");
   ui(()->{a.wordStudies();return null;});waitForIdleSync();
   check(ui(()->a.root.findViewWithTag("word-query")!=null&&a.root.findViewWithTag("word-results")!=null),"Compact word lookup");
   ui(()->{a.atlas();return null;});waitForIdleSync();
   check(ui(()->a.root.findViewWithTag("atlas-schematic")!=null),"Atlas retains labelled schematic");
   ui(()->{new MoreUi(a).ministry();a.audio.open(0);return null;});waitForIdleSync();
   check(ui(()->a.root.findViewWithTag("audio-start").isEnabled()&&a.root.findViewWithTag("audio-stop").getVisibility()==android.view.View.GONE),"Recorder presents only the applicable action");
   ui(()->{a.onBackPressed();return null;});waitForIdleSync();
   check(ui(()->a.screen.equals("moreMinistry")),"Recorder returns to ministry");
   ui(()->{a.seven.panel();return null;});waitForIdleSync();
   check(ui(()->a.screen.equals("sevenPanel")),"Ministry summary opens");
   ui(()->{a.nine.maintenance();return null;});waitForIdleSync();
   check(ui(()->a.screen.equals("nineMaintenance")),"Maintenance opens");
   ui(()->{a.about();return null;});waitForIdleSync();
   check(ui(()->a.screen.equals("about")),"About opens with project credits");
   ui(()->{new MoreUi(a).plans();return null;});waitForIdleSync();''')])
