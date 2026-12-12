package br.com.cadernobiblico.pro;

import android.app.*;
import android.content.*;
import android.database.Cursor;
import android.database.sqlite.*;
import android.net.Uri;
import android.widget.*;
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader;
import com.tom_roush.pdfbox.pdmodel.PDDocument;
import com.tom_roush.pdfbox.text.PDFTextStripper;
import java.io.*;
import java.util.*;
import java.util.regex.*;

/** Personal files only. Conservative, numbered verse extraction; never reconstructs text. */
final class PersonalBible {
 static final Pattern FULL=Pattern.compile("^(.{1,45}?)\\s+(\\d{1,3})[:.,](\\d{1,3})\\s+(.+)$");
 static final Pattern CH=Pattern.compile("(?i)^(?:cap[ií]tulo|cap\\.?)\\s+(\\d{1,3})\\s*$");
 static final Pattern VERSE=Pattern.compile("^(\\d{1,3})[.)]?\\s+(.+)$");
 static final class Row{
  final int book,ch,v;final String body;
  Row(int b,int c,int v,String t){book=b;ch=c;this.v=v;body=t;}
  String ref(){return Bible.NAMES[book]+" "+ch+":"+v;}
 }
 static int book(String title){
  String t=Organizer.fold(title).trim();
  for(int i=0;i<Bible.NAMES.length;i++)if(Organizer.fold(Bible.NAMES[i]).equals(t))return i;
  return -1;
 }
 static final class Parser{
  final LinkedHashMap<String,Row> rows=new LinkedHashMap<>();
  final HashSet<String> conflicts=new HashSet<>();
  int b=-1,ch=0,last=0,skipped=0;boolean section=false;
  void page(String text){
   // Reset context at page boundary: no guessing across headers or page breaks.
   b=-1;ch=0;last=0;section=false;
   for(String raw:text.split("\\r?\\n")){
    String line=raw.trim();if(line.isEmpty())continue;
    Matcher full=FULL.matcher(line);
    if(full.matches()&&book(full.group(1))>=0){
     b=book(full.group(1));ch=Integer.parseInt(full.group(2));int v=Integer.parseInt(full.group(3));
     put(b,ch,v,full.group(4));last=v;section=false;continue;
    }
    int newBook=book(line);
    if(newBook>=0){b=newBook;ch=0;last=0;section=false;continue;}
    Matcher chapter=CH.matcher(line);
    if(b>=0&&chapter.matches()){ch=Integer.parseInt(chapter.group(1));last=0;section=true;continue;}
    Matcher verse=VERSE.matcher(line);
    if(section&&b>=0&&ch>0&&verse.matches()){
     int v=Integer.parseInt(verse.group(1));
     if(v==last+1){put(b,ch,v,verse.group(2));last=v;continue;}
    }
    // An unexplained line may be wrapped verse text, headings, footnotes or columns.
    // Reject the preceding candidate rather than silently truncate it.
    if(last>0){String key=b+":"+ch+":"+last;rows.remove(key);conflicts.add(key);last=0;}
    section=false;skipped++;
   }
  }
  void put(int b,int ch,int v,String text){
   if(b<0||!StudyFiveTools.validChapter(new References.Ref(b,ch,0,0))||v<1||v>176||text.trim().isEmpty()||text.length()>4000){skipped++;return;}
   String key=b+":"+ch+":"+v;
   if(conflicts.contains(key))return;
   Row old=rows.get(key);if(old!=null&&!old.body.equals(text)){rows.remove(key);conflicts.add(key);return;}
   if(rows.size()>=40000&&!rows.containsKey(key))throw new IllegalArgumentException("Limite de referências excedido.");
   rows.put(key,new Row(b,ch,v,text));
  }
 }
 static boolean official(MainActivity a){return TranslationCatalog.isCatalog(a.store.setting("alternate_name",""),a.store.setting("alternate_credit",""));}
 static void mainOnly(MainActivity a){
  if(official(a)){a.store.removeAlternate();a.store.settingPut("bible.reader.version","primary");}
 }
 static void show(MainActivity a,Runnable back){
  if(a.busy)return;
  mainOnly(a);
  MoreUi ui=new MoreUi(a);ui.start("translationCatalog","Minhas Bíblias","");
  LinearLayout g=ui.group("BÍBLIA PRINCIPAL");
  ui.item(g,"personal-primary","bible","Bíblia Livre","Disponível offline",()->{a.store.settingPut("bible.reader.version","primary");a.readChapter();});
  LinearLayout p=ui.group("ARQUIVOS PESSOAIS");
  if(!official(a)&&!a.store.setting("alternate_name","").isEmpty())
   ui.item(p,"personal-active","bible",a.store.setting("alternate_name",""),"Ler tradução pessoal",()->{a.store.settingPut("bible.reader.version","alternate");a.readChapter();});
  SQLiteDatabase db=a.store.getWritableDatabase();TranslationCatalog.ensure(db);
  try(Cursor c=db.rawQuery("SELECT DISTINCT pack FROM cbp_translation_pack WHERE pack LIKE 'personal.%' ORDER BY pack",null)){
   while(c.moveToNext()){
    String key=c.getString(0),name=a.store.setting(key+".name","Bíblia pessoal"),credit=a.store.setting(key+".credit","Arquivo pessoal");
    ui.item(p,"personal:"+key,"bible",name,"Ler offline",()->TranslationCatalog.use(a,key,name,credit));
   }
  }
  if(TranslationCatalog.count(db,"manual")>0)
   ui.item(p,"personal-old","bible",a.store.setting("catalog.manual.name","Tradução pessoal anterior"),"Restaurar tradução",()->TranslationCatalog.restoreManual(a,back));
  ui.item(p,"personal-pdf","library","Importar Bíblia em PDF","Identificar livros, capítulos e versículos",()->a.pick(72,"application/pdf"));
  ui.item(p,"personal-usfx","library","Importar Bíblia estruturada","Arquivo USFX ZIP",a::alternateSetup);
  a.label("Use apenas arquivos que você tem autorização para utilizar. Nenhum PDF é enviado a um servidor. A conversão depende da estrutura do arquivo.");
  a.addButton("Voltar",back);
 }
 static void importPdf(MainActivity a,Uri uri){
  if(a.busy||a.locked)return;
  String filename=a.name(uri);if(filename==null)filename="Bíblia pessoal.pdf";String suggested=filename.replaceFirst("(?i)\\.pdf$","");
  EditText name=new EditText(a);name.setSingleLine();name.setText(suggested);name.setHint("Nome da tradução");
  new AlertDialog.Builder(a).setTitle("Importar Bíblia pessoal").setMessage("Selecione apenas um PDF cujo uso você está autorizado a fazer. O processamento será no aparelho. Confira os versículos antes de instalar.").setView(name).setNegativeButton("Cancelar",null).setPositiveButton("Analisar",(d,i)->{
   String title=name.getText().toString().trim();if(title.isEmpty()||title.length()>150){a.toast("Informe um nome de até 150 caracteres.");return;}
   analyze(a,uri,title);
  }).show();
 }
 static void analyze(MainActivity a,Uri uri,String title){
  a.busy=true;ProgressDialog dialog=new ProgressDialog(a);dialog.setMessage("Identificando referências no PDF…");dialog.setCancelable(false);dialog.show();
  new Thread(()->{
   File temp=null;
   try{
    temp=File.createTempFile("personal-bible-",".pdf",a.getCacheDir());
    try(InputStream in=a.getContentResolver().openInputStream(uri);OutputStream out=new FileOutputStream(temp)){
     if(in==null)throw new IOException("Arquivo indisponível");
     byte[] buf=new byte[16384];long size=0;int n;while((n=in.read(buf))!=-1){size+=n;if(size>80L*1024*1024)throw new IOException("PDF acima de 80 MB");out.write(buf,0,n);}
    }
    PDFBoxResourceLoader.init(a);Parser parser=new Parser();int pages;
    try(PDDocument doc=PDDocument.load(temp)){
     if(doc.isEncrypted()||!doc.getCurrentAccessPermission().canExtractContent())throw new IOException("PDF protegido contra extração.");
     pages=doc.getNumberOfPages();if(pages>2000)throw new IOException("Limite de 2.000 páginas.");
     PDFTextStripper stripper=new PDFTextStripper();stripper.setSortByPosition(true);
     long chars=0;
     for(int page=1;page<=pages;page++){
      stripper.setStartPage(page);stripper.setEndPage(page);String text=stripper.getText(doc);
      chars+=text.length();if(chars>16L*1024*1024)throw new IOException("Texto acima do limite de processamento.");
      parser.page(text);
     }
    }
    final int pageCount=pages;
    a.runOnUiThread(()->{a.busy=false;dialog.dismiss();if(a.isDestroyed()||a.locked)return;review(a,title,parser,pageCount);});
   }catch(Exception e){a.runOnUiThread(()->{a.busy=false;dialog.dismiss();if(!a.isDestroyed())a.fail(e);});}
   finally{if(temp!=null)temp.delete();}
  }).start();
 }
 static void review(MainActivity a,String title,Parser parser,int pages){
  if(parser.rows.isEmpty()){new AlertDialog.Builder(a).setTitle("Não foi possível identificar os versículos").setMessage("O PDF pode ser digitalizado ou ter numeração em colunas. Nenhuma tradução foi modificada. Importe o arquivo na biblioteca para leitura normal, ou utilize um USFX ZIP autorizado.").setPositiveButton("Fechar",null).show();return;}
  ArrayList<Row> rows=new ArrayList<>(parser.rows.values());
  TreeSet<Integer> books=new TreeSet<>();for(Row r:rows)books.add(r.book);
  StringBuilder msg=new StringBuilder(pages+" páginas analisadas • "+books.size()+" livros • "+rows.size()+" referências candidatas.\nLinhas não identificadas: "+parser.skipped+". Conflitos: "+parser.conflicts.size()+".\n\nEsta conversão pode ser parcial. Confira os exemplos com seu PDF; não é uma edição validada.\n\n");
  for(int j=0;j<Math.min(8,rows.size());j++){
   Row r=rows.get(j*(rows.size()-1)/Math.max(1,Math.min(8,rows.size())-1));msg.append(r.ref()).append("\n").append(r.body).append("\n\n");
  }
  new AlertDialog.Builder(a).setTitle("Conferir importação").setMessage(msg.toString()).setNegativeButton("Cancelar",null).setPositiveButton("Salvar como pessoal",(d,i)->save(a,title,rows)).show();
 }
 static void save(MainActivity a,String title,List<Row> rows){
  if(a.busy)return;a.busy=true;String key="personal."+UUID.randomUUID();
  new Thread(()->{
   try{
    SQLiteDatabase db=a.store.getWritableDatabase();TranslationCatalog.ensure(db);db.beginTransaction();
    try(SQLiteStatement st=db.compileStatement("INSERT INTO cbp_translation_pack VALUES(?,?,?,?,?)")){
     for(Row r:rows){st.clearBindings();st.bindString(1,key);st.bindLong(2,r.book);st.bindLong(3,r.ch);st.bindString(4,""+r.v);st.bindString(5,r.body);st.executeInsert();}
     a.store.settingPut(key+".name",title);a.store.settingPut(key+".credit","Importação pessoal de PDF; texto extraído e possivelmente parcial. Conferir edição original. Identificador: "+key);db.setTransactionSuccessful();
    }finally{db.endTransaction();}
    a.runOnUiThread(()->{a.busy=false;if(!a.isDestroyed()&&!a.locked){a.toast("Bíblia pessoal salva.");show(a,a::readChapter);}});
   }catch(Exception e){a.runOnUiThread(()->{a.busy=false;if(!a.isDestroyed())a.fail(e);});}
  }).start();
 }
}
