package br.com.cadernobiblico.pro;
import android.app.*;
import android.content.*;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;
import android.text.*;
import java.util.*;

/** Navigation and content-first views; uses existing store, readers and imports. */
final class ModernUi {
 final MainActivity a;
 ModernUi(MainActivity a){this.a=a;}
 int dp(int n){return a.dp(n);}
 GradientDrawable circle(int color){GradientDrawable d=new GradientDrawable();d.setShape(GradientDrawable.OVAL);d.setColor(color);return d;}
 TextView caption(String s,int size,int color){TextView t=a.text(s,size,color);t.setGravity(Gravity.CENTER);return t;}
 void action(View v,String label,Runnable r){v.setContentDescription(label);v.setFocusable(true);v.setOnClickListener(w->r.run());}
 void bottom(String page){
  LinearLayout bar=new LinearLayout(a);bar.setGravity(Gravity.CENTER);bar.setPadding(0,dp(4),0,dp(2));bar.setBackground(a.bg(a.surface()));
  String[] ids={"home","bible","notes","library","tools"},names={"Início","Bíblia","Pregações","Livros","Mais"};
  String selected=page.equals("chapter")||page.equals("bibleChapters")?"bible":Dashboard.navSelection(page);
  for(int i=0;i<ids.length;i++){final String id=ids[i];boolean active=id.equals(selected);
   LinearLayout item=new LinearLayout(a);item.setOrientation(1);item.setGravity(Gravity.CENTER);item.setMinimumHeight(dp(64));
   FrameLayout disk=new FrameLayout(a);disk.setBackground(circle(active?a.BUTTON:(a.privacy.getBoolean("dark",false)?0xff304d5b:0xffeeeee9)));
   ImageView icon=a.dashboardIcon(id,active?0xffd3b373:a.NAVY);FrameLayout.LayoutParams ip=new FrameLayout.LayoutParams(dp(23),dp(23),Gravity.CENTER);disk.addView(icon,ip);item.addView(disk,new LinearLayout.LayoutParams(dp(43),dp(43)));
   TextView label=caption(names[i],11,a.NAVY);label.setPadding(0,dp(2),0,0);label.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);if(active)label.setTypeface(null,Typeface.BOLD);item.addView(label);
   action(item,names[i]+(active?", selecionado":""),()->a.go(id));item.setSelected(active);bar.addView(item,new LinearLayout.LayoutParams(0,-2,1));
  }a.root.addView(bar,new LinearLayout.LayoutParams(-1,-2));
 }
 void floating(String label,Runnable r){
  View scroll=a.content.getParent() instanceof ScrollView?(View)a.content.getParent():null;
  if(scroll==null||scroll.getParent()!=a.root)return;
  int index=a.root.indexOfChild(scroll);a.root.removeView(scroll);FrameLayout frame=new FrameLayout(a);a.root.addView(frame,index,new LinearLayout.LayoutParams(-1,0,1));frame.addView(scroll,new FrameLayout.LayoutParams(-1,-1));a.content.setPadding(0,0,0,dp(80));
  TextView plus=caption("+",34,Color.WHITE);plus.setPadding(0,0,0,0);plus.setBackground(circle(a.BUTTON));plus.setElevation(dp(6));FrameLayout.LayoutParams p=new FrameLayout.LayoutParams(dp(56),dp(56),Gravity.BOTTOM|Gravity.END);p.setMargins(0,0,dp(12),dp(12));frame.addView(plus,p);action(plus,label,r);
 }
 void menu(View anchor,String[] labels,Runnable[] actions){PopupMenu p=new PopupMenu(a,anchor);for(int i=0;i<labels.length;i++)p.getMenu().add(0,i,i,labels[i]);p.setOnMenuItemClickListener(item->{actions[item.getItemId()].run();return true;});p.show();}
 TextView more(LinearLayout row,String label,Runnable r){TextView t=caption("⋮",26,a.GOLD);row.addView(t,new LinearLayout.LayoutParams(dp(48),dp(48)));action(t,label,r);return t;}
 void title(String name,LinearLayout row){TextView t=a.text(name,24,a.NAVY);t.setTypeface(null,Typeface.BOLD);row.addView(t,new LinearLayout.LayoutParams(0,-2,1));}
 void bible(){
  if(a.store.count()==0){a.bibleMenuLegacy();return;}
  a.base("bible","Bíblia Livre • leitura offline");
  LinearLayout header=new LinearLayout(a);header.setGravity(Gravity.CENTER_VERTICAL);title("Bíblia Sagrada",header);TextView m=more(header,"Opções da Bíblia",()->{});m.setOnClickListener(v->menu(m,new String[]{"Ir à referência","Buscar palavra ou frase","Favoritos e destaques","Minhas anotações","Histórico de leitura","Traduções e acervos","Preferências de leitura","Créditos da tradução"},new Runnable[]{()->a.ten.reference(),()->a.search(),()->a.favorites(),()->a.verseNotes(),()->a.history(),()->a.alternateSetup(),()->a.readingSettings(()->bible()),()->new AlertDialog.Builder(a).setMessage(Bible.CREDIT).setPositiveButton("Fechar",null).show()}));a.content.addView(header);
  try(Cursor c=a.store.getReadableDatabase().rawQuery("SELECT book,chapter FROM history ORDER BY updated DESC LIMIT 1",null)){if(c.moveToFirst()){int b=c.getInt(0),ch=c.getInt(1);if(b>=0&&b<Bible.NAMES.length&&ch>0)a.dashboardLink("bible","Continuar • "+Bible.NAMES[b]+" "+ch,()->{a.book=b;a.chapter=ch;a.readChapter();});}}
  LinearLayout tabs=new LinearLayout(a);Button at=a.button("Antigo Testamento",()->{}),nt=a.button("Novo Testamento",()->{});tabs.addView(at,new LinearLayout.LayoutParams(0,-2,1));tabs.addView(nt,new LinearLayout.LayoutParams(0,-2,1));a.content.addView(tabs);
  EditText q=a.edit("Pesquisar livro bíblico","",false);LinearLayout results=new LinearLayout(a);results.setOrientation(1);a.content.addView(results);
  int[] testament={a.book>=39?1:0};Runnable render=()->{results.removeAllViews();at.setBackground(a.bg(testament[0]==0?a.BUTTON:a.surface()));nt.setBackground(a.bg(testament[0]==1?a.BUTTON:a.surface()));at.setTextColor(testament[0]==0?Color.WHITE:a.NAVY);nt.setTextColor(testament[0]==1?Color.WHITE:a.NAVY);
   String term=Organizer.fold(q.getText().toString());ArrayList<Integer> ids=new ArrayList<>();for(int i=0;i<Bible.NAMES.length;i++)if((!term.isEmpty()||((i<39?0:1)==testament[0]))&&(Organizer.fold(Bible.NAMES[i]).contains(term)||Organizer.fold(Bible.CODES[i]).contains(term)))ids.add(i);
   int cols=a.getResources().getConfiguration().screenWidthDp>=600?4:3;
   for(int i=0;i<ids.size();i+=cols){LinearLayout row=new LinearLayout(a);row.setBaselineAligned(false);for(int j=0;j<cols;j++){LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-1,1);lp.setMargins(dp(3),dp(3),dp(3),dp(3));if(i+j>=ids.size()){row.addView(new View(a),lp);continue;}int b=ids.get(i+j);LinearLayout cell=a.panel(a.surface());cell.setMinimumHeight(dp(76));cell.setGravity(Gravity.CENTER);cell.addView(caption(Bible.CODES[b],19,a.GOLD));TextView n=caption(Bible.NAMES[b],13,a.NAVY);n.setMaxLines(2);cell.addView(n);action(cell,Bible.NAMES[b],()->chapters(b));row.addView(cell,lp);}results.addView(row,new LinearLayout.LayoutParams(-1,-2));}
   if(ids.isEmpty())results.addView(a.text("Nenhum livro encontrado.",15,a.NAVY));
  };at.setOnClickListener(v->{testament[0]=0;q.setText("");render.run();});nt.setOnClickListener(v->{testament[0]=1;q.setText("");render.run();});watch(q,render);render.run();
 }
 void chapters(int b){a.base("bibleChapters","Bíblia Livre");a.dashboardLink("bible","‹ Todos os livros",this::bible);a.heading(Bible.NAMES[b]);a.label("Selecione o capítulo");ArrayList<Integer> chapters=new ArrayList<>();try(Cursor c=a.store.getReadableDatabase().rawQuery("SELECT DISTINCT chapter FROM verses WHERE book=? ORDER BY chapter",new String[]{""+b})){while(c.moveToNext())chapters.add(c.getInt(0));}
  int cols=a.getResources().getConfiguration().screenWidthDp>=600?8:5;for(int i=0;i<chapters.size();i+=cols){LinearLayout row=new LinearLayout(a);for(int j=0;j<cols;j++){LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(48),1);lp.setMargins(dp(3),dp(3),dp(3),dp(3));if(i+j>=chapters.size()){row.addView(new View(a),lp);continue;}int ch=chapters.get(i+j);TextView t=caption(""+ch,17,a.NAVY);t.setBackground(a.bg(a.surface()));action(t,"Capítulo "+ch,()->{a.book=b;a.chapter=ch;a.readChapter();});row.addView(t,lp);}a.content.addView(row);}if(chapters.isEmpty())a.label("Livro não disponível na tradução instalada.");
 }
 void readingHeader(String focus){LinearLayout row=new LinearLayout(a);row.setGravity(Gravity.CENTER_VERTICAL);TextView select=a.text(Bible.NAMES[a.book]+" "+a.chapter+"  ▾",23,a.NAVY);select.setTypeface(null,Typeface.BOLD);row.addView(select,new LinearLayout.LayoutParams(0,-2,1));action(select,"Selecionar livro e capítulo",()->chapters(a.book));TextView m=more(row,"Ferramentas de leitura",()->{});m.setOnClickListener(v->menu(m,new String[]{"Todos os livros","Ir à referência","Buscar palavra ou frase","Preferências de leitura","Tema claro / sépia / escuro","Tela cheia","Ouvir capítulo","Parar áudio","Comparar traduções","Centro de estudo","Referências e estudos","Concordância","Bíblia interlinear","Devocional"},new Runnable[]{this::bible,()->a.ten.reference(),()->a.search(),()->a.readingSettings(()->a.readChapter(focus)),()->readingTheme(focus),()->a.seven.immerse(),()->a.four.speakChapter(a.book,a.chapter),()->a.four.leave(),()->a.compareChapter(),()->a.five.chapter(new References.Ref(a.book,a.chapter,0,0)),()->a.passageStudy(new References.Ref(a.book,a.chapter,0,0),false),()->a.plus.concordance(),()->a.plus.interlinear(),()->a.ten.daily()}));a.content.addView(row);}
 void readingTheme(String focus){String[] names={"Claro","Sépia","Escuro"};new AlertDialog.Builder(a).setTitle("Tema da leitura bíblica").setItems(names,(d,i)->{a.store.settingPut("bible_night",i==2?"1":"0");a.store.settingPut("modern.reading",i==1?"sepia":i==2?"dark":"light");a.readChapter(focus);}).show();}
 void library(){
  a.base("library","Sua estante offline");LinearLayout header=new LinearLayout(a);header.setGravity(Gravity.CENTER_VERTICAL);title("Minha biblioteca",header);TextView m=more(header,"Opções da biblioteca",()->{});m.setOnClickListener(v->menu(m,new String[]{"Alternar grade / lista","Organizar e filtrar acervo","Pesquisar no acervo","Fontes gratuitas"},new Runnable[]{()->{a.store.settingPut("modern.shelf",a.store.setting("modern.shelf","grid").equals("grid")?"list":"grid");library();},()->a.libraryLegacy(),()->a.twelve.search(""),()->a.resourceCatalog()}));a.content.addView(header);
  EditText q=a.edit("Pesquisar meus livros","",false);Spinner filter=new Spinner(a);filter.setAdapter(new ArrayAdapter<String>(a,android.R.layout.simple_spinner_dropdown_item,new String[]{"Todos os livros","Favoritos","Recentes"}));a.content.addView(filter);LinearLayout results=new LinearLayout(a);results.setOrientation(1);a.content.addView(results);
  Runnable render=()->{results.removeAllViews();boolean grid=a.store.setting("modern.shelf","grid").equals("grid");int cols=grid?(a.getResources().getConfiguration().screenWidthDp>=600?4:3):1;int n=0;LinearLayout row=null;String sql="SELECT id,title,path,kind FROM books "+(filter.getSelectedItemPosition()==2?"ORDER BY CAST(COALESCE((SELECT value FROM settings WHERE key='library.'||books.id||'.visited'),'0') AS INTEGER) DESC,id DESC":"ORDER BY title COLLATE NOCASE,id");
   try(Cursor c=a.store.getReadableDatabase().rawQuery(sql,null)){while(c.moveToNext()){long id=c.getLong(0);String title=c.getString(1),path=c.getString(2),author=a.bookMeta(id,"author",""),category=a.bookMeta(id,"category",BookTools.CATEGORIES[0]);boolean fav=a.bookMeta(id,"favorite","0").equals("1");if(filter.getSelectedItemPosition()==1&&!fav||filter.getSelectedItemPosition()==2&&a.bookMeta(id,"visited","0").equals("0")||!BookTools.matches(q.getText().toString(),title,author,category))continue;
     if(n%cols==0){row=new LinearLayout(a);row.setBaselineAligned(false);results.addView(row,new LinearLayout.LayoutParams(-1,-2));}
     LinearLayout cell=a.panel(a.surface());cell.setPadding(dp(5),dp(6),dp(5),dp(6));if(!grid){cell.setOrientation(0);cell.setGravity(Gravity.CENTER_VERTICAL);}TextView cover=caption(RichDocument.initials(title),24,Color.WHITE);cover.setBackground(a.bg(StudyFifteenTools.coverColor(category,a.privacy.getBoolean("dark",false))));cell.addView(cover,new LinearLayout.LayoutParams(grid?-1:dp(54),dp(grid?125:72)));
     TextView name=a.text((fav?"★ ":"")+title,14,a.NAVY);name.setMaxLines(3);name.setEllipsize(TextUtils.TruncateAt.END);if(!grid)name.setPadding(dp(12),0,0,0);cell.addView(name,grid?new LinearLayout.LayoutParams(-1,-2):new LinearLayout.LayoutParams(0,-2,1));action(cell,title,()->a.openBook(id,-1));cell.setOnLongClickListener(v->{a.bookOptions(id,title,path);return true;});if(!grid)more(cell,"Organizar "+title,()->a.bookOptions(id,title,path));
     LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-1,1);lp.setMargins(dp(3),dp(3),dp(3),dp(3));row.addView(cell,lp);n++;
   }}if(row!=null&&n%cols!=0)for(int k=n%cols;k<cols;k++)row.addView(new View(a),new LinearLayout.LayoutParams(0,1,1));if(n==0)results.addView(a.text("Nenhum livro por aqui. Use + para adicionar seus materiais.",16,a.NAVY));};
  watch(q,render);filter.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){public void onItemSelected(AdapterView<?> p,View v,int pos,long id){render.run();}public void onNothingSelected(AdapterView<?> p){}});render.run();
  floating("Adicionar livros",()->new AlertDialog.Builder(a).setTitle("Adicionar à biblioteca").setItems(new String[]{"Importar PDF, EPUB ou TXT","Importar vários livros","Acervo gratuito e fontes oficiais","Organizar categorias"},(d,i)->{if(i==0)a.pick(12,"*/*");else if(i==1)a.seven.pick(40);else if(i==2)a.resourceCatalog();else a.ten.classify();}).setNegativeButton("Cancelar",null).show());
 }
 void sermonAdd(){floating("Adicionar pregação",()->new AlertDialog.Builder(a).setTitle("Adicionar pregação").setItems(new String[]{"Nova pregação","Importar mensagem","Novo esboço por modelo","Nova gravação"},(d,i)->{if(i==0)a.editor(0,"","","");else if(i==1)a.pick(11,"*/*");else if(i==2)new AlertDialog.Builder(a).setTitle("Modelo").setItems(SermonTools.TYPES,(x,j)->a.editor(0,"",SermonTools.template(j),"")).show();else a.audio.open(0);}).setNegativeButton("Cancelar",null).show());}
 void watch(EditText field,Runnable r){field.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int start,int count,int after){}public void onTextChanged(CharSequence s,int start,int before,int count){r.run();}public void afterTextChanged(Editable e){}});}
}
