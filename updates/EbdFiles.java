package br.com.cadernobiblico.pro;

import android.app.AlertDialog;
import android.content.*;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.net.Uri;
import android.widget.*;
import java.io.*;
import java.util.*;

/** A lesson owns its local attachments; documents are not listed as library books. */
final class EbdFiles {
 static final long MAX=100L*1024*1024;
 static final Set<String> TYPES=new HashSet<>(Arrays.asList("pdf","ppt","pptx","doc","docx","txt","png","jpg","jpeg","webp","mp3","m4a","wav"));
 static void ensure(SQLiteDatabase db){db.execSQL("CREATE TABLE IF NOT EXISTS ebd_files(id INTEGER PRIMARY KEY,lesson_key TEXT NOT NULL,title TEXT NOT NULL,path TEXT NOT NULL,kind TEXT NOT NULL)");}
 static File dir(Context c)throws IOException{File d=new File(c.getFilesDir(),"ebd_files");if(!d.isDirectory()&&!d.mkdirs())throw new IOException("Pasta de anexos indisponível");return d;}
 static String entry(long id,String kind)throws IOException{if(id<=0||!TYPES.contains(kind))throw new IOException("Anexo inválido");return "ebd_files/"+id+"."+kind;}
 static String mime(String kind){switch(kind){case "pdf":return "application/pdf";case "ppt":return "application/vnd.ms-powerpoint";case "pptx":return "application/vnd.openxmlformats-officedocument.presentationml.presentation";case "doc":return "application/msword";case "docx":return "application/vnd.openxmlformats-officedocument.wordprocessingml.document";case "txt":return "text/plain";case "png":return "image/png";case "jpg":case "jpeg":return "image/jpeg";case "webp":return "image/webp";case "mp3":return "audio/mpeg";case "m4a":return "audio/mp4";case "wav":return "audio/wav";default:return "application/octet-stream";}}
 static String clean(String name){if(name==null)return "arquivo";String n=name.replaceAll("[\\p{Cntrl}/\\\\]","_").trim();return n.length()>180?n.substring(n.length()-180):n;}
 static int count(MainActivity a,String lesson){SQLiteDatabase db=a.store.getWritableDatabase();ensure(db);return (int)android.database.DatabaseUtils.longForQuery(db,"SELECT count(*) FROM ebd_files WHERE lesson_key=?",new String[]{lesson});}
 static void show(MainActivity a,StudySix.Item item){
  DetailUi ui=new DetailUi(a);LinearLayout group=ui.group(a.content,"Materiais da aula");SQLiteDatabase db=a.store.getWritableDatabase();ensure(db);int n=0;
  try(Cursor c=db.rawQuery("SELECT id,title,kind FROM ebd_files WHERE lesson_key=? ORDER BY id",new String[]{item.key})){while(c.moveToNext()){n++;long id=c.getLong(0);String title=c.getString(1),kind=c.getString(2);ui.row(group,"folder",title,kind.toUpperCase(Locale.ROOT),()->options(a,item,id,title,kind));}}
  if(n==0)ui.caption(group,"Nenhum material anexado.");
  Button add=a.button("Anexar arquivo",()->{a.pendingLesson=item.key;a.pick(73,"*/*");});ui.primary(add);group.addView(add,a.cardParams());
  ui.caption(a.content,"PDF, PowerPoint, Word, imagens e áudio. Arquivos ficam no aparelho; a abertura usa um leitor compatível instalado.");
 }
 static void reopen(MainActivity a,String lesson){for(StudySix.Item item:a.six.all())if(item.key.equals(lesson)){a.six.open(item);return;}a.six.records(StudySixTools.TYPES[2]);}
 static void attach(MainActivity a,Uri uri){String lesson=a.pendingLesson;a.pendingLesson=null;if(lesson==null||!isLesson(a.store,lesson)){a.toast("Abra uma aula e selecione o arquivo novamente.");return;}
  String title=clean(a.name(uri));int dot=title.lastIndexOf('.');String kind=dot<0?"":title.substring(dot+1).toLowerCase(Locale.ROOT);
  if(!TYPES.contains(kind)){a.toast("Formato não aceito. Selecione PDF, PPTX, DOCX, imagem ou áudio.");return;}
  a.plus.work("Anexando material…",()->{
   File target=new File(dir(a),UUID.randomUUID()+"."+kind);boolean saved=false;try{
    try(InputStream in=a.getContentResolver().openInputStream(uri);OutputStream out=new FileOutputStream(target)){if(in==null)throw new IOException("Arquivo indisponível");byte[] b=new byte[32768];long total=0;int n;while((n=in.read(b))!=-1){if((total+=n)>MAX)throw new IOException("Anexo acima de 100 MB");out.write(b,0,n);}if(total==0)throw new IOException("Arquivo vazio");}
    SQLiteDatabase db=a.store.getWritableDatabase();ensure(db);if(!isLesson(a.store,lesson))throw new IOException("Aula indisponível");
    ContentValues v=new ContentValues();v.put("lesson_key",lesson);v.put("title",title);v.put("path",target.getAbsolutePath());v.put("kind",kind);db.insertOrThrow("ebd_files",null,v);saved=true;
   }finally{if(!saved)target.delete();}return "Material anexado.";
  },msg->{a.toast(msg);reopen(a,lesson);});
 }
 static boolean isLesson(Store store,String lesson){try{return StudySixTools.TYPES[2].equals(new org.json.JSONObject(store.setting(lesson,"")).optString("type"));}catch(Exception e){return false;}}
 static void options(MainActivity a,StudySix.Item item,long id,String title,String kind){new AlertDialog.Builder(a).setTitle(title).setItems(new String[]{"Abrir arquivo","Compartilhar arquivo","Remover anexo"},(d,i)->{if(i==2){new AlertDialog.Builder(a).setMessage("Remover este material da aula?").setNegativeButton("Cancelar",null).setPositiveButton("Remover",(dialog,w)->{remove(a,id);reopen(a,item.key);}).show();return;}Uri uri=Uri.parse("content://"+a.getPackageName()+".ebd/"+id);Intent intent=i==0?new Intent(Intent.ACTION_VIEW).setDataAndType(uri,mime(kind)):new Intent(Intent.ACTION_SEND).setType(mime(kind)).putExtra(Intent.EXTRA_STREAM,uri);intent.setClipData(ClipData.newRawUri(title,uri));intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);try{a.startActivity(Intent.createChooser(intent,i==0?"Abrir material":"Compartilhar material"));}catch(ActivityNotFoundException e){a.toast("Instale um leitor compatível com este arquivo.");}}).show();}
 static void remove(MainActivity a,long id){SQLiteDatabase db=a.store.getWritableDatabase();ensure(db);String path=null;try(Cursor c=db.rawQuery("SELECT path FROM ebd_files WHERE id=?",new String[]{""+id})){if(c.moveToFirst())path=c.getString(0);}db.delete("ebd_files","id=?",new String[]{""+id});if(path!=null)try{File f=new File(path);if(dir(a).getCanonicalFile().equals(f.getCanonicalFile().getParentFile()))f.delete();}catch(IOException ignored){}}
 static void removeLesson(MainActivity a,String lesson){SQLiteDatabase db=a.store.getWritableDatabase();ensure(db);ArrayList<Long> ids=new ArrayList<>();try(Cursor c=db.rawQuery("SELECT id FROM ebd_files WHERE lesson_key=?",new String[]{lesson})){while(c.moveToNext())ids.add(c.getLong(0));}for(long id:ids)remove(a,id);}
}
