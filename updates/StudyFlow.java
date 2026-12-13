package br.com.cadernobiblico.pro;

import android.app.AlertDialog;
import android.database.Cursor;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.regex.*;

/** Local Scripture lookup, shared by the study reader and the sermon editor.
 * Suggestions are references to actual stored verses, never generated interpretations. */
final class StudyFlow {
 final MainActivity a;
 final Runnable origin;
 int chosenBook=0,chosenChapter=1;
 String chosenVerse="";
 boolean pickerBack=true;
 StudyFlow(MainActivity a,Runnable origin){this.a=a;this.origin=origin;chosenBook=Math.max(0,Math.min(65,a.book));chosenChapter=Math.max(1,Math.min(chapterCount(chosenBook),a.chapter));}
 static Runnable origin(MainActivity a){
  String page=a.screen;
  if("chapter".equals(page)||"nineVerse".equals(page))return a::readChapter;
  if("tools".equals(page))return a::toolsMenu;
  if("moreStudy".equals(page))return ()->new MoreUi(a).study();
  if("edit".equals(page)){long id=a.persistedSermon();return ()->{if(id>0)a.openSermon(id);else a.notes();};}
  return ()->new MoreUi(a).study();
 }
 static void begin(MainActivity a){StudyFlow flow=new StudyFlow(a,origin(a));a.studyFlow=flow;flow.picker();}
 static void direct(MainActivity a,References.Ref ref){StudyFlow flow=new StudyFlow(a,origin(a));a.studyFlow=flow;flow.chosenBook=ref.book;flow.chosenChapter=ref.chapter;flow.chosenVerse=ref.first==0?"":ref.first+(ref.last==ref.first?"":"-"+ref.last);flow.pickerBack=false;flow.result(ref);}
 void back(){if("studyPassageResult".equals(a.screen)&&pickerBack){picker();return;}origin.run();}
 LinearLayout col(){LinearLayout l=new LinearLayout(a);l.setOrientation(1);return l;}
 void field(LinearLayout host,String title,View input){
  TextView label=a.text(title,13,a.NAVY);label.setTypeface(null,Typeface.BOLD);label.setPadding(0,a.dp(12),0,a.dp(4));host.addView(label);host.addView(input,new LinearLayout.LayoutParams(-1,-2));
 }
 Spinner spinner(String tag,String[] names,int selection){
  Spinner sp=new Spinner(a);sp.setTag(tag);ArrayAdapter<String> adapter=new ArrayAdapter<>(a,android.R.layout.simple_spinner_item,names);adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);sp.setAdapter(adapter);sp.setSelection(selection);sp.setMinimumHeight(a.dp(48));return sp;
 }
 void picker(){
  a.base("studyPassagePick","");a.heading("Estudar uma passagem");
  LinearLayout card=a.panel(a.surface());card.setPadding(a.dp(16),a.dp(14),a.dp(16),a.dp(14));
  TextView prompt=a.text("Escolha uma passagem",18,a.NAVY);prompt.setTypeface(null,Typeface.BOLD);card.addView(prompt);
  Spinner books=spinner("study-pick-book",Bible.NAMES,chosenBook);
  Spinner chapters=spinner("study-pick-chapter",chapterNames(chosenBook),chosenChapter-1);
  EditText verse=new EditText(a);verse.setTag("study-pick-verse");verse.setSingleLine(true);verse.setHint("Ex.: 16 ou 16-18");verse.setText(chosenVerse);a.modern.styleSearch(verse);
  field(card,"Livro",books);field(card,"Capítulo",chapters);field(card,"Versículo (opcional)",verse);
  books.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){public void onItemSelected(AdapterView<?> parent,View view,int position,long id){if(position!=chosenBook){chosenBook=position;chosenChapter=1;ArrayAdapter<String> ad=new ArrayAdapter<>(a,android.R.layout.simple_spinner_item,chapterNames(position));ad.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);chapters.setAdapter(ad);chapters.setSelection(0);}}public void onNothingSelected(AdapterView<?> parent){}});
  Button open=a.modern.compactTab("Abrir estudo",()->{
   int b=books.getSelectedItemPosition(),ch=chapters.getSelectedItemPosition()+1;
   String raw=verse.getText().toString().trim();int[] range=raw.isEmpty()?new int[]{0,0}:BibleReading.interval(raw);
   if(b<0||ch<1||range==null){a.toast("Informe um versículo válido ou deixe em branco.");return;}
   References.Ref ref=new References.Ref(b,ch,range[0],range[1]);if(!exists(a,ref)){a.toast("Passagem indisponível na Bíblia Livre.");return;}
   chosenBook=b;chosenChapter=ch;chosenVerse=raw;pickerBack=true;result(ref);
  });open.setTag("study-open");SermonWorkspace.styleAction(a,open,R.drawable.sermon_book,true,false);LinearLayout.LayoutParams op=new LinearLayout.LayoutParams(-1,a.dp(54));op.topMargin=a.dp(16);card.addView(open,op);a.content.addView(card,a.cardParams());
  TextView alternative=a.text("Ou digite uma referência",15,a.NAVY);alternative.setPadding(0,a.dp(18),0,a.dp(6));a.content.addView(alternative);
  EditText ref=new EditText(a);ref.setTag("study-direct-ref");ref.setSingleLine(true);ref.setHint("Ex.: João 3:16");a.modern.styleSearch(ref);a.content.addView(ref,new LinearLayout.LayoutParams(-1,a.dp(48)));
  Button go=a.modern.compactTab("Consultar",()->{List<References.Ref> refs=References.find(ref.getText().toString());if(refs.size()!=1||!exists(a,refs.get(0))){a.toast("Informe uma referência bíblica disponível.");return;}References.Ref r=refs.get(0);chosenBook=r.book;chosenChapter=r.chapter;chosenVerse=r.first==0?"":r.first+(r.last==r.first?"":"-"+r.last);pickerBack=true;result(r);});SermonWorkspace.styleAction(a,go,R.drawable.sermon_book,false,false);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,a.dp(48));lp.topMargin=a.dp(8);a.content.addView(go,lp);
  a.content.setFocusableInTouchMode(true);a.content.requestFocus();
 }
 static int chapterCount(int b){int n=1;while(n<150&&StudyFiveTools.validChapter(new References.Ref(b,n+1,0,0)))n++;return n;}
 static String[] chapterNames(int b){String[] names=new String[chapterCount(b)];for(int i=0;i<names.length;i++)names[i]=""+(i+1);return names;}
 static boolean exists(MainActivity a,References.Ref ref){
  if(!StudyFiveTools.validChapter(ref))return false;
  try(Cursor c=a.store.getReadableDatabase().rawQuery("SELECT verse FROM verses WHERE book=? AND chapter=?",new String[]{""+ref.book,""+ref.chapter})){
   if(ref.first==0)return c.moveToFirst();
   boolean first=false,last=false;
   while(c.moveToNext()){String v=c.getString(0);first|=BibleReading.overlaps(v,ref.first,ref.first);last|=BibleReading.overlaps(v,ref.last,ref.last);}return first&&last;
  }
 }
 void result(References.Ref ref){
  if(!exists(a,ref)){a.toast("Passagem indisponível na Bíblia Livre.");return;}
  a.base("studyPassageResult","");a.heading(ref.label());
  LinearLayout passage=a.panel(a.surface());TextView body=a.text(a.five.passage(ref),20,a.NAVY);body.setTag("study-result-text");body.setTypeface(Typeface.SERIF);body.setLineSpacing(a.dp(5),1.12f);body.setTextIsSelectable(true);passage.addView(body);TextView credit=a.text("Bíblia Livre",12,a.NAVY);passage.addView(credit);a.content.addView(passage,a.cardParams());
  LinearLayout actions=new LinearLayout(a);Button change=a.modern.compactTab("Outra passagem",()->{pickerBack=true;picker();}),write=a.modern.compactTab("Criar esboço",()->a.editor(0,ref.label(),ref.label()+"\n\n"+a.five.passage(ref),""));SermonWorkspace.pair(a,actions,change,write,R.drawable.sermon_book,R.drawable.product_pen,true,false);a.content.addView(actions);
  a.section("REFERÊNCIAS RELACIONADAS");List<References.Ref> related=CrossReferences.related(ref);int shown=0;
  for(References.Ref r:related){if(shown>=12||!exists(a,r))continue;shown++;TextView link=a.text(r.label(),16,a.NAVY);link.setPadding(a.dp(8),a.dp(12),a.dp(8),a.dp(12));link.setMinHeight(a.dp(48));link.setOnClickListener(v->referenceDialog(a,r));a.content.addView(link);}
  if(shown==0)a.label("Nenhuma referência cruzada cadastrada para esta passagem.");
  List<StudyLibrary.Entry> notes=StudyLibrary.related(ref);if(!notes.isEmpty()){a.section("PARA APROFUNDAR");for(int i=0;i<Math.min(4,notes.size());i++){StudyLibrary.Entry e=notes.get(i);LinearLayout item=a.panel(a.surface());TextView title=a.text(e.title,16,a.NAVY);title.setTypeface(null,Typeface.BOLD);item.addView(title);TextView desc=a.text(e.body,15,a.NAVY);desc.setLineSpacing(a.dp(3),1.1f);item.addView(desc);item.addView(a.text("Referências: "+e.refs,12,a.NAVY));a.content.addView(item,a.cardParams());}}
  TextView legal=a.text(Bible.CREDIT,11,a.NAVY);legal.setPadding(0,a.dp(12),0,0);a.content.addView(legal);
 }
 static void referenceDialog(MainActivity a,References.Ref r){new AlertDialog.Builder(a).setTitle(r.label()).setMessage(a.five.passage(r)+"\n"+Bible.CREDIT).setPositiveButton("Fechar",null).show();}
 static final class Hit{final References.Ref ref;final String text,source;Hit(References.Ref r,String t,String s){ref=r;text=t;source=s;}}
 static List<Hit> lookup(MainActivity a,String raw){
  LinkedHashMap<String,Hit> hits=new LinkedHashMap<>();String q=raw.trim();if(q.isEmpty())return new ArrayList<>();
  for(References.Ref r:References.find(q)){if(!exists(a,r))continue;hits.put(r.label(),new Hit(r,a.five.passage(r),"Referência encontrada"));for(References.Ref x:CrossReferences.related(r)){if(hits.size()>=6)break;if(exists(a,x))hits.putIfAbsent(x.label(),new Hit(x,a.five.passage(x),"Referência relacionada"));}if(hits.size()>=6)break;}
  if(!hits.isEmpty())return new ArrayList<>(hits.values());
  String term=Organizer.fold(q);if(term.length()<2||term.length()>80)return new ArrayList<>();
  for(StudyLibrary.Entry e:StudyLibrary.ITEMS){if(!Organizer.fold(e.title).contains(term))continue;for(References.Ref r:e.passages){if(hits.size()>=4)break;if(exists(a,r))hits.putIfAbsent(r.label(),new Hit(r,a.five.passage(r),"Tema: "+e.title));}if(hits.size()>=4)break;}
  try(Cursor c=a.store.getReadableDatabase().rawQuery("SELECT book,chapter,verse,body FROM verses WHERE instr(folded,?)>0 ORDER BY book,chapter,CAST(verse AS INTEGER) LIMIT 16",new String[]{term})){
   while(c.moveToNext()&&hits.size()<8){int[] range=BibleReading.interval(c.getString(2));if(range==null)continue;References.Ref r=new References.Ref(c.getInt(0),c.getInt(1),range[0],range[1]);hits.putIfAbsent(r.label(),new Hit(r,c.getString(3),"Correspondência de texto"));}
  }
  return new ArrayList<>(hits.values());
 }
 static final Set<String> STOP=new HashSet<>(Arrays.asList("para","como","porque","quando","tambem","sobre","esta","este","essa","esse","isso","aquela","aquele","todo","toda","todos","todas","mais","menos","muito","mesmo","nossa","nosso","voce","voces","entao","texto","introducao","conclusao","topico","parte","assim","pela","pelo","entre","serao","sendo","ainda","deste","dessa","fazer","outro","outra","pode","deve","onde","qual","quem"));
 static String queryFrom(String s,int end){
  end=Math.max(0,Math.min(s.length(),end));String context=s.substring(Math.max(0,end-180),end);
  List<References.Ref> refs=References.find(context);if(!refs.isEmpty())return refs.get(refs.size()-1).label();
  Matcher m=Pattern.compile("[\\p{L}]{2,30}").matcher(context);String last="";while(m.find()){String w=Organizer.fold(m.group());if((w.length()>=4||w.equals("fe"))&&!STOP.contains(w))last=m.group();}return last;
 }
 static final ExecutorService worker=Executors.newSingleThreadExecutor();
 static final Handler main=new Handler(Looper.getMainLooper());
 static void dialog(MainActivity a,String initial,EditText target){
  LinearLayout layout=new LinearLayout(a);layout.setOrientation(1);layout.setPadding(a.dp(20),a.dp(8),a.dp(20),a.dp(8));
  EditText query=new EditText(a);query.setSingleLine(true);query.setHint("Palavra ou referência");query.setText(initial);a.modern.styleSearch(query);layout.addView(query,new LinearLayout.LayoutParams(-1,a.dp(48)));
  ScrollView scroll=new ScrollView(a);LinearLayout results=new LinearLayout(a);results.setOrientation(1);scroll.addView(results);layout.addView(scroll,new LinearLayout.LayoutParams(-1,a.dp(300)));
  AlertDialog box=new AlertDialog.Builder(a).setTitle("Referências bíblicas").setView(layout).setNegativeButton("Fechar",null).setNeutralButton("Buscar",null).create();
  int[] generation={0};
  Runnable search=()->{String term=query.getText().toString().trim();int rev=++generation[0];results.removeAllViews();if(term.isEmpty()){results.addView(a.text("Digite uma palavra ou referência.",14,a.NAVY));return;}results.addView(a.text("Consultando a Bíblia Livre…",14,a.NAVY));worker.execute(()->{List<Hit> found;try{found=lookup(a,term);}catch(RuntimeException e){found=Collections.emptyList();}final List<Hit> hits=found;main.post(()->{if(!box.isShowing()||rev!=generation[0]||a.isDestroyed()||a.locked)return;results.removeAllViews();if(hits.isEmpty()){results.addView(a.text("Nenhum texto encontrado. Tente outra palavra.",14,a.NAVY));return;}for(Hit h:hits){LinearLayout item=new LinearLayout(a);item.setOrientation(1);item.setPadding(0,a.dp(12),0,a.dp(10));TextView title=a.text(h.ref.label(),17,a.NAVY);title.setTypeface(null,Typeface.BOLD);item.addView(title);item.addView(a.text(h.source,12,a.NAVY));TextView excerpt=a.text(h.text,15,a.NAVY);excerpt.setMaxLines(4);excerpt.setEllipsize(TextUtils.TruncateAt.END);item.addView(excerpt);item.setOnClickListener(v->{AlertDialog.Builder detail=new AlertDialog.Builder(a).setTitle(h.ref.label()).setMessage(h.text+"\n\n"+Bible.CREDIT).setNegativeButton("Voltar",null);if(target!=null)detail.setPositiveButton("Inserir referência",(d,i)->{if(!"edit".equals(a.screen)||a.locked||!target.isAttachedToWindow())return;int end=target.getSelectionEnd();if(end<0)end=target.length();target.getText().insert(Math.min(end,target.length())," ("+h.ref.label()+") ");box.dismiss();});else detail.setPositiveButton("Fechar",null);detail.show();});results.addView(item);}});});};
  box.setOnShowListener(d->{box.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v->search.run());search.run();});box.setOnDismissListener(d->generation[0]++);box.show();
 }
 static void attachEditor(MainActivity a,LinearLayout host){
  final EditText original=a.bodyEdit,outline=a.outlineEdit;
  LinearLayout panel=new LinearLayout(a);panel.setOrientation(1);panel.setPadding(a.dp(10),a.dp(8),a.dp(10),a.dp(8));panel.setTag("editor-reference-assist");
  TextView heading=a.text("Referências",15,a.NAVY);heading.setTypeface(null,Typeface.BOLD);
  LinearLayout bar=new LinearLayout(a);bar.setGravity(Gravity.CENTER_VERTICAL);bar.addView(heading,new LinearLayout.LayoutParams(0,-2,1));ImageButton find=new ImageButton(a);find.setImageResource(R.drawable.product_list);find.setColorFilter(a.NAVY);find.setBackgroundColor(android.graphics.Color.TRANSPARENT);find.setContentDescription("Consultar referências");bar.addView(find,new LinearLayout.LayoutParams(a.dp(48),a.dp(48)));panel.addView(bar);
  TextView hint=a.text("Selecione uma palavra ou escreva para consultar referências.",13,a.NAVY);hint.setMaxLines(2);panel.addView(hint);
  String[] term={""};int[] generation={0};boolean[] running={false};Runnable[] pending={null};
  Runnable refresh=()->{if(!panel.isAttachedToWindow()||!a.screen.equals("edit")||a.locked||running[0])return;EditText field=outline.getVisibility()==View.VISIBLE?outline:original;int start=field.getSelectionStart(),end=field.getSelectionEnd();String q=start>=0&&end>start?field.getText().subSequence(start,Math.min(end,field.length())).toString().trim():queryFrom(field.getText().toString(),end<0?field.length():end);if(q.equals(term[0]))return;term[0]=q;int rev=++generation[0];if(q.isEmpty()){hint.setText("Consulte uma palavra ou referência.");return;}running[0]=true;worker.execute(()->{List<Hit> found;try{found=lookup(a,q);}catch(RuntimeException ex){found=Collections.emptyList();}final List<Hit> hits=found;main.post(()->{running[0]=false;if(!panel.isAttachedToWindow()||!a.screen.equals("edit")||a.locked)return;if(rev==generation[0])hint.setText(hits.isEmpty()?"Nenhuma sugestão para "+q:hits.get(0).ref.label()+" · "+hits.get(0).source);if(pending[0]!=null){main.removeCallbacks(pending[0]);main.postDelayed(pending[0],650);}});});};
  pending[0]=refresh;
  TextWatcher watcher=new TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int c,int after){}public void onTextChanged(CharSequence s,int st,int before,int count){generation[0]++;term[0]="";main.removeCallbacks(refresh);main.postDelayed(refresh,900);}public void afterTextChanged(Editable e){}};
  original.addTextChangedListener(watcher);outline.addTextChangedListener(watcher);
  View.OnClickListener open=v->{EditText target=outline.getVisibility()==View.VISIBLE?outline:original;int start=target.getSelectionStart(),end=target.getSelectionEnd();String q=start>=0&&end>start?target.getText().subSequence(start,Math.min(end,target.length())).toString():queryFrom(target.getText().toString(),end<0?target.length():end);dialog(a,q,target);};find.setOnClickListener(open);hint.setOnClickListener(open);
  panel.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener(){public void onViewAttachedToWindow(View v){main.postDelayed(refresh,650);}public void onViewDetachedFromWindow(View v){generation[0]++;main.removeCallbacks(refresh);original.removeTextChangedListener(watcher);outline.removeTextChangedListener(watcher);}});
  host.addView(panel,Math.min(4,host.getChildCount()),new LinearLayout.LayoutParams(-1,-2));main.postDelayed(refresh,650);
 }
}
