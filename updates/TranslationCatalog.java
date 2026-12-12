package br.com.cadernobiblico.pro;

import android.app.*;
import android.content.*;
import android.database.Cursor;
import android.database.sqlite.*;
import android.net.Uri;
import android.widget.*;
import java.io.*;
import java.net.*;
import javax.net.ssl.HttpsURLConnection;

/** Optional editions. Downloads are parsed locally; selecting an edition reuses the
 * existing comparison slot, never overwrites the primary Bible or personal studies. */
final class TranslationCatalog {
 static final String SA="CC BY-SA 4.0: https://creativecommons.org/licenses/by-sa/4.0/ . Texto extraído do USFX, sem notas e formatação; normalização de espaços. A edição textual permanece sob a mesma licença.";
 static final class Pack{
  final String id,title,description,credit;final int books;
  Pack(String id,String title,String description,String credit,int books){this.id=id;this.title=title;this.description=description;this.credit=credit;this.books=books;}
  String source(){return "https://ebible.org/Scriptures/details.php?id="+id;}
  String url(){return "https://ebible.org/Scriptures/"+id+"_usfx.zip";}
 }
 static final Pack[] PACKS={
  new Pack("poronbv","Biblica® Open Nova Bíblia Viva™","ONBV • Bíblia completa","Biblica® Open Nova Bíblia Viva™\nCopyright © 2007, 2010 by Biblica, Inc.\n“Biblica” é uma marca registrada na Oficina de Patentes e Marcas dos Estados Unidos por Biblica, Inc. Usado com permissão.\n“Biblica” is a trademark registered in the United States Patent and Trademark Office by Biblica, Inc. Used with permission.\nThe original Work by its copyright holders is available for free at www.biblica.com and open.bible.\nFonte: https://ebible.org/Scriptures/details.php?id=poronbv\n"+SA,66),
  new Pack("porblt","Bíblia Livre Para Todos","BLT • Novo Testamento","Copyright © 2022 Free Bible Ministry, Inc. — https://www.freebibleministry.org\nFonte: https://ebible.org/Scriptures/details.php?id=porblt\n"+SA,27),
  new Pack("portft","A Bíblia Sagrada, Tradução para Tradutores","TfTP • Edição para estudo","Copyright © 2018 Ellis W. Deibler, Jr.\nFonte: https://ebible.org/Scriptures/details.php?id=portft\n"+SA,0),
  new Pack("porbrbsl","Bíblia Portuguesa Mundial","BPM • Tradução em revisão","Domínio público. Tradução em revisão. Fonte: https://ebible.org/Scriptures/details.php?id=porbrbsl . Texto extraído do USFX, sem notas e formatação; normalização de espaços.",66)
 };
 static void ensure(SQLiteDatabase d){
  d.execSQL("CREATE TABLE IF NOT EXISTS cbp_translation_pack(pack TEXT NOT NULL,book INTEGER NOT NULL,chapter INTEGER NOT NULL,verse TEXT NOT NULL,body TEXT NOT NULL,PRIMARY KEY(pack,book,chapter,verse))");
 }
 static long count(SQLiteDatabase d,String key){ensure(d);return android.database.DatabaseUtils.longForQuery(d,"SELECT COUNT(*) FROM cbp_translation_pack WHERE pack=?",new String[]{key});}
 static boolean isCatalog(String name,String credit){for(Pack p:PACKS)if(p.title.equals(name)&&p.credit.equals(credit))return true;return false;}
 static void install(SQLiteDatabase d,Pack p,InputStream in)throws Exception{
  ensure(d);d.beginTransaction();
  try{
   d.delete("cbp_translation_pack","pack=?",new String[]{p.id});
   try(SQLiteStatement st=d.compileStatement("INSERT INTO cbp_translation_pack VALUES(?,?,?,?,?)")){
    Bible.parseZip(in,(b,c,v,t)->{
     if(!StudyFiveTools.validChapter(new References.Ref(b,c,0,0)))throw new IllegalArgumentException("Capítulo inválido no pacote");
     st.clearBindings();st.bindString(1,p.id);st.bindLong(2,b);st.bindLong(3,c);st.bindString(4,v);st.bindString(5,t);st.executeInsert();
    });
   }
   long verses=count(d,p.id),books=android.database.DatabaseUtils.longForQuery(d,"SELECT COUNT(DISTINCT book) FROM cbp_translation_pack WHERE pack=?",new String[]{p.id});
   if(verses<1000||books==0||(p.books>0&&books!=p.books)||(p.books==66&&verses<25000)||(p.books==27&&verses<6500))throw new IOException("Pacote incompleto ou incompatível: "+books+" livros e "+verses+" versículos.");
   d.setTransactionSuccessful();
  }finally{d.endTransaction();}
 }
 static void show(MainActivity a,Runnable back){
  if(a.busy){a.toast("Aguarde a operação atual.");return;}
  a.base("translationCatalog","");a.heading("Traduções da Bíblia");a.label("Baixe uma vez. Leia e compare sem internet. A Bíblia Livre continua instalada.");
  a.addButton("Bíblia Livre • principal",()->{a.store.settingPut("bible.reader.version","primary");a.readChapter();});
  SQLiteDatabase d=a.store.getWritableDatabase();ensure(d);
  String name=a.store.setting("alternate_name",""),credit=a.store.setting("alternate_credit","");
  for(Pack p:PACKS){
   boolean installed=count(d,p.id)>0,active=p.title.equals(name)&&p.credit.equals(credit);
   LinearLayout card=a.panel(a.surface());card.setPadding(a.dp(12),a.dp(12),a.dp(12),a.dp(10));
   TextView title=a.text(p.title,17,a.NAVY);title.setTypeface(null,android.graphics.Typeface.BOLD);card.addView(title);
   card.addView(a.text(p.description+(active?("alternate".equals(a.store.setting("bible.reader.version","primary"))?" • Selecionada":" • Disponível para comparação"):installed?" • Baixada":""),13,a.NAVY));
   card.addView(a.button(installed?"Usar offline":"Baixar tradução",()->{if(installed)select(a,p,back);else confirmDownload(a,p,back);}));
   card.addView(a.button("Fonte e licença",()->new AlertDialog.Builder(a).setTitle(p.title).setMessage(p.credit).setPositiveButton("Fechar",null).setNeutralButton("Página oficial",(q,i)->{if(a.internetAllowed())a.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(p.source())));}).show()));
   a.content.addView(card,a.cardParams());
  }
  if(!name.isEmpty()&&!isCatalog(name,credit))a.addButton("Usar tradução importada: "+name,()->{a.store.settingPut("bible.reader.version","alternate");a.readChapter();});
  if(count(d,"manual")>0)a.addButton("Restaurar tradução pessoal anterior",()->restoreManual(a,back));
  a.addButton("Importar tradução própria (USFX ZIP)",a::alternateSetup);
  a.label("Os downloads extras podem ser refeitos. O backup atual inclui a Bíblia principal e a tradução em uso, não todas as cópias baixadas. Exporte o backup antes de reinstalar ou limpar dados.");
  a.addButton("Voltar",back);
 }
 static void confirmDownload(MainActivity a,Pack p,Runnable back){
  new AlertDialog.Builder(a).setTitle(p.title).setMessage("Baixar da fonte oficial e guardar no aparelho?\n\n"+p.credit)
   .setNegativeButton("Cancelar",null).setPositiveButton("Baixar",(dialog,i)->download(a,p,back)).show();
 }
 static void download(MainActivity a,Pack p,Runnable back){
  if(a.busy||a.locked||!a.internetAllowed())return;
  a.busy=true;ProgressDialog dialog=new ProgressDialog(a);dialog.setMessage("Baixando e validando "+p.title+"…");dialog.setCancelable(false);dialog.show();
  new Thread(()->{
   HttpsURLConnection con=null;File tmp=null;
   try{
    tmp=File.createTempFile("translation-",".zip",a.getCacheDir());
    con=(HttpsURLConnection)new URL(p.url()).openConnection();con.setInstanceFollowRedirects(false);con.setConnectTimeout(20000);con.setReadTimeout(45000);con.setRequestProperty("User-Agent","CadernoBiblicoPro/19.0.15");
    int status=con.getResponseCode();if(status!=200)throw new IOException("Fonte respondeu HTTP "+status);
    try(InputStream in=con.getInputStream();OutputStream out=new FileOutputStream(tmp)){byte[] buf=new byte[8192];long total=0;int n;while((n=in.read(buf))!=-1){total+=n;if(total>24L*1024*1024)throw new IOException("Pacote acima de 24 MB");out.write(buf,0,n);}}
    try(InputStream in=new FileInputStream(tmp)){install(a.store.getWritableDatabase(),p,in);}
    a.runOnUiThread(()->{a.busy=false;dialog.dismiss();if(!a.locked&&!a.isFinishing()&&!a.isDestroyed()){a.toast("Tradução disponível offline.");show(a,back);}});
   }catch(Exception ex){
    a.runOnUiThread(()->{a.busy=false;dialog.dismiss();if(!a.locked&&!a.isFinishing()&&!a.isDestroyed())new AlertDialog.Builder(a).setTitle("Não foi possível instalar").setMessage("A fonte pode estar temporariamente indisponível ou o pacote incompatível. Nenhuma Bíblia instalada foi alterada.\n"+ex.getMessage()).setNegativeButton("Fechar",null).setNeutralButton("Fonte oficial",(q,i)->{if(a.internetAllowed())a.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(p.source())));}).show();});
   }finally{if(con!=null)con.disconnect();if(tmp!=null)tmp.delete();}
  }).start();
 }
 static void preserveManual(MainActivity a,SQLiteDatabase d){
  String name=a.store.setting("alternate_name",""),credit=a.store.setting("alternate_credit","");
  if(name.isEmpty()||isCatalog(name,credit))return;
  if(android.database.DatabaseUtils.longForQuery(d,"SELECT COUNT(*) FROM alternate",null)==0)return;
  d.delete("cbp_translation_pack","pack='manual'",null);
  d.execSQL("INSERT INTO cbp_translation_pack SELECT 'manual',book,chapter,verse,body FROM alternate");
  a.store.settingPut("catalog.manual.name",name);a.store.settingPut("catalog.manual.credit",credit);
 }
 static void activate(MainActivity a,SQLiteDatabase d,String key,String title,String credit)throws Exception{
  ensure(d);d.beginTransaction();try{
   if(count(d,key)==0)throw new IOException("Tradução não baixada.");
   if(!"manual".equals(key))preserveManual(a,d);
   d.delete("alternate",null,null);d.execSQL("INSERT INTO alternate SELECT book,chapter,verse,body FROM cbp_translation_pack WHERE pack=?",new Object[]{key});
   a.store.settingPut("alternate_name",title);a.store.settingPut("alternate_credit",credit);a.store.settingPut("bible.reader.version","alternate");
   d.setTransactionSuccessful();
  }finally{d.endTransaction();}
 }
 static void select(MainActivity a,Pack p,Runnable back){
  String name=a.store.setting("alternate_name",""),credit=a.store.setting("alternate_credit","");
  if(!name.isEmpty()&&!isCatalog(name,credit)&&count(a.store.getWritableDatabase(),"manual")>0){
   new AlertDialog.Builder(a).setTitle("Tradução pessoal").setMessage("A cópia pessoal anterior será substituída pela tradução importada atualmente. Faça backup antes de continuar. Deseja prosseguir?").setNegativeButton("Cancelar",null).setPositiveButton("Continuar",(d,i)->use(a,p.id,p.title,p.credit)).show();return;
  }
  use(a,p.id,p.title,p.credit);
 }
 static void restoreManual(MainActivity a,Runnable back){
  String name=a.store.setting("catalog.manual.name",""),credit=a.store.setting("catalog.manual.credit","");
  if(name.isEmpty()){a.toast("Importe novamente seu pacote pessoal.");return;}
  String current=a.store.setting("alternate_name",""),currentCredit=a.store.setting("alternate_credit","");
  if(!current.isEmpty()&&!isCatalog(current,currentCredit) ){
   new AlertDialog.Builder(a).setMessage("A restauração substituirá a tradução pessoal em uso. Faça backup antes de continuar.").setNegativeButton("Cancelar",null).setPositiveButton("Restaurar",(d,i)->use(a,"manual",name,credit)).show();return;
  }
  use(a,"manual",name,credit);
 }
 static void use(MainActivity a,String key,String title,String credit){
  if(a.busy||a.locked)return;a.busy=true;
  ProgressDialog dialog=new ProgressDialog(a);dialog.setMessage("Preparando leitura offline…");dialog.setCancelable(false);dialog.show();
  new Thread(()->{try{
   SQLiteDatabase db=a.store.getWritableDatabase();activate(a,db,key,title,credit);
   int b=a.book,ch=a.chapter;
   if(android.database.DatabaseUtils.longForQuery(db,"SELECT COUNT(*) FROM alternate WHERE book=? AND chapter=?",new String[]{""+b,""+ch})==0){
    try(Cursor c=db.rawQuery("SELECT book,chapter FROM alternate ORDER BY book,chapter LIMIT 1",null)){if(c.moveToFirst()){b=c.getInt(0);ch=c.getInt(1);}}
   }
   final int book=b,chapter=ch;a.runOnUiThread(()->{a.busy=false;dialog.dismiss();if(!a.locked&&!a.isFinishing()&&!a.isDestroyed()){a.book=book;a.chapter=chapter;a.readChapter();}});
  }catch(Exception e){a.runOnUiThread(()->{a.busy=false;dialog.dismiss();a.fail(e);});}}).start();
 }
}
