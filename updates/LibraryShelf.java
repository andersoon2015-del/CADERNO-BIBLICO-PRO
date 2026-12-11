package br.com.cadernobiblico.pro;
import android.app.AlertDialog;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.text.TextUtils;
import android.view.*;
import android.widget.*;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;

/** Shelf with bounded, explicit card heights and a single source of truth: books. */
final class LibraryShelf {
 static final class Duplicate extends IOException {
  final long id;
  Duplicate(long id,String title){super("Livro idêntico já importado: "+title);this.id=id;}
 }
 static final class Entry {
  final long id;final String title,path,kind;String author="",category=BookTools.CATEGORIES[0];boolean favorite;long visited;int page,total;
  Entry(Cursor c){id=c.getLong(0);String t=c.getString(1);title=t==null||t.trim().isEmpty()?"Livro sem título":t;path=c.getString(2);kind=c.getString(3);}
 }
 final MainActivity a;
 final ModernUi m;
 LibraryShelf(MainActivity a){this.a=a;m=a.modern;}
 int dp(int n){return a.dp(n);}
 void show(){
  a.base("library","Sua estante offline");
  LinearLayout header=new LinearLayout(a);header.setGravity(Gravity.CENTER_VERTICAL);m.title("Minha biblioteca",header);
  TextView more=m.more(header,"Opções da biblioteca",()->{});
  more.setOnClickListener(v->m.menu(more,new String[]{"Alternar grade / lista","Organizar e filtrar acervo","Pesquisar no acervo","Fontes gratuitas","Modo seguro / lista simples","Diagnóstico local"},new Runnable[]{()->{a.store.settingPut("modern.shelf",a.store.setting("modern.shelf","grid").equals("grid")?"list":"grid");a.library();},a::libraryLegacy,()->a.twelve.search(""),a::resourceCatalog,()->{LibrarySafety.safe(true);a.library();},()->LibrarySafety.report(a)}));
  a.content.addView(header,new LinearLayout.LayoutParams(-1,-2));
  EditText search=a.edit("Pesquisar meus livros","",false);
  LinearLayout tabs=new LinearLayout(a);Button[] filters=new Button[3];String[] names={"Todos","Favoritos","Recentes"};int[] selected={0},limit={40};final long focus=a.shelfFocusId;a.shelfFocusId=0;
  TextView status=a.text("",14,a.NAVY);a.content.addView(tabs,new LinearLayout.LayoutParams(-1,-2));a.content.addView(status,new LinearLayout.LayoutParams(-1,-2));
  LinearLayout results=new LinearLayout(a);results.setOrientation(1);a.content.addView(results,new LinearLayout.LayoutParams(-1,-2));
  Runnable[] render={null};
  for(int i=0;i<3;i++){final int index=i;filters[i]=a.button(names[i],()->{selected[0]=index;limit[0]=40;render[0].run();});tabs.addView(filters[i],new LinearLayout.LayoutParams(0,-2,1));}
  render[0]=()->{
   if(!a.screen.equals("library")||results.getParent()!=a.content)return;
   try{
    results.removeAllViews();
    for(int i=0;i<3;i++){filters[i].setBackground(a.bg(i==selected[0]?a.BUTTON:a.surface()));filters[i].setTextColor(i==selected[0]?Color.WHITE:a.NAVY);}
    ArrayList<Entry> all=new ArrayList<>();
    try(Cursor c=a.store.getReadableDatabase().rawQuery("SELECT id,title,path,kind FROM books ORDER BY CASE WHEN id=? THEN 0 ELSE 1 END,id DESC",new String[]{""+focus})){
     while(c.moveToNext()){Entry e=new Entry(c);try{e.author=a.bookMeta(e.id,"author","");e.category=a.bookMeta(e.id,"category",BookTools.CATEGORIES[0]);e.favorite="1".equals(a.bookMeta(e.id,"favorite","0"));e.visited=Long.parseLong(a.bookMeta(e.id,"visited","0"));e.total=BookTools.totalPages(a.bookMeta(e.id,"totalPages","0"));e.page=BookTools.page(a.bookMeta(e.id,"page","0"),e.total);}catch(RuntimeException ignored){}all.add(e);}
    }
    ArrayList<Entry> shown=new ArrayList<>();
    for(Entry e:all)if((selected[0]!=1||e.favorite)&&(selected[0]!=2||e.visited>0)&&BookTools.matches(search.getText().toString(),e.title,e.author,e.category))shown.add(e);
    if(selected[0]==2)shown.sort((x,y)->Long.compare(y.visited,x.visited));
    status.setText(shown.size()+" de "+all.size()+" livros na biblioteca");
    if(shown.isEmpty()){results.addView(a.text(all.isEmpty()?"Nenhum livro importado. Use + para adicionar.":"Nenhum livro neste filtro. Selecione Todos ou limpe a pesquisa.",16,a.NAVY),new LinearLayout.LayoutParams(-1,-2));return;}
    boolean grid=!"list".equals(a.store.setting("modern.shelf","grid"));int cols=grid?(a.getResources().getConfiguration().screenWidthDp>=600?3:2):1;
    int count=Math.min(limit[0],shown.size());
    for(int i=0;i<count;i+=cols){
     LinearLayout row=new LinearLayout(a);row.setOrientation(0);row.setBaselineAligned(false);
     // Never use MATCH_PARENT height in a row inside an unbounded ScrollView.
     results.addView(row,new LinearLayout.LayoutParams(-1,dp(grid?202:90)));
     for(int j=0;j<cols;j++){
      LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-1,1);lp.setMargins(dp(4),dp(4),dp(4),dp(4));
      if(i+j<count)row.addView(card(shown.get(i+j),grid),lp);else row.addView(new View(a),lp);
     }
    }
    if(count<shown.size())results.addView(a.button("Mostrar mais livros",()->{limit[0]+=40;render[0].run();}),new LinearLayout.LayoutParams(-1,-2));
   }catch(RuntimeException e){LibrarySafety.record(e,"library / visible shelf",false);LibrarySafety.list(a);}
  };
  m.watch(search,()->{limit[0]=40;render[0].run();});render[0].run();
  m.floating("Adicionar livros",()->new AlertDialog.Builder(a).setTitle("Adicionar à biblioteca").setItems(new String[]{"Importar PDF, EPUB ou TXT","Importar vários livros","Acervo gratuito e fontes oficiais","Organizar categorias"},(d,i)->{if(i==0)a.pick(12,"*/*");else if(i==1)a.seven.pick(40);else if(i==2)a.resourceCatalog();else a.ten.classify();}).setNegativeButton("Cancelar",null).show());
 }
 View card(Entry e,boolean grid){
  LinearLayout cell=a.panel(a.surface());cell.setOrientation(grid?1:0);cell.setPadding(dp(7),dp(7),dp(7),dp(7));cell.setGravity(grid?Gravity.TOP:Gravity.CENTER_VERTICAL);
  cell.setTag("shelf-book:"+e.id);cell.setContentDescription(e.title);cell.setFocusable(true);cell.setOnClickListener(v->LibrarySafety.open(a,e.id));cell.setOnLongClickListener(v->{try{a.bookOptions(e.id,e.title,e.path);}catch(RuntimeException err){LibrarySafety.record(err,"library / options",false);LibrarySafety.report(a);}return true;});
  TextView cover=m.caption(RichDocument.initials(e.title),24,Color.WHITE);cover.setBackground(a.bg(StudyFifteenTools.coverColor(e.category,a.privacy.getBoolean("dark",false))));cell.addView(cover,new LinearLayout.LayoutParams(grid?-1:dp(56),dp(grid?102:62)));
  LinearLayout info=new LinearLayout(a);info.setOrientation(1);info.setPadding(grid?0:dp(10),grid?dp(4):0,0,0);cell.addView(info,grid?new LinearLayout.LayoutParams(-1,0,1):new LinearLayout.LayoutParams(0,-2,1));
  TextView name=a.text((e.favorite?"★ ":"")+e.title,15,a.NAVY);name.setTypeface(null,Typeface.BOLD);name.setMaxLines(2);name.setEllipsize(TextUtils.TruncateAt.END);name.setTag("shelf-title:"+e.id);info.addView(name,new LinearLayout.LayoutParams(-1,-2));
  TextView type=a.text((e.kind==null?"":e.kind.toUpperCase(java.util.Locale.ROOT))+(e.path==null||!new File(e.path).isFile()?" • arquivo indisponível":""),12,a.GOLD);type.setMaxLines(1);type.setEllipsize(TextUtils.TruncateAt.END);info.addView(type,new LinearLayout.LayoutParams(-1,-2));
  if(grid&&e.total>0){ProgressBar p=new ProgressBar(a,null,android.R.attr.progressBarStyleHorizontal);p.setMax(e.total);p.setProgress(Math.min(e.total,e.page+1));p.setContentDescription("Progresso da leitura");info.addView(p,new LinearLayout.LayoutParams(-1,dp(6)));}
  if(!grid)m.more(cell,"Opções de "+e.title,()->a.bookOptions(e.id,e.title,e.path));
  return cell;
 }
}
