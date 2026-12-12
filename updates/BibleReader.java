package br.com.cadernobiblico.pro;

import android.app.*;
import android.content.*;
import android.database.Cursor;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.text.*;
import android.text.method.LinkMovementMethod;
import android.text.style.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.io.*;
import android.net.Uri;

/** Content-first Bible reader; uses installed translations and the existing personal study database. */
final class BibleReader {
 final MainActivity a;
 final int book,chapter;
 final boolean dark,alternate;
 final int paper,ink,muted,pill;
 final String table,version,credit;
 final ArrayList<Verse> verses=new ArrayList<>();
 final Map<String,Integer> offsets=new HashMap<>();
 LinearLayout panel,controls,nav,top;
 TextView passage,play,sound;
 String selected;
 boolean expanded=false,playing=false;
 static final class Verse {
  final String id,body,key;final boolean marked,note;
  Verse(Cursor c){id=c.getString(0);body=c.getString(1);marked=c.getInt(2)!=0;note=c.getInt(3)!=0;key=c.getString(4);}
 }
 BibleReader(MainActivity a){
  this.a=a;book=a.book;chapter=a.chapter;dark="1".equals(a.store.setting("bible_night","0"));
  paper=dark?0xff121212:0xfffcfcfa;ink=dark?0xfff1f1f0:0xff202224;muted=dark?0xffb5b5b5:0xff66696b;pill=dark?0xff303030:0xffe9e9e7;
  String extra=a.store.setting("alternate_name","");alternate=!extra.isEmpty()&&"alternate".equals(a.store.setting("bible.reader.version","primary"));table=alternate?"alternate":"verses";
  version=alternate?extra:"Bíblia Livre";credit=alternate?a.store.setting("alternate_credit",""):Bible.CREDIT;
 }
 int dp(int n){return a.dp(n);}
 GradientDrawable bg(int color,int radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;}
 TextView text(String value,int size,int color){TextView t=new TextView(a);t.setText(value);t.setTextSize(size);t.setTextColor(color);t.setGravity(Gravity.CENTER);return t;}
 LinearLayout row(){LinearLayout l=new LinearLayout(a);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
 void click(View v,String desc,Runnable r){v.setContentDescription(desc);v.setFocusable(true);v.setOnClickListener(w->r.run());}
 TextView control(String value,String desc,Runnable r){TextView v=text(value,24,ink);click(v,desc,r);return v;}
 void show(String focus){
  a.base("chapter","");
  a.root.setBackgroundColor(paper);a.root.setPadding(dp(10),dp(4),dp(10),dp(4));
  a.content.setPadding(dp(10),dp(4),dp(10),dp(16));
  ((ScrollView)a.content.getParent()).setVerticalScrollBarEnabled(false);
  nav=(LinearLayout)a.root.getChildAt(a.root.getChildCount()-1);
  nav.setBackground(bg(paper,0));for(int i=0;i<nav.getChildCount();i++){View item=nav.getChildAt(i);if(item instanceof LinearLayout){LinearLayout l=(LinearLayout)item;for(int j=0;j<l.getChildCount();j++){View v=l.getChildAt(j);if(v instanceof TextView)((TextView)v).setTextColor(ink);if(v instanceof FrameLayout){v.setBackground(bg(i==1?pill:Color.TRANSPARENT,24));FrameLayout f=(FrameLayout)v;for(int k=0;k<f.getChildCount();k++)if(f.getChildAt(k) instanceof ImageView)((ImageView)f.getChildAt(k)).setColorFilter(ink);}}}}
  top=row();top.setPadding(dp(2),0,dp(2),dp(4));TextView title=text(Bible.NAMES[book]+" "+chapter,15,ink);title.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);title.setSingleLine(true);title.setEllipsize(TextUtils.TruncateAt.END);top.addView(title,new LinearLayout.LayoutParams(0,dp(48),1));
  ImageView speaker=new ImageView(a);speaker.setImageResource(android.R.drawable.ic_lock_silent_mode_off);speaker.setColorFilter(ink);speaker.setPadding(dp(9),dp(9),dp(9),dp(9));click(speaker,"Ouvir ou parar capítulo",this::audio);top.addView(speaker,new LinearLayout.LayoutParams(dp(42),dp(48)));
  ImageView search=a.dashboardIcon("search",ink);search.setPadding(dp(10),dp(10),dp(10),dp(10));click(search,"Pesquisar Bíblia",this::search);top.addView(search,new LinearLayout.LayoutParams(dp(44),dp(48)));
  TextView more=control("⋯","Mais opções",()->{});more.setOnClickListener(v->more(more));top.addView(more,new LinearLayout.LayoutParams(dp(42),dp(48)));
  TextView translation=text(shortVersion(),13,ink);translation.setTypeface(null,Typeface.BOLD);translation.setBackground(bg(pill,22));translation.setPadding(dp(9),0,dp(9),0);click(translation,"Escolher tradução: "+version,this::versions);top.addView(translation,new LinearLayout.LayoutParams(-2,dp(38)));a.root.addView(top,0,new LinearLayout.LayoutParams(-1,-2));
  try(Cursor c=a.store.getReadableDatabase().rawQuery("SELECT verse,body,EXISTS(SELECT 1 FROM marks m WHERE m.book=v.book AND m.chapter=v.chapter AND m.verse=v.verse),EXISTS(SELECT 1 FROM verse_notes n WHERE n.book=v.book AND n.chapter=v.chapter AND n.verse=v.verse),COALESCE((SELECT value FROM settings s WHERE s.key='highlight.'||v.book||'.'||v.chapter||'.'||v.verse),'') FROM "+table+" v WHERE book=? AND chapter=? ORDER BY CAST(verse AS INTEGER),verse",new String[]{""+book,""+chapter})){while(c.moveToNext())verses.add(new Verse(c));}
  if(!verses.isEmpty()){a.store.visit(book,chapter);a.store.settingPut("bible.reader.book",""+book);a.store.settingPut("bible.reader.chapter",""+chapter);}
  if(chapter==1){TextView heading=text(Bible.NAMES[book],34,ink);heading.setTypeface(Typeface.SERIF,Typeface.BOLD);heading.setPadding(0,dp(24),0,dp(22));a.content.addView(heading);}
  if(verses.isEmpty()){TextView empty=text("Capítulo indisponível nesta tradução.",17,ink);a.content.addView(empty);a.content.addView(a.button("Escolher outra tradução",this::versions));}
  passage=new TextView(a);passage.setTag("bible-passage");passage.setTextSize(BibleReading.size(a.store.setting("bible_font","20")));passage.setTextColor(ink);passage.setTypeface(Typeface.SERIF);passage.setLineSpacing(dp(6),1.20f);passage.setMovementMethod(LinkMovementMethod.getInstance());passage.setHighlightColor(Color.TRANSPARENT);passage.setPadding(0,dp(8),0,dp(16));a.content.addView(passage,new LinearLayout.LayoutParams(-1,-2));
  controls=row();controls.setPadding(0,dp(6),0,dp(6));controls.setTag("bible-chapter-controls");
  play=control("▶","Reproduzir leitura",this::audio);play.setBackground(bg(pill,30));controls.addView(play,new LinearLayout.LayoutParams(dp(48),dp(48)));
  TextView previous=control("‹","Capítulo anterior",()->move(false));previous.setBackground(bg(pill,14));LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(dp(44),dp(48));p.setMargins(dp(5),0,dp(2),0);controls.addView(previous,p);
  TextView place=text(Bible.NAMES[book]+" "+chapter,16,ink);place.setTypeface(null,Typeface.BOLD);place.setBackground(bg(pill,12));place.setTag("bible-chapter-picker");click(place,"Escolher livro, capítulo e versículo",()->a.modern.bible());controls.addView(place,new LinearLayout.LayoutParams(0,dp(48),1));
  TextView next=control("›","Próximo capítulo",()->move(true));next.setBackground(bg(pill,14));LinearLayout.LayoutParams np=new LinearLayout.LayoutParams(dp(44),dp(48));np.setMargins(dp(2),0,0,0);controls.addView(next,np);
  a.root.addView(controls,a.root.indexOfChild(nav),new LinearLayout.LayoutParams(-1,-2));
  panel=new LinearLayout(a);panel.setOrientation(1);panel.setTag("bible-verse-panel");panel.setBackground(bg(paper,18));panel.setVisibility(View.GONE);a.root.addView(panel,a.root.indexOfChild(nav),new LinearLayout.LayoutParams(-1,-2));
  render();
  if(focus!=null)scrollFocus(focus);
 }
 String shortVersion(){if(!alternate)return "BL";return version.length()>10?version.substring(0,10)+"…":version;}
 void render(){
  SpannableStringBuilder out=new SpannableStringBuilder();offsets.clear();int index=0;
  for(Verse v:verses){
   if(index>0)out.append(index%6==0?"\n\n":"  ");int start=out.length();offsets.put(v.id,start);
   if(index==0){out.append(""+chapter+"  ");out.setSpan(new RelativeSizeSpan(2.2f),start,out.length(),Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);out.setSpan(new ForegroundColorSpan(muted),start,out.length(),Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);}
   else{out.append(v.id+" ");out.setSpan(new RelativeSizeSpan(.65f),start,out.length(),Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);out.setSpan(new SuperscriptSpan(),start,out.length(),Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);out.setSpan(new ForegroundColorSpan(muted),start,out.length(),Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);}
   out.append(v.body);if(v.note)out.append(" ◫");if(v.marked)out.append(" ☆");int end=out.length();
   int color=BibleReading.color(v.key);if(color!=0){if(dark)color=Color.rgb((int)(Color.red(color)*.25),(int)(Color.green(color)*.25),(int)(Color.blue(color)*.25));out.setSpan(new BackgroundColorSpan(color),start,end,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);}
   final boolean active=v.id.equals(selected);out.setSpan(new ClickableSpan(){public void onClick(View w){select(v);}public void updateDrawState(TextPaint p){p.setColor(ink);p.setUnderlineText(active);}},start,end,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);index++;
  }
  passage.setText(out);
 }
 void scrollFocus(String focus){int[] range=BibleReading.interval(focus);if(range==null)return;int offset=0;for(Verse v:verses){if(BibleReading.overlaps(v.id,range[0],range[1])){final int position=offsets.get(v.id);passage.post(()->{if(passage.getLayout()!=null){int line=passage.getLayout().getLineForOffset(Math.min(position,passage.length()));((ScrollView)a.content.getParent()).scrollTo(0,passage.getTop()+passage.getLayout().getLineTop(line));}});break;}offset+=v.body.length()+v.id.length()+4+(v.note?2:0)+(v.marked?2:0);}}
 String reference(Verse v){return Bible.NAMES[book]+" "+chapter+":"+v.id;}
 String quote(Verse v){return BibleReading.quote(reference(v),version,v.body,credit);}
 void select(Verse v){selected=v.id;expanded=false;render();showPanel(v);}
 void dismiss(){selected=null;panel.setVisibility(View.GONE);controls.setVisibility(View.VISIBLE);nav.setVisibility(View.VISIBLE);render();}
 void showPanel(Verse v){
  panel.removeAllViews();panel.setVisibility(View.VISIBLE);controls.setVisibility(View.GONE);nav.setVisibility(View.GONE);
  TextView handle=text("━━━━",15,muted);handle.setContentDescription("Expandir ações");handle.setOnClickListener(w->{expanded=!expanded;showPanel(v);});handle.setOnTouchListener(new View.OnTouchListener(){float y;public boolean onTouch(View w,MotionEvent e){if(e.getAction()==MotionEvent.ACTION_DOWN){y=e.getY();return true;}if(e.getAction()==MotionEvent.ACTION_UP){if(e.getY()-y>dp(25))dismiss();else{expanded=!expanded;showPanel(v);}return true;}return true;}});panel.addView(handle,new LinearLayout.LayoutParams(-1,dp(26)));
  LinearLayout title=row();TextView ref=text(reference(v),15,ink);title.addView(ref,new LinearLayout.LayoutParams(0,dp(34),1));TextView close=control("×","Fechar ações",this::dismiss);title.addView(close,new LinearLayout.LayoutParams(dp(44),dp(40)));panel.addView(title);
  LinearLayout colors=row();colors.setGravity(Gravity.CENTER);String[] keys=BibleReading.keys();TextView clear=control("×","Remover destaque",()->mark(v,""));clear.setBackground(bg(pill,24));colors.addView(clear,new LinearLayout.LayoutParams(dp(40),dp(40)));
  for(String key:keys){TextView swatch=text("",15,ink);swatch.setBackground(bg(BibleReading.color(key),24));LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(dp(40),dp(40));cp.setMargins(dp(4),0,dp(4),0);colors.addView(swatch,cp);click(swatch,"Destacar em "+BibleReading.label(key),()->mark(v,key));}panel.addView(colors,new LinearLayout.LayoutParams(-1,dp(48)));
  HorizontalScrollView sc=new HorizontalScrollView(a);sc.setHorizontalScrollBarEnabled(false);LinearLayout actions=row();sc.addView(actions);panel.addView(sc,new LinearLayout.LayoutParams(-1,dp(78)));
  tile(actions,v.marked?"Salvo":"Salvar","☆",()->{if(v.marked)a.store.getWritableDatabase().delete("marks","book=? AND chapter=? AND verse=?",new String[]{""+book,""+chapter,v.id});else a.store.getWritableDatabase().execSQL("INSERT OR IGNORE INTO marks VALUES(?,?,?)",new Object[]{book,chapter,v.id});a.readChapter(v.id);});
  tile(actions,"Anotação","▤",()->a.editVerseNote(book,chapter,v.id,()->a.readChapter(v.id)));
  tile(actions,"Copiar","▢",()->{((android.content.ClipboardManager)a.getSystemService(Context.CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText(reference(v),quote(v)));a.toast("Versículo copiado");dismiss();});
  tile(actions,"Compartilhar","↗",()->a.startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,quote(v)),"Compartilhar versículo")));
  tile(actions,"Imagem","▧",()->image(v));tile(actions,"Comparar","⇄",()->a.compareChapter(v.id));tile(actions,"Orar","♡",()->a.journal.open());
  if(expanded){LinearLayout extras=row();tile(extras,"Estudar","⌕",()->a.nine.verse(book,chapter,v.id,v.body));tile(extras,"Pregar","✎",()->a.editor(0,reference(v),quote(v),""));tile(extras,"Memorizar","▣",()->a.four.newCard(reference(v),quote(v)));panel.addView(extras,new LinearLayout.LayoutParams(-1,dp(78))); }
  TextView hint=text(expanded?"Recolher opções":"Deslize para os lados • toque acima para mais",12,muted);panel.addView(hint,new LinearLayout.LayoutParams(-1,dp(28)));
 }
 void tile(LinearLayout row,String label,String symbol,Runnable action){LinearLayout tile=new LinearLayout(a);tile.setOrientation(1);tile.setGravity(Gravity.CENTER);tile.setBackground(bg(pill,14));TextView icon=text(symbol,25,ink);tile.addView(icon);tile.addView(text(label,12,ink));LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(dp(84),dp(68));p.setMargins(dp(4),0,dp(4),0);row.addView(tile,p);click(tile,label,action);}
 void mark(Verse v,String color){String key=BibleReading.markKey(book,chapter,v.id);if(color.isEmpty())a.store.getWritableDatabase().delete("settings","key=?",new String[]{key});else a.store.settingPut(key,color);a.readChapter(v.id);}
 void move(boolean next){String op=next?">":"<",order=next?"ASC":"DESC";try(Cursor c=a.store.getReadableDatabase().rawQuery("SELECT DISTINCT book,chapter FROM "+table+" WHERE book "+op+" ? OR (book=? AND chapter "+op+" ?) ORDER BY book "+order+",chapter "+order+" LIMIT 1",new String[]{""+book,""+book,""+chapter})){if(c.moveToFirst()){a.book=c.getInt(0);a.chapter=c.getInt(1);a.readChapter();}else a.toast(next?"Fim da tradução.":"Início da tradução.");}}
 void versions(){String other=a.store.setting("alternate_name","");String[] options=other.isEmpty()?new String[]{"Bíblia Livre","Adicionar tradução"}:new String[]{"Bíblia Livre",other,"Gerenciar traduções"};new AlertDialog.Builder(a).setTitle("Traduções da Bíblia").setItems(options,(d,i)->{if(i==0||i==1&&!other.isEmpty()){a.store.settingPut("bible.reader.version",i==0?"primary":"alternate");a.readChapter();}else a.alternateSetup();}).setNegativeButton("Cancelar",null).show();}
 void more(View anchor){a.modern.menu(anchor,new String[]{"Fontes e configurações","Modo "+(dark?"claro":"escuro"),"Conteúdo relacionado","Favoritos e destaques","Anotações","Histórico","Concordância","Interlinear","Devocional","Créditos da tradução"},new Runnable[]{()->a.readingSettings(()->a.readChapter()),()->{a.store.settingPut("bible_night",dark?"0":"1");a.readChapter();},()->a.five.chapter(new References.Ref(book,chapter,0,0)),a::favorites,a::verseNotes,a::history,()->a.plus.concordance(),()->a.plus.interlinear(),()->a.ten.daily(),()->new AlertDialog.Builder(a).setTitle(version).setMessage(credit).setPositiveButton("Fechar",null).show()});}
 void audio(){
  if(playing){a.four.leave();playing=false;play.setText("▶");play.setContentDescription("Reproduzir leitura");return;}
  StringBuilder text=new StringBuilder();for(Verse v:verses)text.append(v.body).append("\n");if(text.length()==0)return;
  playing=true;play.setText("■");play.setContentDescription("Parar leitura");a.four.speakText(book,chapter,text.toString());
  final int epoch=a.four.voiceEpoch;final int[] ticks={0};a.h.postDelayed(new Runnable(){public void run(){if(!playing||!a.screen.equals("chapter")||a.four.voiceEpoch!=epoch)return;if(++ticks[0]>10&&(a.four.tts==null||!a.four.tts.isSpeaking())){playing=false;play.setText("▶");play.setContentDescription("Reproduzir leitura");return;}a.h.postDelayed(this,500);}},500);
 }
 void search(){a.base("search","");a.heading("Pesquisar na Bíblia");EditText q=a.edit("Palavra ou referência","",false);LinearLayout results=new LinearLayout(a);results.setOrientation(1);Runnable find=()->{results.removeAllViews();String raw=q.getText().toString().trim();if(raw.isEmpty())return;for(References.Ref r:References.find(raw))results.addView(a.button(r.label(),()->{a.book=r.book;a.chapter=r.chapter;a.readChapter(r.first==0?null:""+r.first);}));String like="%"+raw.replace("\\","\\\\").replace("%","\\%").replace("_","\\_")+"%";try(Cursor c=a.store.getReadableDatabase().rawQuery("SELECT book,chapter,verse,body FROM "+table+" WHERE body LIKE ? ESCAPE '\\' ORDER BY book,chapter,CAST(verse AS INTEGER) LIMIT 80",new String[]{like})){while(c.moveToNext()){int b=c.getInt(0),ch=c.getInt(1);String id=c.getString(2);TextView t=a.text(Bible.NAMES[b]+" "+ch+":"+id+"\n"+c.getString(3),16,a.NAVY);results.addView(t);click(t,"Abrir referência",()->{a.book=b;a.chapter=ch;a.readChapter(id);});}if(results.getChildCount()==0)results.addView(a.text("Nenhum resultado.",15,a.NAVY));}};a.addButton("Buscar",find);a.content.addView(results);}
 void image(Verse v){try{
  int width=1080;TextPaint paint=new TextPaint(Paint.ANTI_ALIAS_FLAG);paint.setTypeface(Typeface.SERIF);paint.setColor(0xff24313a);paint.setTextSize(44);
  String caption=v.body+"\n\n"+reference(v)+" — "+version+"\n\n"+credit;
  StaticLayout layout=StaticLayout.Builder.obtain(caption,0,caption.length(),paint,width-144).setAlignment(Layout.Alignment.ALIGN_CENTER).setLineSpacing(12,1).build();int height=Math.max(1080,layout.getHeight()+180);if(height>6000)throw new IOException("Trecho grande demais para a imagem");
  Bitmap b=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888);Canvas canvas=new Canvas(b);canvas.drawColor(0xfff5f3ee);canvas.save();canvas.translate(72,(height-layout.getHeight())/2f);layout.draw(canvas);canvas.restore();File file=new File(a.getCacheDir(),"bible-verse-export.png");try(OutputStream o=new FileOutputStream(file)){if(!b.compress(Bitmap.CompressFormat.PNG,100,o))throw new IOException("Não foi possível gerar imagem");}finally{b.recycle();}
  a.startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("image/png").addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_TITLE,"versiculo.png"),71);
 }catch(Exception|OutOfMemoryError e){a.toast("Não foi possível gerar a imagem.");}}
 static void exportImage(MainActivity a,Uri uri)throws IOException{File file=new File(a.getCacheDir(),"bible-verse-export.png");try(InputStream in=new FileInputStream(file);OutputStream out=a.getContentResolver().openOutputStream(uri)){if(out==null)throw new IOException("Destino indisponível");byte[] buffer=new byte[8192];int n;while((n=in.read(buffer))!=-1)out.write(buffer,0,n);}file.delete();a.toast("Imagem salva.");}
}
