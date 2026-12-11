package br.com.cadernobiblico.pro;

import android.app.AlertDialog;
import android.content.Context;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.os.Build;
import android.util.Log;
import android.view.View;
import android.widget.*;
import java.util.concurrent.atomic.AtomicBoolean;

final class LibrarySafety {
 private static final AtomicBoolean installed=new AtomicBoolean();
 private static volatile String screen="startup";
 private static volatile String operation="";
 private static SharedPreferences local;
 private static final String TAG="CBP-Diagnostic";

 static void install(Context context){
  if(!installed.compareAndSet(false,true))return;
  local=context.getApplicationContext().getSharedPreferences("local_diagnostic",Context.MODE_PRIVATE);
  Thread.UncaughtExceptionHandler previous=Thread.getDefaultUncaughtExceptionHandler();
  Thread.setDefaultUncaughtExceptionHandler((thread,error)->{
   try{record(error,"Falha não tratada: "+screen+" / "+operation,true);}catch(Throwable ignored){}
   if(previous!=null)previous.uncaughtException(thread,error);
   else{android.os.Process.killProcess(android.os.Process.myPid());System.exit(10);}
  });
 }
 static void stage(String value){screen=value;operation="";}
 static void operation(String value){operation=value;}
 static void record(Throwable error,String where,boolean fatal){
  // Local technical data only: omit exception messages, file paths, and book contents.
  StringBuilder s=new StringBuilder("Caderno Bíblico Pro 19.0.2\nAndroid API "+Build.VERSION.SDK_INT+"\n"+where+"\n"+error.getClass().getName());
  StackTraceElement[] frames=error.getStackTrace();
  for(int i=0;i<Math.min(18,frames.length);i++)s.append("\n").append(frames[i].getClassName()).append('.').append(frames[i].getMethodName()).append(':').append(frames[i].getLineNumber());
  String report=s.toString();Log.e(TAG,report);
  if(local!=null){SharedPreferences.Editor e=local.edit().putString("report",report);if(fatal)e.putBoolean("pending",true);if(where.contains("library")||where.contains("reader")||where.contains("pdf")||where.contains("importBook"))e.putBoolean("safeShelf",true);if(fatal)e.commit();else e.apply();}
 }
 static boolean safe(){return local!=null&&local.getBoolean("safeShelf",false);}
 static void safe(boolean enabled){if(local!=null)local.edit().putBoolean("safeShelf",enabled).apply();}
 static void afterStart(MainActivity a){
  if(local==null||!local.getBoolean("pending",false)||a.locked)return;
  local.edit().putBoolean("pending",false).apply();
  new AlertDialog.Builder(a).setTitle("Recuperação após fechamento").setMessage("O aplicativo guardou um diagnóstico local. Nenhum livro foi removido. Se necessário, use a biblioteca em modo seguro.").setPositiveButton("Ver diagnóstico",(d,i)->report(a)).setNegativeButton("Continuar",null).show();
 }
 static void report(MainActivity a){
  String text=local==null?"":local.getString("report","");
  if(text.isEmpty())text="Nenhum erro Java registrado. Android API "+Build.VERSION.SDK_INT+". Fechamentos nativos ou por falta de memória podem não gerar registro.";
  final String copy=text;
  new AlertDialog.Builder(a).setTitle("Diagnóstico local").setMessage(text).setPositiveButton("Copiar",(d,i)->{ClipboardManager cm=(ClipboardManager)a.getSystemService(Context.CLIPBOARD_SERVICE);if(cm!=null)cm.setPrimaryClip(ClipData.newPlainText("Diagnóstico CBP",copy));a.toast("Diagnóstico copiado. Envie se desejar.");}).setNegativeButton("Fechar",null).show();
 }
 static void open(MainActivity a,long id){
  try{operation("openBook");a.openBook(id,-1);}catch(RuntimeException e){record(e,"reader / openBook",false);a.toast("Não foi possível abrir este livro. Seus dados foram preservados.");list(a);}
 }
 static void list(MainActivity a){
  a.base("library","Modo seguro • seus livros permanecem armazenados");
  a.heading("Minha biblioteca");
  a.addButton("+ Adicionar livros",()->new AlertDialog.Builder(a).setTitle("Adicionar livros").setItems(new String[]{"Importar PDF, EPUB ou TXT","Importar vários livros","Acervo gratuito"},(d,i)->{if(i==0)a.pick(12,"*/*");else if(i==1)a.seven.pick(40);else a.resourceCatalog();}).show());
  a.addButton("Voltar à estante visual",()->{safe(false);a.library();});
  a.addButton("Copiar diagnóstico de falhas",()->report(a));
  a.addButton("Organização avançada",a::libraryLegacy);
  EditText query=a.edit("Pesquisar título","",false);
  LinearLayout results=new LinearLayout(a);results.setOrientation(1);a.content.addView(results);
  int[] offset={0};Runnable render=()->{
   results.removeAllViews();
   try(Cursor c=a.store.getReadableDatabase().rawQuery("SELECT id,title,path FROM books WHERE title LIKE ? ORDER BY title COLLATE NOCASE,id LIMIT 41 OFFSET ?",new String[]{"%"+query.getText().toString()+"%",""+offset[0]})){
    int count=0;while(c.moveToNext()&&count<40){long id=c.getLong(0);String title=c.getString(1),path=c.getString(2);LinearLayout row=new LinearLayout(a);row.setGravity(android.view.Gravity.CENTER_VERTICAL);
     Button open=a.button(title,()->open(a,id));open.setMaxLines(2);row.addView(open,new LinearLayout.LayoutParams(0,-2,1));
     Button options=a.button("⋮",()->{try{a.bookOptions(id,title,path);}catch(RuntimeException e){record(e,"library / bookOptions",false);report(a);}});options.setContentDescription("Opções do livro");row.addView(options,new LinearLayout.LayoutParams(a.dp(48),-2));results.addView(row);count++;
    }
    if(count==0)results.addView(a.text("Nenhum livro neste filtro.",16,a.NAVY));
    if(offset[0]>0)results.addView(a.button("Anteriores",()->{offset[0]=Math.max(0,offset[0]-40);listPage(a,query,results,offset);}));
    if(count==40&&!c.isAfterLast())results.addView(a.button("Mais livros",()->{offset[0]+=40;listPage(a,query,results,offset);}));
   }catch(RuntimeException e){record(e,"library / safe list",false);results.addView(a.text("Não foi possível consultar os livros. Nenhum dado foi removido. Abra o diagnóstico.",16,a.NAVY));}
  };
  a.modern.watch(query,()->{offset[0]=0;render.run();});render.run();
 }
 private static void listPage(MainActivity a,EditText query,LinearLayout results,int[] offset){
  // Rebuild only the bounded results, without reloading the activity or its data.
  results.removeAllViews();try(Cursor c=a.store.getReadableDatabase().rawQuery("SELECT id,title,path FROM books WHERE title LIKE ? ORDER BY title COLLATE NOCASE,id LIMIT 41 OFFSET ?",new String[]{"%"+query.getText().toString()+"%",""+offset[0]})){
   int count=0;while(c.moveToNext()&&count<40){long id=c.getLong(0);String title=c.getString(1);results.addView(a.button(title,()->open(a,id)));count++;}
   if(offset[0]>0)results.addView(a.button("Anteriores",()->{offset[0]=Math.max(0,offset[0]-40);listPage(a,query,results,offset);}));
   if(count==40&&!c.isAfterLast())results.addView(a.button("Mais livros",()->{offset[0]+=40;listPage(a,query,results,offset);}));
  }catch(RuntimeException e){record(e,"library / safe page",false);results.addView(a.button("Diagnóstico",()->report(a)));}
 }
}
