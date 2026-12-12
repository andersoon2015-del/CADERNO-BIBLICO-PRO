package br.com.cadernobiblico.pro;

import android.content.*;
import android.database.Cursor;
import android.graphics.Typeface;
import android.view.*;
import android.widget.*;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Daily selection from actual installed Scripture, not generated text. */
final class DailyHome {
 // Curated references in canonical book/chapter/verse coordinates, rotated by local date.
 static final int[][] PASSAGES={
  {18,23,1},{19,3,5},{42,14,27},{22,41,10},{49,4,6},{44,8,28},{18,46,1},{39,5,16},
  {57,11,1},{18,119,105},{5,1,9},{60,5,7},{22,40,31},{42,15,5},{19,16,3},{44,12,2},
  {49,4,13},{18,121,2},{39,11,28},{62,4,19},{47,5,22},{50,3,23},{18,37,5},{42,3,16},
  {58,1,5},{18,34,8},{44,15,13},{48,6,10},{23,29,11},{18,27,1},{46,12,9},{39,6,33},
  {18,51,10},{49,4,8},{51,5,16},{51,5,17},{51,5,18},{18,100,4},{42,8,12},{19,4,23},
  {18,90,12},{18,91,1},{22,26,3},{58,1,22},{57,4,16},{18,19,14},{45,13,13},{18,145,18},
  {41,6,31},{39,5,9},{50,3,16},{59,3,15},{18,103,2},{24,3,23},{18,133,1},{18,139,14},
  {18,32,8},{44,5,1},{18,62,1},{48,4,32},{18,118,24},{22,55,6},{44,12,12},{18,40,1}
 };
 static final class Verse {
  final int book,chapter; final String verse,body,version,credit;final boolean alternate;
  Verse(int b,int c,String v,String t,String n,String credit,boolean alt){book=b;chapter=c;verse=v;body=t;version=n;this.credit=credit;alternate=alt;}
  String reference(){return Bible.NAMES[book]+" "+chapter+":"+verse;}
 }
 static int index(LocalDate day){return Math.floorMod(day.toEpochDay(),PASSAGES.length);}
 static Verse find(MainActivity a,LocalDate day){
  String other=a.store.setting("alternate_name","");
  boolean alternate=!other.isEmpty()&&"alternate".equals(a.store.setting("bible.reader.version","primary"));
  for(int step=0;step<PASSAGES.length;step++){
   int[] ref=PASSAGES[(index(day)+step)%PASSAGES.length];
   Verse v=alternate?read(a,"alternate",ref,other,a.store.setting("alternate_credit",""),true):null;
   if(v==null)v=read(a,"verses",ref,"Bíblia Livre",Bible.CREDIT,false);
   if(v!=null)return v;
  }return null;
 }
 static Verse read(MainActivity a,String table,int[] ref,String name,String credit,boolean alt){
  try(Cursor c=a.store.getReadableDatabase().rawQuery("SELECT body FROM "+table+" WHERE book=? AND chapter=? AND verse=? LIMIT 1",new String[]{""+ref[0],""+ref[1],""+ref[2]})){if(c.moveToFirst()&&!c.isNull(0))return new Verse(ref[0],ref[1],""+ref[2],c.getString(0),name,credit,alt);}
  return null;
 }
 static void open(MainActivity a,Verse v){
  a.store.settingPut("bible.reader.version",v.alternate?"alternate":"primary");
  a.book=v.book;a.chapter=v.chapter;a.readChapter(v.verse);
 }
 static void render(MainActivity a){
  LocalDate day=LocalDate.now();
  a.heading("Início");
  LinearLayout card=a.panel(a.surface());card.setTag("daily-verse-card");card.setPadding(a.dp(18),a.dp(16),a.dp(18),a.dp(16));
  TextView label=a.text("Versículo do dia",18,a.NAVY);label.setTypeface(null,Typeface.BOLD);card.addView(label);
  TextView date=a.text(day.format(DateTimeFormatter.ofPattern("d 'de' MMMM",new Locale("pt","BR"))),13,a.NAVY);date.setAlpha(.65f);card.addView(date);
  Verse v=find(a,day);
  if(v!=null){
   TextView body=a.text(v.body,23,a.NAVY);body.setTypeface(Typeface.SERIF);body.setLineSpacing(a.dp(5),1.12f);body.setPadding(0,a.dp(18),0,a.dp(12));body.setTag("daily-verse-body");card.addView(body);
   TextView ref=a.text(v.reference()+" · "+v.version,14,a.NAVY);ref.setTypeface(null,Typeface.BOLD);ref.setTag("daily-verse-reference");card.addView(ref);
   LinearLayout row=new LinearLayout(a);row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(0,a.dp(12),0,0);
   Button read=a.modern.compactTab("Ler capítulo",()->open(a,v));a.modern.styleTab(read,true);read.setTag("daily-open-chapter");row.addView(read,new LinearLayout.LayoutParams(0,a.dp(44),1));
   Button share=a.modern.compactTab("Compartilhar",()->a.startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,BibleReading.quote(v.reference(),v.version,v.body,v.credit)),"Compartilhar versículo")));a.modern.styleTab(share,false);row.addView(share,new LinearLayout.LayoutParams(0,a.dp(44),1));card.addView(row);
  }else{
   card.addView(a.text("Prepare a Bíblia para receber seu versículo diário.",17,a.NAVY));
   if(!a.busy)card.addView(a.button("Preparar Bíblia",a::bibleInstallOptions));
  }
  a.content.addView(card,a.cardParams());
  // While the home is visible, refresh if midnight passes; the task stops with the view.
  card.postDelayed(new Runnable(){public void run(){if(!card.isAttachedToWindow()||!a.screen.equals("home")||a.isDestroyed()||a.locked)return;if(!LocalDate.now().equals(day)&&!a.busy)a.home();else card.postDelayed(this,60000);}},60000);
  a.homeDay=day.toString();
  boolean continuing=false;
  try(Cursor c=a.store.getReadableDatabase().rawQuery("SELECT h.book,h.chapter FROM history h WHERE EXISTS(SELECT 1 FROM verses v WHERE v.book=h.book AND v.chapter=h.chapter) ORDER BY h.updated DESC,h.rowid DESC LIMIT 1",null)){
   if(c.moveToFirst()){int b=c.getInt(0),ch=c.getInt(1);if(b>=0&&b<Bible.NAMES.length&&ch>0){a.section("CONTINUAR");continuing=true;a.dashboardLink("bible",Bible.NAMES[b]+" "+ch+" · última leitura",()->{a.book=b;a.chapter=ch;a.readChapter();});}}
  }
  try(Cursor c=a.store.getReadableDatabase().rawQuery("SELECT id,title FROM notes WHERE "+Store.ACTIVE+" ORDER BY updated DESC,id DESC LIMIT 1",null)){
   if(c.moveToFirst()){long id=c.getLong(0);String name=c.getString(1);if(!continuing)a.section("CONTINUAR");a.dashboardLink("notes",name==null||name.trim().isEmpty()?"Retomar última pregação":name,()->a.openSermon(id));}
  }
  a.section("PARA HOJE");
  a.dashboardLink("plan","Devocional",a.ten::daily);
  a.dashboardLink("plan","Plano de leitura",a::readingPlan);
  a.dashboardLink("contextSearch","Pesquisar",a::contextualSearch);
 }
}
