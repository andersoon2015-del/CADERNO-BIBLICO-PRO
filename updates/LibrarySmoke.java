package br.com.cadernobiblico.pro;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.pdf.PdfDocument;
import android.net.Uri;
import android.os.Bundle;
import android.os.SystemClock;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.Callable;
import java.util.concurrent.atomic.AtomicReference;
import java.util.zip.*;

/** Runs on a clean Android emulator, exercising the actual app and SQLite store. */
public final class LibrarySmoke extends Instrumentation {
 @Override public void onCreate(Bundle args){super.onCreate(args);start();}
 private <T> T ui(Callable<T> task)throws Exception{
  AtomicReference<T> value=new AtomicReference<>();AtomicReference<Throwable> error=new AtomicReference<>();
  runOnMainSync(()->{try{value.set(task.call());}catch(Throwable t){error.set(t);}});
  if(error.get()!=null)throw new AssertionError("Main thread failure",error.get());return value.get();
 }
 private void check(boolean ok,String name){if(!ok)throw new AssertionError(name);android.util.Log.i("CBP-Smoke",name);}
 private void idle(MainActivity a)throws Exception{
  long until=SystemClock.elapsedRealtime()+120000;
  while(SystemClock.elapsedRealtime()<until){if(ui(()->!a.busy)){waitForIdleSync();return;}SystemClock.sleep(200);}
  throw new AssertionError("Import did not finish");
 }
 private MainActivity launch()throws Exception{
  Intent intent=new Intent(getTargetContext(),MainActivity.class);intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
  MainActivity a=(MainActivity)startActivitySync(intent);idle(a);check(ui(()->!a.isFinishing()),"App startup");return a;
 }
 private long importOne(MainActivity a,File file)throws Exception{
  ui(()->{a.library();a.onActivityResult(12,Activity.RESULT_OK,new Intent().setData(Uri.fromFile(file)));return null;});idle(a);
  long id=ui(()->{try(Cursor c=a.store.getReadableDatabase().rawQuery("SELECT id FROM books WHERE title=?",new String[]{file.getName()})){return c.moveToFirst()?c.getLong(0):0L;}});
  check(id>0,"Imported "+file.getName());check(ui(()->a.screen.equals("library")&&!LibrarySafety.safe()),"Grid survived import "+file.getName());return id;
 }
 @Override public void onStart(){
  Bundle result=new Bundle();
  try{
   MainActivity a=launch();check(ui(()->a.store.count()>=29000),"Bundled Bible installed");
   File txt=new File(getTargetContext().getCacheDir(),"smoke.txt");try(OutputStream o=new FileOutputStream(txt)){o.write("Synthetic local reader fixture. Not biblical text.".getBytes(StandardCharsets.UTF_8));}
   File epub=new File(getTargetContext().getCacheDir(),"smoke.epub");try(ZipOutputStream z=new ZipOutputStream(new FileOutputStream(epub))){z.putNextEntry(new ZipEntry("chapter.xhtml"));z.write("<html><body><p>Local EPUB test.</p></body></html>".getBytes(StandardCharsets.UTF_8));z.closeEntry();}
   File pdf=new File(getTargetContext().getCacheDir(),"smoke.pdf");PdfDocument doc=new PdfDocument();try{PdfDocument.Page page=doc.startPage(new PdfDocument.PageInfo.Builder(400,600,1).create());page.getCanvas().drawText("Local PDF test",30,50,new Paint());doc.finishPage(page);try(OutputStream o=new FileOutputStream(pdf)){doc.writeTo(o);}}finally{doc.close();}
   long tid=importOne(a,txt),eid=importOne(a,epub),pid=importOne(a,pdf);
   for(long id:new long[]{tid,eid,pid}){ui(()->{a.openBook(id,-1);return null;});check(ui(()->a.screen.equals(id==pid?"pdf":"reader")&&BookTools.totalPages(a.bookMeta(id,"totalPages","0"))>0),"Opened book and saved progress "+id);ui(()->{a.library();return null;});check(ui(()->!LibrarySafety.safe()),"Return to shelf");}
   ui(()->{LibrarySafety.safe(true);a.library();return null;});check(ui(()->a.screen.equals("library")),"Safe shelf opens");ui(()->{LibrarySafety.safe(false);a.library();a.finish();return null;});waitForIdleSync();
   MainActivity reopened=launch();ui(()->{reopened.library();return null;});check(ui(()->{try(Cursor c=reopened.store.getReadableDatabase().rawQuery("SELECT COUNT(*) FROM books",null)){return c.moveToFirst()&&c.getInt(0)==3&&!LibrarySafety.safe();}}),"Reopened with all three books");ui(()->{reopened.openBook(pid,-1);return null;});check(ui(()->reopened.pdf!=null&&reopened.screen.equals("pdf")),"PDF reopens");ui(()->{reopened.finish();return null;});
   result.putString("stream","\nCBP_SMOKE_OK: TXT EPUB PDF import, read, shelf recovery, restart.\n");finish(Activity.RESULT_OK,result);
  }catch(Throwable e){android.util.Log.e("CBP-Smoke","Android smoke failed",e);result.putString("stream","\nCBP_SMOKE_FAIL: "+android.util.Log.getStackTraceString(e)+"\n");finish(Activity.RESULT_CANCELED,result);}
 }
}
