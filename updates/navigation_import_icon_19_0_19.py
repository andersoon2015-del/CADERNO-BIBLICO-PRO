#!/usr/bin/env python3
"""19.0.19: local records, back navigation, credits, PDF capacity and launcher."""
from pathlib import Path
import re,sys
root=Path(sys.argv[1])
pkg=root/'app/src/main/java/br/com/cadernobiblico/pro'
res=root/'app/src/main/res'
def edit(p,changes):
    s=p.read_text(encoding='utf-8')
    for old,new in changes:
        if s.count(old)!=1: raise RuntimeError(f'{p.name}: expected one match: {old[:120]}')
        s=s.replace(old,new,1)
    p.write_text(s,encoding='utf-8')
def method(p,signature,replacement):
    s=p.read_text(encoding='utf-8');start=s.index(signature);opening=s.index('{',start);depth=0
    for m in re.finditer(r'"(?:\\.|[^"\\])*"|\'(?:\\.|[^\'\\])*\'|//[^\n]*|/\*[\s\S]*?\*/|[{}]',s[opening:]):
        if m.group()=='{':depth+=1
        elif m.group()=='}':
            depth-=1
            if depth==0:
                p.write_text(s[:start]+replacement+s[opening+m.end():],encoding='utf-8');return
    raise RuntimeError('Unbalanced method '+signature)
# Central back dispatch runs before legacy fallback to home.
p=pkg/'MainActivity.java'
edit(p,[('if("sevenPanel".equals(screen))','''if("aboutCredits".equals(screen)){about();return;}
 if("about".equals(screen)){if("privacy".equals(aboutOrigin))privacySettings();else nine.menu();return;}
 if("translationCatalog".equals(screen)&&personalBibleBack!=null){personalBibleBack.run();return;}
 if("plusEdit".equals(screen)||"plusRecords".equals(screen)){plus.backRecords();return;}
 if("sixEdit".equals(screen)||"sixRecord".equals(screen)||"sixRecords".equals(screen)){six.backRecords();return;}
 if("fiveBooks".equals(screen)){five.backPanorama();return;}
 if("sevenPanel".equals(screen))'''),
 ('void about(){ProjectSupportScreen.show(this);}','''String aboutOrigin="";
 Runnable personalBibleBack;
 void about(){if(!"about".equals(screen)&&!"aboutCredits".equals(screen))aboutOrigin=screen;ProjectSupportScreen.show(this);}''')])
# Credits remain complete and accessible, but never expand inline.
edit(pkg/'ProjectSupportScreen.java',[
 ('''LinearLayout parent = a.beginGroup("Informações técnicas, créditos e fontes", false);
        a.technicalAbout();
        a.endGroup(parent);''','''LinearLayout credits=ui.group(a.content,"");
        ui.row(credits,"info","Créditos e licenças","Fontes e informações técnicas",()->{
            a.base("aboutCredits","");
            a.heading("Créditos e licenças");
            a.technicalAbout();
        });''')])
# Use the same return callback after importing and for the toolbar arrow.
p=pkg/'PersonalBible.java'
edit(p,[
 ('  if(a.busy)return;\n  mainOnly(a);','  if(a.busy)return;\n  a.personalBibleBack=back;\n  mainOnly(a);'),
 ('  a.addButton("Voltar",back);',''),
 ('a.label("Use apenas arquivos que você tem autorização para utilizar. Nenhum PDF é enviado a um servidor. A conversão depende da estrutura do arquivo.");','new DetailUi(a).caption(a.content,"Importação local de arquivos autorizados. A identificação dos versículos depende da estrutura do PDF.");'),
 ('if(size>80L*1024*1024)throw new IOException("PDF acima de 80 MB");','if(size>160L*1024*1024)throw new IOException("PDF acima de 160 MB. Utilize um arquivo menor ou USFX ZIP.");'),
 ('PDDocument.load(temp)','PDDocument.load(temp,com.tom_roush.pdfbox.io.MemoryUsageSetting.setupTempFileOnly())'),
 ('if(pages>2000)throw new IOException("Limite de 2.000 páginas.");','if(pages>6000)throw new IOException("PDF acima de 6.000 páginas. Utilize um arquivo menor ou USFX ZIP.");'),
 ('dialog.setMessage("Identificando referências no PDF…");','dialog.setMessage("Preparando PDF…");dialog.setProgressStyle(ProgressDialog.STYLE_HORIZONTAL);dialog.setIndeterminate(false);'),
 ('long chars=0;','long chars=0;final int totalPages=pages;a.runOnUiThread(()->{dialog.setMax(totalPages);dialog.setMessage("Analisando páginas");});'),
 ('chars+=text.length();if(chars>16L*1024*1024)','chars+=text.length();if(chars>32L*1024*1024)'),
 ('parser.page(text);','parser.page(text);if(page%25==0||page==pages){final int processed=page;a.runOnUiThread(()->dialog.setProgress(processed));}'),
 ('show(a,a::readChapter);','show(a,a.personalBibleBack==null?a::readChapter:a.personalBibleBack);')])
