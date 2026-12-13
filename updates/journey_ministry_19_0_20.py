#!/usr/bin/env python3
"""19.0.20: integrate journey, ministry calendar, EBD materials and contribution."""
from pathlib import Path
import re,sys,shutil
root=Path(sys.argv[1]);pkg=root/'app/src/main/java/br/com/cadernobiblico/pro';res=root/'app/src/main/res'
def edit(p,changes):
    s=p.read_text(encoding='utf-8')
    for old,new in changes:
        if s.count(old)!=1:raise RuntimeError(f'{p.name}: expected one match: {old[:120]}')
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
for name in ['Journey.java','EbdFiles.java','EbdProvider.java']:
    shutil.copyfile(Path(__file__).with_name(name),pkg/name)
p=pkg/'MainActivity.java'
edit(p,[
 ('Runnable personalBibleBack;','Runnable personalBibleBack;\n String pendingLesson;'),
 ('if("aboutCredits".equals(screen))','''if("journey".equals(screen)||"journeyNotifications".equals(screen)){home();return;}
 if("sevenGuided".equals(screen)){nine.menu();return;}
 if("aboutCredits".equals(screen))'''),
 ('Uri u=data.getData();if(req==72)','Uri u=data.getData();if(req==73){EbdFiles.attach(this,u);return;}if(req==72)'),
 ('if(audio!=null)audio.resume();','if(audio!=null)audio.resume();if(!locked&&!busy&&store!=null)Journey.visit(this);')
])
p=pkg/'DailyHome.java'
edit(p,[('  a.heading("Início");','  Journey.homeHeader(a);Journey.reschedule(a,a.store);')])
# Real calendar selection, linked sermons and local reminders; do not alter old record schema.
p=pkg/'StudyPlus.java'
edit(p,[
 ('ui.field(b,120);CheckBox done','ui.field(b,120);final Journey.AgendaFields agendaFields=agenda?new Journey.AgendaFields(a,date,old):null;CheckBox done'),
 ('a.store.settingPut(key==null?prefix(type)+UUID.randomUUID():key,o.toString());records(type);','''String savedKey=key==null?prefix(type)+UUID.randomUUID():key;if(agendaFields!=null)agendaFields.apply(o);a.store.settingPut(savedKey,o.toString());if(agendaFields!=null){Journey.schedule(a,savedKey,o);if(o.optInt("lead",-1)>=0&&android.os.Build.VERSION.SDK_INT>=33&&a.checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=android.content.pm.PackageManager.PERMISSION_GRANTED)a.requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},77);}records(type);'''),
 ('a.store.getWritableDatabase().delete("settings","key=?",new String[]{key});records(type);','a.store.getWritableDatabase().delete("settings","key=?",new String[]{key});if(agenda)Journey.cancel(a,key);records(type);'),
 ('else if("moreMinistry".equals(recordOrigin))new MoreUi(a).ministry();else menu();','else if("moreMinistry".equals(recordOrigin))new MoreUi(a).ministry();else if("journeyNotifications".equals(recordOrigin))Journey.notifications(a);else menu();')
])
# Existing notification receiver validates persisted reminder settings, supports day-before alerts.
p=pkg/'StudyReminder.java'
edit(p,[('if(j.optBoolean("done")||!java.time.Instant.ofEpochMilli(at).atZone(java.time.ZoneId.systemDefault()).toLocalDate().toString().equals(j.optString("date")))return;','if(j.optBoolean("done")||(j.has("lead")?Journey.when(j)!=at:!java.time.Instant.ofEpochMilli(at).atZone(java.time.ZoneId.systemDefault()).toLocalDate().toString().equals(j.optString("date"))))return;')])
(pkg/'JourneyBoot.java').write_text('''package br.com.cadernobiblico.pro;
import android.content.*;
public final class JourneyBoot extends BroadcastReceiver {
 @Override public void onReceive(Context c,Intent intent){if(!Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())&&!Intent.ACTION_MY_PACKAGE_REPLACED.equals(intent.getAction()))return;Store store=new Store(c);try{Journey.reschedule(c,store);}finally{store.close();}}
}
''',encoding='utf-8')
p=root/'app/src/main/AndroidManifest.xml'
edit(p,[('<uses-permission android:name="android.permission.POST_NOTIFICATIONS"/>','<uses-permission android:name="android.permission.POST_NOTIFICATIONS"/>\n    <uses-permission android:name="android.permission.RECEIVE_BOOT_COMPLETED"/>'),
 ('<receiver android:name=".StudyReminder" android:exported="false"/>','''<receiver android:name=".StudyReminder" android:exported="false"/>
        <receiver android:name=".JourneyBoot" android:exported="false"><intent-filter><action android:name="android.intent.action.BOOT_COMPLETED"/><action android:name="android.intent.action.MY_PACKAGE_REPLACED"/></intent-filter></receiver>
        <provider android:name=".EbdProvider" android:authorities="\${applicationId}.ebd" android:exported="false" android:grantUriPermissions="true"/>'''.replace('\\$','$'))])
