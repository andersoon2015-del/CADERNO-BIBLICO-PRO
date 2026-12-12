package br.com.cadernobiblico.pro;
import android.app.*;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.SystemClock;
import android.text.*;
import android.text.style.StyleSpan;
import android.view.*;
import android.widget.*;
import java.util.*;

/** A clean, continuous sermon reading surface with secondary actions in one menu. */
final class SermonView {
 static void notes(MainActivity a){
  a.base("notes","");
  LinearLayout header=new LinearLayout(a);header.setGravity(Gravity.CENTER_VERTICAL);
  a.modern.title("Pregações",header);TextView more=a.modern.more(header,"Opções de pregações",()->{});
  String[] statuses={"Todas","Favoritas","Rascunhos","Finalizadas"};int[] status={0};String[] folder={null};
  EditText q=new EditText(a);q.setSingleLine(true);q.setTextColor(a.NAVY);q.setHintTextColor(a.privacy.getBoolean("dark",false)?Color.LTGRAY:Color.DKGRAY);q.setHint("Buscar pregação");q.setTextSize(16);
  LinearLayout results=new LinearLayout(a);results.setOrientation(1);results.setTag("sermon-list");
  Runnable render=()->{
   results.removeAllViews();
   try(Cursor c=a.store.getReadableDatabase().rawQuery("SELECT n.id,n.title,n.body,n.outline,COALESCE(m.folder,''),COALESCE(m.tags,''),COALESCE(m.status,'Rascunho'),COALESCE(m.favorite,0) FROM notes n LEFT JOIN sermon_meta m ON n.id=m.note_id WHERE COALESCE(m.trashed,0)=0 ORDER BY n.updated DESC",null)){
    while(c.moveToNext()){
     long id=c.getLong(0);String t=c.getString(1),f=c.getString(4),tags=c.getString(5),state=c.getString(6);boolean fav=c.getInt(7)==1;
     if((status[0]==1&&!fav)||(status[0]==2&&!state.equals("Rascunho"))||(status[0]==3&&!state.equals("Finalizada"))||(folder[0]!=null&&!folder[0].equals(f)))continue;
     if(!SermonTools.match(q.getText().toString(),t,c.getString(2),c.getString(3),f,tags))continue;
     LinearLayout item=a.panel(a.surface());item.setTag("sermon:"+id);TextView title=a.text((fav?"★ ":"")+(t.trim().isEmpty()?"Sem título":t),19,a.NAVY);title.setTypeface(null,Typeface.BOLD);item.addView(title);
     TextView caption=a.text(state+(f.isEmpty()?"":" · "+f),13,a.NAVY);caption.setAlpha(.7f);item.addView(caption);
     item.setOnClickListener(v->a.openSermon(id));item.setFocusable(true);results.addView(item,a.cardParams());
    }
   }
   if(results.getChildCount()==0)results.addView(a.text("Nenhuma pregação encontrada.",15,a.NAVY));
  };
  more.setOnClickListener(v->a.modern.menu(more,new String[]{"Importar pregação","Novo esboço por modelo","Esboço guiado","Filtrar por situação","Filtrar por pasta","Histórico de mensagens pregadas","Gravações","Recuperar última edição","Lixeira"},new Runnable[]{
   ()->a.pick(11,"*/*"),()->new AlertDialog.Builder(a).setTitle("Modelo").setItems(SermonTools.TYPES,(d,i)->a.editor(0,"",SermonTools.template(i),"")).show(),
   ()->a.editor(0,"","Tema: \nTexto base: \n\nIntrodução: \n\nContexto: \n\nTópico 1: \n\nTópico 2: \n\nAplicação: \n\nConclusão: ",""),
   ()->new AlertDialog.Builder(a).setTitle("Situação").setSingleChoiceItems(statuses,status[0],(d,i)->{status[0]=i;d.dismiss();render.run();}).setNegativeButton("Cancelar",null).show(),
   ()->{ArrayList<String> folders=new ArrayList<>();folders.add("Todas as pastas");folders.add("Sem pasta");try(Cursor c=a.store.getReadableDatabase().rawQuery("SELECT DISTINCT folder FROM sermon_meta WHERE trashed=0 AND folder<>'' ORDER BY folder COLLATE NOCASE",null)){while(c.moveToNext())folders.add(c.getString(0));}new AlertDialog.Builder(a).setTitle("Pasta").setItems(folders.toArray(new String[0]),(d,i)->{folder[0]=i==0?null:i==1?"":folders.get(i);render.run();}).setNegativeButton("Cancelar",null).show();},
   ()->a.sermonEvents(0),()->a.audio.open(0),a.ten::recover,a::sermonTrash
  }));
  a.content.addView(header);a.modern.styleSearch(q);a.content.addView(q,new LinearLayout.LayoutParams(-1,a.dp(48)));a.content.addView(results,new LinearLayout.LayoutParams(-1,-2));a.modern.watch(q,render);render.run();a.modern.sermonAdd();
 }
 // Map real PDF bold spans to the whitespace-normalized outline. If the outline
 // has been substantially edited, do not guess offsets or mark unrelated words.
 static SpannableString styled(MainActivity a,long id,String original,String text){
  SpannableString out=new SpannableString(text);
  List<RichDocument.Mark> marks=StudyNine.marks(original,a.store.setting("four.rich."+id,""));
  StringBuilder left=new StringBuilder(),right=new StringBuilder();int[] source=new int[original.length()],target=new int[text.length()];
  int n=0,m=0;for(int i=0;i<original.length();i++)if(!Character.isWhitespace(original.charAt(i))){left.append(original.charAt(i));source[n++]=i;}
  for(int i=0;i<text.length();i++)if(!Character.isWhitespace(text.charAt(i))){right.append(text.charAt(i));target[m++]=i;}
  if(left.toString().equals(right.toString())){
   for(RichDocument.Mark mark:marks){if(!"Negrito".equals(mark.kind))continue;int start=Arrays.binarySearch(source,0,n,mark.start),end=Arrays.binarySearch(source,0,n,mark.end);if(start<0)start=-start-1;if(end<0)end=-end-1;if(start<end&&end<=m)out.setSpan(new StyleSpan(Typeface.BOLD),target[start],target[end-1]+1,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);}
  }else{
   for(RichDocument.Mark mark:marks){if(!"Negrito".equals(mark.kind)||mark.start<0||mark.end>original.length()||mark.start>=mark.end)continue;String part=original.substring(mark.start,mark.end).trim();if(part.length()<4)continue;int at=text.indexOf(part);if(at>=0&&text.indexOf(part,at+part.length())<0)out.setSpan(new StyleSpan(Typeface.BOLD),at,at+part.length(),Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);}
  }
  // Existing explicit section headings can also be visually distinguished.
  int offset=0;for(String line:text.split("\n",-1)){if(!line.trim().isEmpty()&&Organizer.layoutHeading(line.trim()))out.setSpan(new StyleSpan(Typeface.BOLD),offset,offset+line.length(),Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);offset+=line.length()+1;}
  return out;
 }
 static void show(MainActivity a,String title,String text){
  long id=a.noteId;String original=a.bodyEdit.getText().toString(),outline=a.outlineEdit.getText().toString();
  a.base("pulpit","");a.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
  a.root.removeAllViews();a.root.setPadding(a.dp(12),a.dp(4),a.dp(12),a.dp(8));
  boolean[] dark={a.privacy.getBoolean("pulpit.dark",false)};
  int[] ink={dark[0]?0xffeeeeee:0xff202224};
  LinearLayout header=new LinearLayout(a);header.setGravity(Gravity.CENTER_VERTICAL);header.setTag("pulpit-clean-header");
  ImageView back=new ImageView(a);back.setImageResource(R.drawable.reader_left);back.setColorFilter(ink[0]);back.setPadding(a.dp(10),a.dp(10),a.dp(10),a.dp(10));back.setContentDescription("Voltar ao editor");back.setOnClickListener(v->a.editor(id,title,original,outline));header.addView(back,new LinearLayout.LayoutParams(a.dp(44),a.dp(48)));
  TextView name=a.text(title.trim().isEmpty()?"Pregação":title,16,ink[0]);name.setSingleLine(true);name.setEllipsize(TextUtils.TruncateAt.END);name.setTypeface(null,Typeface.BOLD);header.addView(name,new LinearLayout.LayoutParams(0,-2,1));
  ImageView more=new ImageView(a);more.setImageResource(R.drawable.reader_more);more.setColorFilter(ink[0]);more.setPadding(a.dp(10),a.dp(10),a.dp(10),a.dp(10));more.setContentDescription("Opções de leitura");header.addView(more,new LinearLayout.LayoutParams(a.dp(44),a.dp(48)));
  a.root.addView(header,new LinearLayout.LayoutParams(-1,-2));
  Chronometer timer=new Chronometer(a);timer.setTextSize(15);timer.setGravity(Gravity.CENTER);timer.setTextColor(ink[0]);timer.setVisibility(View.GONE);a.root.addView(timer,new LinearLayout.LayoutParams(-1,-2));
  ScrollView scroll=new ScrollView(a);scroll.setFillViewport(true);scroll.setVerticalScrollBarEnabled(false);scroll.setTag("pulpit-clean-scroll");a.root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
  LinearLayout body=new LinearLayout(a);body.setOrientation(1);body.setPadding(a.dp(8),a.dp(8),a.dp(8),a.dp(24));scroll.addView(body,new ScrollView.LayoutParams(-1,-2));a.content=body;
  TextView reading=new TextView(a);reading.setTag("pulpit-clean-text");reading.setText(styled(a,id,original,text));reading.setTypeface(Typeface.SERIF);reading.setTextSize(StudyFifteenTools.font(a.privacy.getInt("pulpit.font",24)));reading.setLineSpacing(a.dp(8),1.15f);reading.setTextIsSelectable(true);body.addView(reading,new LinearLayout.LayoutParams(-1,-2));
  Runnable theme=()->{int color=dark[0]?0xffeeeeee:0xff202224;reading.setTextColor(color);name.setTextColor(color);timer.setTextColor(color);back.setColorFilter(color);more.setColorFilter(color);a.root.setBackgroundColor(dark[0]?0xff121212:0xfffcfcfa);};theme.run();
  boolean[] running={false};long[] elapsed={0};
  Runnable stop=()->{if(running[0]){elapsed[0]=SystemClock.elapsedRealtime()-timer.getBase();running[0]=false;timer.stop();}};
  more.setOnClickListener(v->a.modern.menu(more,new String[]{"Aumentar letra","Diminuir letra",dark[0]?"Modo claro":"Modo escuro",running[0]?"Pausar cronômetro":"Iniciar cronômetro","Ocultar / zerar cronômetro","Ir para o começo","Modo por blocos (avançado)","Voltar ao editor"},new Runnable[]{
   ()->a.pulpitFont(reading,2),()->a.pulpitFont(reading,-2),()->{dark[0]=!dark[0];a.privacy.edit().putBoolean("pulpit.dark",dark[0]).apply();theme.run();},
   ()->{timer.setVisibility(View.VISIBLE);if(running[0])stop.run();else{timer.setBase(SystemClock.elapsedRealtime()-elapsed[0]);timer.start();running[0]=true;a.pausePulpit=stop;}},
   ()->{stop.run();elapsed[0]=0;timer.setBase(SystemClock.elapsedRealtime());timer.setVisibility(View.GONE);},()->scroll.smoothScrollTo(0,0),()->a.pulpitLegacy(title,text),()->a.editor(id,title,original,outline)
  }));
 }
}