# Compact form fields, retaining storage, validation and export actions.
p=pkg/'DetailUi.java'
edit(p,[(' void focus(){',''' void field(EditText e,int minHeight){e.setTextColor(ink);e.setHintTextColor(muted);e.setTextSize(16);e.setPadding(dp(14),dp(12),dp(14),dp(12));e.setBackground(SermonWorkspace.surface(a,card,line,12));e.setMinimumHeight(dp(minHeight));android.view.ViewGroup.LayoutParams lp=e.getLayoutParams();if(lp instanceof LinearLayout.LayoutParams){((LinearLayout.LayoutParams)lp).bottomMargin=dp(10);e.setLayoutParams(lp);}}
 void primary(Button b){b.setTextColor(0xffffffff);b.setBackground(SermonWorkspace.surface(a,0xff203743,0xff203743,12));}
 void focus(){''')])
p=pkg/'StudySix.java'
method(p,'void records(String type){','''String recordType="",recordOrigin="";
 Runnable recordCancel;
 void backRecords(){if("sixEdit".equals(a.screen)&&recordCancel!=null){recordCancel.run();return;}if("sixRecord".equals(a.screen)){records(recordType);return;}if("sevenPanel".equals(recordOrigin))a.seven.panel();else if("moreMinistry".equals(recordOrigin))new MoreUi(a).ministry();else menu();}
 void records(String type){
  if(!Arrays.asList("sixRecords","sixRecord","sixEdit").contains(a.screen))recordOrigin=a.screen;
  recordType=type;DetailUi ui=new DetailUi(a);a.base("sixRecords","");a.heading(type);
  Button create=a.button(type.equals(StudySixTools.TYPES[2])?"Nova aula":"Novo registro",()->edit(null,type,"","",""));ui.primary(create);a.content.addView(create,a.cardParams());
  LinearLayout list=ui.group(a.content,"Meus registros");int n=0;for(Item i:all())if(i.r.type.equals(type)){n++;ui.row(list,"notes",i.r.title,i.r.source,()->open(i));}
  if(n==0)ui.caption(list,"Nenhum registro. Toque no botão acima para começar.");
 }''')
edit(p,[('void open(Item i){a.base','void open(Item i){if(!Arrays.asList("sixRecords","sixRecord","sixEdit").contains(a.screen))recordOrigin=a.screen;recordType=i.r.type;a.base'),
 ('a.base("sixEdit","Salve antes de sair • os originais não são alterados");a.heading(type);EditText t=a.edit("Título / pergunta",title,false),b=a.edit("Conteúdo / resposta",body,true),s=a.edit("Autor, obra, edição, página ou referências",source,true);','''if(!Arrays.asList("sixRecords","sixRecord","sixEdit").contains(a.screen))recordOrigin=a.screen;recordType=type;a.base("sixEdit","");a.heading(type);DetailUi ui=new DetailUi(a);EditText t=a.edit("Título",title,false),b=a.edit("Conteúdo",body,true),s=a.edit("Fontes e referências (opcional)",source,true);ui.field(t,52);ui.field(b,160);ui.field(s,86);'''),
 ('a.addButton("Salvar registro",()->','Button saveButton=a.button("Salvar registro",()->'),
 ('''a.addButton("Cancelar",()->new AlertDialog.Builder(a).setMessage("Descartar alterações não salvas?").setNegativeButton("Continuar editando",null).setPositiveButton("Descartar",(d,w)->records(type)).show());''','''ui.primary(saveButton);a.content.addView(saveButton,a.cardParams());recordCancel=()->{if(title.equals(t.getText().toString())&&body.equals(b.getText().toString())&&source.equals(s.getText().toString())){records(type);return;}new AlertDialog.Builder(a).setMessage("Descartar alterações não salvas?").setNegativeButton("Continuar editando",null).setPositiveButton("Descartar",(d,w)->records(type)).show();};a.addButton("Cancelar",recordCancel);''')])