# Preparation form: preserve the existing outline and source lookup, only polish navigation and layout.
p=pkg/'StudySeven.java'
edit(p,[('a.base("sevenGuided","Roteiro editável • não cria interpretações automaticamente");a.heading("Preparar mensagem");EditText t=a.edit("Tema","",false),p=a.edit("Texto base (referência)","",false);a.addButton("Montar roteiro",()->','''a.base("sevenGuided","");a.heading("Preparar mensagem");DetailUi ui=new DetailUi(a);ui.caption(a.content,"Organize um roteiro a partir do tema e do texto bíblico.");EditText t=a.edit("Tema da mensagem","",false),p=a.edit("Texto base — ex.: João 3:16","",false);ui.field(t,56);ui.field(p,56);Button prepare=a.button("Montar roteiro",()->'''),
 ('a.editor(id,title,"",b.toString());}catch(Exception e){a.fail(e);}});a.addButton("Voltar",this::menu);}','a.editor(id,title,"",b.toString());}catch(Exception e){a.fail(e);}});ui.primary(prepare);a.content.addView(prepare,a.cardParams());}')])
method(p,'void reminders(){','void reminders(){Journey.notifications(a);}')
# Add a direct ministry entry.
p=pkg/'MoreUi.java'
s=p.read_text(encoding='utf-8')
anchor='  item(g,"ministry-panel","notes","Painel ministerial","Acompanhe suas mensagens",a.seven::panel);'
if s.count(anchor)==1:
    s=s.replace(anchor,anchor+'\n  item(g,"ministry-agenda","plan","Agenda de ministrações","Compromissos, esboços e lembretes",()->a.plus.records("agenda"));\n  item(g,"ministry-ebd","studyLibrary","Aulas EBD","Aulas e materiais anexados",()->a.six.records(StudySixTools.TYPES[2]));',1)
else:
    # The prior patches may have adjusted the secondary label, so anchor on the stable panel tag.
    s,n=re.subn(r'(  item\(g,"ministry-panel"[^\n]*\);)',r'\1\n  item(g,"ministry-agenda","plan","Agenda de ministrações","Compromissos, esboços e lembretes",()->a.plus.records("agenda"));\n  item(g,"ministry-ebd","studyLibrary","Aulas EBD","Aulas e materiais anexados",()->a.six.records(StudySixTools.TYPES[2]));',s,count=1)
    if n!=1:raise RuntimeError('Ministry panel entry not found')
p.write_text(s,encoding='utf-8')
p=pkg/'StudySix.java'
edit(p,[('a.heading(i.r.title);a.label(i.r.body);','a.heading(i.r.title);a.label(i.r.body);if(i.r.type.equals(StudySixTools.TYPES[2]))EbdFiles.show(a,i);'),
 ('a.five.remove(i.key,()->records(i.r.type))','a.five.remove(i.key,()->{if(i.r.type.equals(StudySixTools.TYPES[2]))EbdFiles.removeLesson(a,i.key);records(i.r.type);})'),
 ('ui.row(list,"notes",i.r.title,i.r.source,()->open(i));','ui.row(list,"notes",i.r.title,i.r.type.equals(StudySixTools.TYPES[2])?EbdFiles.count(a,i.key)+" materiais anexados":i.r.source,()->open(i));')])
