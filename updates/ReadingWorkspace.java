package br.com.cadernobiblico.pro;

import android.app.*;
import android.content.res.ColorStateList;
import android.database.Cursor;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.view.*;
import android.widget.*;
import java.util.*;

/** A quieter 30-reading plan and notebook, retaining the original database. */
final class ReadingWorkspace {
 final MainActivity a;final boolean dark;final int ink,muted,surface,accent,line;
 ReadingWorkspace(MainActivity a){this.a=a;dark=a.privacy.getBoolean("dark",false);ink=dark?0xffedf1f1:0xff243137;muted=dark?0xffb5bfc2:0xff657277;surface=dark?0xff24292b:0xffffffff;accent=dark?0xff8bb7bf:0xff203743;line=dark?0xff414b4e:0xffdfe4e5;}
 int dp(int n){return a.dp(n);}
 LinearLayout col(){LinearLayout l=new LinearLayout(a);l.setOrientation(1);return l;}
 TextView text(String value,int size,int color,boolean bold){TextView t=a.text(value,size,color);if(bold)t.setTypeface(null,Typeface.BOLD);return t;}
 LinearLayout card(LinearLayout host){LinearLayout c=col();c.setBackground(SermonWorkspace.surface(a,surface,line,16));c.setPadding(dp(14),dp(14),dp(14),dp(14));host.addView(c,a.cardParams());return c;}
 void caption(LinearLayout host,String value){TextView t=text(value,13,muted,false);t.setPadding(0,dp(4),0,dp(6));host.addView(t);}
 static int next(long mask){for(int i=0;i<ReadingPlan.READINGS.length;i++)if(!ReadingPlan.done(mask,i))return i;return -1;}
 void plan(){
  a.base("plan","");a.heading("Plano de leitura");
  LinearLayout summary=card(a.content);summary.setTag("plan-summary");summary.addView(text("30 leituras bíblicas",20,ink,true));caption(summary,"Seleção de passagens para ler no seu ritmo.");
  TextView status=text("",15,ink,true);status.setTag("plan-count");summary.addView(status);
  ProgressBar progress=new ProgressBar(a,null,android.R.attr.progressBarStyleHorizontal);progress.setMax(ReadingPlan.READINGS.length);progress.setProgressTintList(ColorStateList.valueOf(accent));LinearLayout.LayoutParams pp=new LinearLayout.LayoutParams(-1,dp(8));pp.setMargins(0,dp(10),0,dp(10));summary.addView(progress,pp);
  LinearLayout upcoming=card(a.content);upcoming.setTag("plan-next");LinearLayout schedule=col();a.content.addView(schedule);
  Runnable[] render={null};
  render[0]=()->{
   long mask=a.store.plan();int count=ReadingPlan.completed(mask),idx=next(mask);status.setText(count+" de "+ReadingPlan.READINGS.length+" concluídas · "+Math.round(100f*count/ReadingPlan.READINGS.length)+"%");progress.setProgress(count);
   upcoming.removeAllViews();upcoming.addView(text(idx<0?"Plano concluído":"Próxima leitura",14,muted,true));
   if(idx<0){caption(upcoming,"Todas as passagens foram marcadas como lidas.");}
   else{
    TextView reference=text(ReadingPlan.READINGS[idx],24,ink,true);reference.setTypeface(Typeface.SERIF,Typeface.BOLD);upcoming.addView(reference);caption(upcoming,"Dia "+(idx+1));
    Button read=a.modern.compactTab("Ler passagem",()->read(idx));read.setTag("plan-read-next");SermonWorkspace.styleAction(a,read,R.drawable.sermon_book,true,false);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,dp(52));p.topMargin=dp(8);upcoming.addView(read,p);
   }
   schedule.removeAllViews();for(int week=0;week<5;week++){
    int first=week*7,end=Math.min(first+7,ReadingPlan.READINGS.length);if(first>=end)break;
    int completed=0;for(int i=first;i<end;i++)if(ReadingPlan.done(mask,i))completed++;
    TextView section=text("Semana "+(week+1)+" · "+completed+"/"+(end-first),14,muted,true);section.setPadding(dp(4),dp(16),0,dp(6));schedule.addView(section);
    LinearLayout group=card(schedule);group.setPadding(dp(12),0,dp(12),0);
    for(int i=first;i<end;i++){
     final int day=i;boolean done=ReadingPlan.done(mask,i);
     if(i>first){View divider=new View(a);divider.setBackgroundColor(line);group.addView(divider,new LinearLayout.LayoutParams(-1,dp(1)));}
     LinearLayout row=new LinearLayout(a);row.setGravity(Gravity.CENTER_VERTICAL);row.setMinimumHeight(dp(62));row.setTag("plan-day:"+i);
     LinearLayout words=col();words.setPadding(dp(4),dp(10),dp(8),dp(10));words.addView(text("Dia "+(i+1),12,muted,false));words.addView(text(ReadingPlan.READINGS[i],16,ink,true));row.addView(words,new LinearLayout.LayoutParams(0,-2,1));words.setFocusable(true);words.setContentDescription("Ler "+ReadingPlan.READINGS[i]);words.setOnClickListener(v->read(day));
     CheckBox check=new CheckBox(a);check.setTag("plan-complete:"+i);check.setContentDescription((done?"Desmarcar ":"Marcar como lida ")+ReadingPlan.READINGS[i]);check.setChecked(done);check.setButtonTintList(ColorStateList.valueOf(accent));row.addView(check,new LinearLayout.LayoutParams(dp(48),dp(48)));
     check.setOnCheckedChangeListener((v,on)->{a.store.settingPut("reading_plan",""+ReadingPlan.set(a.store.plan(),day,on));int y=a.content.getParent() instanceof ScrollView?((ScrollView)a.content.getParent()).getScrollY():0;render[0].run();if(a.content.getParent() instanceof ScrollView){ScrollView sc=(ScrollView)a.content.getParent();sc.post(()->sc.scrollTo(0,y));}});group.addView(row);
    }
   }
  };render[0].run();
  TextView reset=text("Reiniciar progresso",14,muted,true);reset.setPadding(dp(8),dp(16),dp(8),dp(16));reset.setMinHeight(dp(48));reset.setOnClickListener(v->new AlertDialog.Builder(a).setTitle("Reiniciar plano?").setMessage("Somente as marcações destas 30 leituras serão apagadas.").setNegativeButton("Cancelar",null).setPositiveButton("Reiniciar",(d,i)->{a.store.settingPut("reading_plan","0");render[0].run();}).show());a.content.addView(reset);
 }
 void read(int day){
  List<References.Ref> refs=References.find(ReadingPlan.READINGS[day]);if(refs.size()!=1){a.toast("Referência indisponível.");return;}References.Ref r=refs.get(0);
  if(!StudyFlow.exists(a,r)){a.toast("Instale a Bíblia Livre para ler esta passagem.");return;}
  String old=a.store.setting("bible.reader.version","primary");a.base("planReading","");a.heading(ReadingPlan.READINGS[day]);caption(a.content,"Dia "+(day+1)+" · Bíblia Livre");
  LinearLayout passage=card(a.content);TextView body=text(a.five.passage(r),21,ink,false);body.setTypeface(Typeface.SERIF);body.setLineSpacing(dp(5),1.15f);body.setTextIsSelectable(true);passage.addView(body);caption(a.content,Bible.CREDIT);
  LinearLayout actions=new LinearLayout(a);Button back=a.modern.compactTab("Voltar ao plano",()->plan()),done=a.modern.compactTab(ReadingPlan.done(a.store.plan(),day)?"Concluída":"Marcar como lida",()->{a.store.settingPut("reading_plan",""+ReadingPlan.set(a.store.plan(),day,true));plan();});done.setTag("plan-mark-read");SermonWorkspace.pair(a,actions,back,done,0,R.drawable.product_check,true,false);SermonWorkspace.footer(a,actions);a.root.addView(actions,new LinearLayout.LayoutParams(-1,-2));
 }
 static final class Note {final int b,ch;final String verse,body;Note(int b,int ch,String v,String t){this.b=b;this.ch=ch;verse=v;body=t;}String ref(){return Bible.NAMES[b]+" "+ch+":"+verse;}}
 final ArrayList<Note> notes=new ArrayList<>();String filter="";int index=0;
 void notebook(){
  a.base("verseNotes","");a.heading("Minhas anotações");
  EditText search=new EditText(a);search.setSingleLine(true);search.setHint("Buscar anotação ou passagem");search.setText(filter);a.modern.styleSearch(search);a.content.addView(search,new LinearLayout.LayoutParams(-1,dp(48)));
  LinearLayout list=col();a.content.addView(list);
  Runnable render=()->{filter=search.getText().toString();notes.clear();list.removeAllViews();
   try(Cursor c=a.store.getReadableDatabase().rawQuery("SELECT book,chapter,verse,body FROM verse_notes ORDER BY updated DESC",null)){while(c.moveToNext()){Note n=new Note(c.getInt(0),c.getInt(1),c.getString(2),c.getString(3));if(Organizer.fold(n.ref()+" "+n.body).contains(Organizer.fold(filter)))notes.add(n);}}
   if(notes.isEmpty()){caption(list,"Suas anotações de versículos aparecem aqui. Para criar uma, toque em um versículo na Bíblia.");return;}
   caption(list,notes.size()+" "+(notes.size()==1?"anotação":"anotações"));
   for(int i=0;i<notes.size();i++){final int at=i;Note n=notes.get(i);LinearLayout item=card(list);item.setTag("notebook-note:"+i);item.addView(text(n.ref(),17,ink,true));TextView excerpt=text(n.body,16,ink,false);excerpt.setMaxLines(3);excerpt.setEllipsize(TextUtils.TruncateAt.END);excerpt.setPadding(0,dp(8),0,dp(2));item.addView(excerpt);item.setFocusable(true);item.setOnClickListener(v->{index=at;detail();});}
  };a.modern.watch(search,render);render.run();a.content.setFocusableInTouchMode(true);a.content.requestFocus();
 }
 void detail(){
  if(notes.isEmpty()){notebook();return;}index=Math.max(0,Math.min(notes.size()-1,index));Note n=notes.get(index);
  a.base("notebookDetail","");a.heading(n.ref());caption(a.content,"Anotação "+(index+1)+" de "+notes.size());
  LinearLayout page=card(a.content);TextView body=text(n.body,19,ink,false);body.setTypeface(Typeface.SERIF);body.setLineSpacing(dp(5),1.15f);body.setTextIsSelectable(true);page.addView(body);
  LinearLayout buttons=new LinearLayout(a);Button edit=a.modern.compactTab("Editar",()->editor(a,n.b,n.ch,n.verse,()->notebook())),read=a.modern.compactTab("Abrir versículo",()->{a.notebookReader=true;a.book=n.b;a.chapter=n.ch;a.readChapter(n.verse);});SermonWorkspace.pair(a,buttons,edit,read,R.drawable.product_pen,R.drawable.sermon_book,true,false);a.content.addView(buttons);
  LinearLayout footer=new LinearLayout(a);Button prev=a.modern.compactTab("Anterior",()->{index--;detail();}),next=a.modern.compactTab("Próxima",()->{index++;detail();});SermonWorkspace.pair(a,footer,prev,next,R.drawable.reader_left,R.drawable.reader_right,false,false);prev.setEnabled(index>0);next.setEnabled(index+1<notes.size());prev.setAlpha(index>0?1f:.45f);next.setAlpha(index+1<notes.size()?1f:.45f);a.root.addView(footer,new LinearLayout.LayoutParams(-1,-2));
 }
 static void editor(MainActivity a,int b,int ch,String verse,Runnable after){
  ReadingWorkspace ui=new ReadingWorkspace(a);LinearLayout form=ui.col();form.setPadding(ui.dp(20),ui.dp(8),ui.dp(20),ui.dp(8));
  EditText input=new EditText(a);input.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE|android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);input.setGravity(Gravity.TOP|Gravity.START);input.setTextColor(ui.ink);input.setTextSize(18);input.setMinHeight(ui.dp(200));input.setPadding(ui.dp(14),ui.dp(14),ui.dp(14),ui.dp(14));input.setBackground(SermonWorkspace.surface(a,ui.surface,ui.line,14));input.setHint("Escreva sua anotação…");input.setText(a.store.verseNote(b,ch,verse));form.addView(input,new LinearLayout.LayoutParams(-1,-2));
  ScrollView scroll=new ScrollView(a);scroll.addView(form);
  AlertDialog dialog=new AlertDialog.Builder(a).setTitle(Bible.NAMES[b]+" "+ch+":"+verse).setView(scroll).setNegativeButton("Cancelar",null).setPositiveButton("Salvar",null).setNeutralButton("Excluir",(d,i)->new AlertDialog.Builder(a).setTitle("Excluir anotação?").setNegativeButton("Cancelar",null).setPositiveButton("Excluir",(q,j)->{a.store.saveVerseNote(b,ch,verse,"");after.run();}).show()).create();
  dialog.setOnShowListener(d->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{String value=input.getText().toString();if(value.length()>20000){input.setError("Máximo de 20 mil caracteres.");return;}if(value.trim().isEmpty()){input.setError("Escreva uma anotação ou escolha excluir.");return;}a.store.saveVerseNote(b,ch,verse,value);dialog.dismiss();after.run();}));dialog.show();
 }
}