p=pkg/'StudyPlus.java'
method(p,'void records(String type){','''String recordType="",recordOrigin="";
 Runnable recordCancel;
 void backRecords(){if("plusEdit".equals(a.screen)&&recordCancel!=null){recordCancel.run();return;}if("sevenPanel".equals(recordOrigin))a.seven.panel();else if("moreMinistry".equals(recordOrigin))new MoreUi(a).ministry();else menu();}
 void records(String type){
  if(!Arrays.asList("plusRecords","plusEdit").contains(a.screen))recordOrigin=a.screen;recordType=type;
  boolean agenda=type.equals("agenda");DetailUi ui=new DetailUi(a);a.base("plusRecords","");a.heading(agenda?"Agenda ministerial":"Caderno de conexões");
  Button create=a.button(agenda?"Novo compromisso":"Novo registro",()->editRecord(type,null,new JSONObject()));ui.primary(create);a.content.addView(create,a.cardParams());
  ArrayList<String[]> items=new ArrayList<>();try(Cursor c=a.store.getReadableDatabase().rawQuery("SELECT key,value FROM settings WHERE key LIKE ?",new String[]{prefix(type)+"%"})){while(c.moveToNext())items.add(new String[]{c.getString(0),c.getString(1)});}
  items.sort(Comparator.comparing(x->{try{return new JSONObject(x[1]).optString("date");}catch(Exception e){return "";}}));LinearLayout group=ui.group(a.content,agenda?"Compromissos":"Registros");
  for(String[] pair:items){try{JSONObject o=new JSONObject(pair[1]);String date=o.optString("date");try{date=java.time.LocalDate.parse(date).format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy"));}catch(Exception ignored){}ui.row(group,agenda?"plan":"notes",o.optString("title"),date+(o.optBoolean("done")?" · Concluído":""),()->editRecord(type,pair[0],o));}catch(Exception ignored){}}
  if(items.isEmpty())ui.caption(group,agenda?"Nenhum compromisso agendado.":"Nenhum registro.");
 }''')
edit(p,[('boolean agenda=type.equals("agenda");a.base("plusEdit","Salve antes de sair");','if(!Arrays.asList("plusRecords","plusEdit").contains(a.screen))recordOrigin=a.screen;recordType=type;boolean agenda=type.equals("agenda");a.base("plusEdit","");DetailUi ui=new DetailUi(a);'),
 ('CheckBox done=new CheckBox(a);done.setText(agenda?','ui.field(t,52);ui.field(date,52);ui.field(place,52);ui.field(refs,52);ui.field(b,120);CheckBox done=new CheckBox(a);done.setText(agenda?'),
 ('a.addButton("Cancelar",()->records(type));','recordCancel=()->new AlertDialog.Builder(a).setMessage("Sair sem salvar este registro?").setNegativeButton("Continuar editando",null).setPositiveButton("Sair",(d,w)->records(type)).show();a.addButton("Cancelar",recordCancel);')])
# Compact grouped panorama, live search and correct return to entry menu.
p=pkg/'StudyFive.java'
method(p,'void panorama(){','''String panoramaOrigin="";
 void backPanorama(){if("tools".equals(panoramaOrigin))a.toolsMenu();else if("studyFive".equals(panoramaOrigin))menu();else new MoreUi(a).study();}
 void panorama(){
  if(!Arrays.asList("fiveBooks","fiveBook").contains(a.screen))panoramaOrigin=a.screen;
  DetailUi ui=new DetailUi(a);a.base("fiveBooks","");a.heading("Panorama bíblico");
  EditText q=ui.search("Pesquisar livro");q.setTag("panorama-query");a.content.addView(q);LinearLayout results=ui.column();results.setTag("panorama-results");a.content.addView(results);
  Runnable render=()->{results.removeAllViews();String term=Organizer.fold(q.getText().toString().trim());String old="";LinearLayout g=null;int n=0;
   for(int i=0;i<Bible.NAMES.length;i++){if(!Organizer.fold(Bible.NAMES[i]).contains(term))continue;final int b=i;String name=StudyFiveTools.group(i);if(!name.equals(old)||g==null){g=ui.group(results,name);old=name;}ui.row(g,"bible",Bible.NAMES[i],"",()->book(b));n++;}
   if(n==0)ui.caption(results,"Nenhum livro encontrado.");};
  a.modern.watch(q,render);render.run();ui.focus();
 }''')