# A conservative second parser supports explicit book+chapter headings and numbered lines.
# Keep the original strict parser and all existing tests. Never invent missing verses.
p=pkg/'PersonalBible.java'
edit(p,[('  void put(int b,int ch,int v,String text){','''  void structuredPage(String text){
   int localBook=-1,localChapter=0,previous=0;StringBuilder body=null;
   Pattern heading=Pattern.compile("^(.{1,45}?)\\\\s+(\\\\d{1,3})\\\\s*$");
   for(String raw:text.split("\\\\r?\\\\n")){
    String line=raw.trim();if(line.isEmpty())continue;
    Matcher full=FULL.matcher(line),head=heading.matcher(line),chapter=CH.matcher(line),verse=VERSE.matcher(line);
    int exact=book(line);
    if(full.matches()&&book(full.group(1))>=0){
     if(body!=null&&previous>0)put(localBook,localChapter,previous,body.toString());
     localBook=book(full.group(1));localChapter=Integer.parseInt(full.group(2));previous=Integer.parseInt(full.group(3));body=new StringBuilder(full.group(4));continue;
    }
    if(exact>=0||head.matches()&&book(head.group(1))>=0||localBook>=0&&chapter.matches()){
     if(body!=null&&previous>0)put(localBook,localChapter,previous,body.toString());
     body=null;previous=0;
     if(exact>=0){localBook=exact;localChapter=0;}else if(head.matches()&&book(head.group(1))>=0){localBook=book(head.group(1));localChapter=Integer.parseInt(head.group(2));}else localChapter=Integer.parseInt(chapter.group(1));
     continue;
    }
    if(localBook>=0&&localChapter>0&&verse.matches()){
     int v=Integer.parseInt(verse.group(1));
     if(v>=1&&v<=176&&(previous==0||v==previous+1)){
      if(body!=null&&previous>0)put(localBook,localChapter,previous,body.toString());
      previous=v;body=new StringBuilder(verse.group(2));continue;
     }
    }
    // Only explicit sequential verses; ambiguous lines invalidate the candidate.
    if(body!=null){body=null;previous=0;skipped++;}
   }
   if(body!=null&&previous>0)put(localBook,localChapter,previous,body.toString());
  }
  void put(int b,int ch,int v,String text){'''),
 ('PDFBoxResourceLoader.init(a);Parser parser=new Parser();int pages;','PDFBoxResourceLoader.init(a);Parser parser=new Parser();Parser structured=new Parser();int pages;'),
 ('parser.page(text);if(page%25==0||page==pages)','parser.page(text);structured.structuredPage(text);if(page%25==0||page==pages)'),
 ('final int pageCount=pages;','final int pageCount=pages;final Parser result=structured.rows.size()>parser.rows.size()?structured:parser;'),
 ('review(a,title,parser,pageCount);','review(a,title,result,pageCount);'),
 ('O PDF pode ser digitalizado ou ter numeração em colunas. Nenhuma tradução foi modificada. Importe o arquivo na biblioteca para leitura normal, ou utilize um USFX ZIP autorizado.','Este PDF não apresentou referências numeradas reconhecíveis. Digitalizações e layouts em colunas podem exigir conversão. Nenhuma tradução foi modificada. Você pode abrir o PDF na biblioteca, ou importar um USFX ZIP autorizado.'),
 ('setPositiveButton("Fechar",null).show();return;}\n  ArrayList<Row> rows=', 'setNeutralButton("Importar como livro",(d,i)->a.pick(12,"application/pdf")).setPositiveButton("Fechar",null).show();return;}\n  ArrayList<Row> rows=')])
# Native icons in the existing style.
vector='<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="24dp" android:height="24dp" android:viewportWidth="24" android:viewportHeight="24">'
for name,path in [('journey_award','M12,2 L14.5,7 L20,7.8 L16,11.7 L17,17 L12,14.4 L7,17 L8,11.7 L4,7.8 L9.5,7 Z M9,18 L7,22 L12,20 L17,22 L15,18'),('journey_bell','M18,8 C18,4.7 15.3,2 12,2 C8.7,2 6,4.7 6,8 L6,13 L3,17 L21,17 L18,13 Z M9,20 C10,22 14,22 15,20')]:
    (res/'drawable'/f'{name}.xml').write_text(vector+f'<path android:fillColor="#00000000" android:strokeColor="#203743" android:strokeWidth="1.8" android:strokeLineCap="round" android:strokeLineJoin="round" android:pathData="{path}"/></vector>',encoding='utf-8')
# Public contribution data explicitly supplied by the project owner; no amount or payment SDK.
p=res/'values/project_support.xml'
edit(p,[('>false</bool>','>true</bool>'),
 ('name="project_support_pix_key" translatable="false" formatted="false"></string>','name="project_support_pix_key" translatable="false" formatted="false">cbf6b39c-135e-43f9-9a2c-f151cc7a50cc</string>'),
 ('name="project_support_recipient" translatable="false" formatted="false"></string>','name="project_support_recipient" translatable="false" formatted="false">Cicero Anderson</string>')])