# Android adaptive icon: geometric open book in ivory, gold spine and bookmark.
vector='<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="108dp" android:height="108dp" android:viewportWidth="108" android:viewportHeight="108">'
symbol='''<path android:fillColor="#D5AA61" android:pathData="M25,34 Q40,29 54,39 Q68,29 83,34 L83,71 Q68,67 54,78 Q40,67 25,71 Z"/>
<path android:fillColor="#FFF7E6" android:pathData="M29,31 Q42,27 52,36 L52,69 Q41,62 29,65 Z M56,36 Q66,27 79,31 L79,65 Q67,62 56,69 Z"/>
<path android:fillColor="#B88742" android:pathData="M59,33 L66,30 L66,49 L62.5,46 L59,51 Z"/>
<path android:fillColor="#C2A579" android:pathData="M34,41 Q41,40 47,43 L47,45 Q41,42 34,43 Z M34,49 Q41,48 47,51 L47,53 Q41,50 34,51 Z M34,57 Q41,56 47,59 L47,61 Q41,58 34,59 Z M60,55 Q67,51 74,52 L74,54 Q67,53 60,57 Z"/>
<path android:fillColor="#D5AA61" android:pathData="M53,38 L55,38 L55,72 L53,72 Z"/>'''
(res/'drawable/ic_launcher_foreground.xml').write_text(vector+symbol+'</vector>',encoding='utf-8')
(res/'drawable/ic_launcher.xml').write_text(vector+'<path android:fillColor="#142B3B" android:pathData="M0,0 H108 V108 H0 Z"/>'+symbol+'</vector>',encoding='utf-8')
(res/'values/cbp_launcher.xml').write_text('<resources><color name="cbp_launcher_background">#142B3B</color></resources>',encoding='utf-8')
edit(root/'app/build.gradle',[("versionCode 63; versionName '19.0.18'","versionCode 64; versionName '19.0.19'")])
edit(root/'tests/seventeen_candidate.py',[("c.version(build)=='19.0.18'","c.version(build)=='19.0.19'")])
edit(pkg/'LibrarySafety.java',[('Caderno Bíblico Pro 19.0.18','Caderno Bíblico Pro 19.0.19')])
print('19.0.19: registros, navegação, créditos, importação PDF e ícone.')

# Regression tests exercise the back routes and check the compact search.
p=root/'app/src/androidTest/java/br/com/cadernobiblico/pro/LibrarySmoke.java'
edit(p,[('"About opens with project credits");','''"About opens with project credits");
   ui(()->{new MoreUi(a).ministry();a.plus.records("agenda");return null;});waitForIdleSync();
   ui(()->{a.onBackPressed();return null;});waitForIdleSync();
   check(ui(()->a.screen.equals("moreMinistry")),"Agenda returns to ministry");
   ui(()->{a.seven.panel();a.six.records(StudySixTools.TYPES[2]);return null;});waitForIdleSync();
   ui(()->{a.onBackPressed();return null;});waitForIdleSync();
   check(ui(()->a.screen.equals("sevenPanel")),"EBD returns to ministry panel");
   ui(()->{new MoreUi(a).study();a.five.panorama();return null;});waitForIdleSync();
   check(ui(()->a.root.findViewWithTag("panorama-query")!=null),"Panorama has a search");
   ui(()->{a.onBackPressed();return null;});waitForIdleSync();
   check(ui(()->a.screen.equals("moreStudy")),"Panorama returns to study");
   ui(()->{a.privacySettings();PersonalBible.show(a,a::privacySettings);return null;});waitForIdleSync();
   ui(()->{a.onBackPressed();return null;});waitForIdleSync();
   check(ui(()->a.screen.equals("privacy")),"Personal Bible returns to origin");''')])