import base64
(res/'drawable-nodpi').mkdir(exist_ok=True)
(res/'drawable-nodpi/project_pix_qr.png').write_bytes(base64.b64decode('iVBORw0KGgoAAAANSUhEUgAAAagAAAGoAQAAAAA7yUxtAAADYUlEQVR4nO1cy24cMQwji/z/L7MHPd2iPaTpeOzIQTCb7BBrQZBFUZql8In14zOgQQ1qUIMa1KC+DPUBALTXAgEREAXkLwQKVN51gl23oj4AmA/MayIEgpAoijBvgep3vd+uW1HmLxBQeMwDjQoHiep3PbzDQf0dRRD0iztIyDPzaz9rUP+GEggRlMxFgiCQq7fOs+selJ+HceAJAETPVqxE1u86wa5bUZDFEgCPpj//FOD9dt2KYtejCBHBA4PK1597djioviggaivPXnb+Obtvbgr2+PAOB/U7ivADT0QUzcHs6WTR7uDUX1tRH0CEESEVp1AIGy54tOg6wa5bUa5vUM1DcUhaGQZ4DlO8OMGuW1GlH8pjiWg5K5RESqVunGDXrSgu0mFeFG8mAwk5+PEdDqqvyFzhi6TvlLF7BX2UifR6eoeD6sv4hom75hUEmXdib2o9kjs+vcNB9WV8w9zVyEZwRhlp9GPRbz3BrltRSQWzM8k4F6uUlieyZIjvt+tWVPgLKFcpz71Ia2yp7ekdDqqv4IfGAsEow/Jt5yJRfk187UUxmHsoiM7dnXG089H/8fgOB9WX1csyr9DcZ0TDT0V6Dc0g9hNfb0C5d0KDIvyi1Or9VJz6ayuq5m0yaTEPQ9fq1cTeyV97UVxnaZxe5KxhyoeTv96EEgCpuv4WbiqpA4AEidP/2ouqeRtLWdlU8Wwmn8ARu3T/fruuRomEBxAgn++Fu4j93dEPN6NCuUi5qSY4wKygkeP0o8/vRXX9cK2KU8xw2T5UxKd3OKi+vJ+Ss/GKAtld5E4rd44+vxWVetQq82ZQVVsMTVp8v123opixFc4Rfu3+t/AafvgGVA7TuIroL5UPq4AxSj/Pf+1FsUIoW5SucqyDNwhx6ukdDqqvIhJRJcdzla1s5prETrDrVlSNhuZjQxVcOTKV8/QbdjiovoLPqxrIK4uvjliO0Z9g162o5fsBRFBcOD5NOhSb506w61bU8v0AjBCLAIue8y/jbAfYdStq+X4AmwxgGw1tz3+x/fl+u74HKhIUTacXRe940fpjo8+/EeXJyhij5IyeTIdt3+G3RS3fD9AqZK+eU59fnoY4wK5bUT4/j7pEqexNsa6AYPpfu1Hrc///97MGNahBDWpQg/oq1E+detY63HBY6gAAAABJRU5ErkJggg=='))
p=pkg/'ProjectSupportScreen.java'
edit(p,[('card.addView(a.text("Destinatário informado pelo projeto: " + recipient, 15, a.NAVY));','''card.addView(a.text("Destinatário: " + recipient + " — Petrolina / PE", 15, a.NAVY));
            android.widget.ImageView qr=new android.widget.ImageView(a);qr.setImageResource(R.drawable.project_pix_qr);qr.setContentDescription("QR Code Pix de contribuição voluntária, sem valor fixo");
            LinearLayout.LayoutParams qrParams=new LinearLayout.LayoutParams(a.dp(240),a.dp(240));qrParams.gravity=android.view.Gravity.CENTER_HORIZONTAL;card.addView(qr,qrParams);
            card.addView(a.button("Pix copia e cola",()->{
                ClipboardManager clipboard=(ClipboardManager)a.getSystemService(Context.CLIPBOARD_SERVICE);
                if(clipboard!=null){clipboard.setPrimaryClip(ClipData.newPlainText("Pix copia e cola","00020126580014br.gov.bcb.pix0136cbf6b39c-135e-43f9-9a2c-f151cc7a50cc5204000053039865802BR5915CICERO ANDERSON6009PETROLINA62070503***6304B14B"));a.toast("Código copiado. Confira o titular no seu banco.");}
            }));''')])
edit(root/'app/build.gradle',[("versionCode 64; versionName '19.0.19'","versionCode 65; versionName '19.0.20'")])
edit(root/'tests/seventeen_candidate.py',[("c.version(build)=='19.0.19'","c.version(build)=='19.0.20'")])
edit(pkg/'LibrarySafety.java',[('Caderno Bíblico Pro 19.0.19','Caderno Bíblico Pro 19.0.20')])
print('19.0.20: jornada, notificações, agenda vinculada, anexos EBD, preparação e Pix.')

# Exercise the actual new screens and conservative reference parsing on Android.
p=root/'app/src/androidTest/java/br/com/cadernobiblico/pro/LibrarySmoke.java'
edit(p,[('"Personal Bible returns to origin");','''"Personal Bible returns to origin");
   ui(()->{a.home();return null;});waitForIdleSync();
   check(ui(()->a.root.findViewWithTag("journey-open")!=null&&a.root.findViewWithTag("journey-notifications")!=null),"Home exposes journey and notifications");
   long attendance=ui(()->(long)Journey.days(a.store).size());
   ui(()->{Journey.visit(a);Journey.visit(a);return null;});waitForIdleSync();
   check(ui(()->Journey.days(a.store).size()==attendance&&attendance>=1),"Attendance counts a date only once");
   ui(()->{a.root.findViewWithTag("journey-open").performClick();return null;});waitForIdleSync();
   check(ui(()->a.screen.equals("journey")),"Journey screen opens");
   ui(()->{a.onBackPressed();a.root.findViewWithTag("journey-notifications").performClick();return null;});waitForIdleSync();
   check(ui(()->a.screen.equals("journeyNotifications")),"Notification center opens");
   PersonalBible.Parser structured=new PersonalBible.Parser();
   structured.structuredPage("Gênesis 1\\n1 Primeiro versículo\\n2 Segundo versículo");
   check(structured.rows.size()==2,"Structured chapter heading parser");
   check(structured.rows.get("0:1:1").body.equals("Primeiro versículo")&&structured.rows.get("0:1:2").body.equals("Segundo versículo"),"Structured parser preserves verse text and references");
   PersonalBible.Parser ambiguous=new PersonalBible.Parser();
   ambiguous.structuredPage("Gênesis 1\\n1 Linha incompleta\\ncontinuação sem referência");
   check(ambiguous.rows.isEmpty(),"Structured parser rejects ambiguous wrapped text");
   check(ui(()->ProjectSupport.available(a.getResources().getBoolean(R.bool.project_support_enabled),a.getString(R.string.project_support_pix_key),a.getString(R.string.project_support_recipient))),"Contribution resources are configured");
   ui(()->{a.home();return null;});waitForIdleSync();''')])

# Keep security allowlist strict: only the explicitly authorized boot receiver permission is new.
edit(root/'tools/check_candidate.py',[
 ("'android.permission.RECORD_AUDIO'}","'android.permission.RECORD_AUDIO','android.permission.RECEIVE_BOOT_COMPLETED'}")
])
edit(root/'tests/seventeen_candidate.py',[
 ("len(c.inspect_manifest(manifest))==4","len(c.inspect_manifest(manifest))==5")
])
# The production Pix switch is intentionally enabled; verify recipient, key and the real EMV checksum.
edit(root/'tests/project_support_static.py',[
 ("assert values['project_support_enabled']=='false' and not values['project_support_pix_key'] and not values['project_support_recipient']",
 """assert values['project_support_enabled']=='true'
assert values['project_support_pix_key']=='cbf6b39c-135e-43f9-9a2c-f151cc7a50cc'
assert values['project_support_recipient']=='Cicero Anderson'
import binascii,re
payload=re.search(r'000201[0-9A-Z *a-z.-]+6304[0-9A-F]{4}',s)
assert payload, 'Pix copia e cola ausente'
code=payload.group()
assert '%04X'%binascii.crc_hqx(code[:-4].encode('ascii'),0xffff)==code[-4:], 'CRC Pix inválido'
assert (base/'res/drawable-nodpi/project_pix_qr.png').read_bytes().startswith(b'\\x89PNG\\r\\n\\x1a\\n')
app=ET.parse(base/'AndroidManifest.xml').getroot().find('application')
ns='{http://schemas.android.com/apk/res/android}'
provider=next(e for e in app.findall('provider') if e.get(ns+'name')=='.EbdProvider')
assert provider.get(ns+'exported')=='false' and provider.get(ns+'grantUriPermissions')=='true'
""")
])
