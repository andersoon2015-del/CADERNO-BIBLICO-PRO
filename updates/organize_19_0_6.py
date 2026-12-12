#!/usr/bin/env python3
from pathlib import Path
import sys
root=Path(sys.argv[1]);pkg=root/'app/src/main/java/br/com/cadernobiblico/pro'
def edit(path,changes):
    s=path.read_text(encoding='utf-8')
    for old,new in changes:
        if s.count(old)!=1:raise RuntimeError(f'{path.name}: expected one match: {old[:120]}')
        s=s.replace(old,new,1)
    path.write_text(s,encoding='utf-8')
p=pkg/'MainActivity.java';s=p.read_text(encoding='utf-8')
start=s.index('setContentView(root);LinearLayout head=new LinearLayout(this);')
end=s.index('ScrollView scroll=new ScrollView(this);',start)
s=s[:start]+'''setContentView(root);
 if(!Dashboard.showNav(page)&&!page.equals("reader")&&!page.equals("pdf")){
  LinearLayout head=new LinearLayout(this);head.setGravity(Gravity.CENTER_VERTICAL);
  TextView back=text("‹",28,NAVY);back.setGravity(Gravity.CENTER);back.setContentDescription("Voltar");back.setOnClickListener(v->onBackPressed());head.addView(back,new LinearLayout.LayoutParams(dp(48),dp(48)));
  TextView label=text(subtitle,14,NAVY);label.setMaxLines(2);head.addView(label,new LinearLayout.LayoutParams(0,-2,1));root.addView(head);
 }
 '''+s[end:]
p.write_text(s,encoding='utf-8')
edit(pkg/'ModernUi.java',[
 ('FrameLayout disk=new FrameLayout(a);disk.setBackground(circle(active?a.BUTTON:(a.privacy.getBoolean("dark",false)?0xff304d5b:0xffeeeee9)));','FrameLayout disk=new FrameLayout(a);disk.setBackground(circle(active?(a.privacy.getBoolean("dark",false)?0xff41484e:0xffe4e7e8):Color.TRANSPARENT));'),
 ('a.dashboardIcon(id,active?0xffd3b373:a.NAVY)','a.dashboardIcon(id,a.NAVY)'),
 ('item.setMinimumHeight(dp(64))','item.setMinimumHeight(dp(56))'),
 ('new LinearLayout.LayoutParams(dp(43),dp(43))','new LinearLayout.LayoutParams(dp(38),dp(38))'),
 ('TextView t=caption("⋮",26,a.GOLD);','TextView t=caption("⋮",24,a.NAVY);'),
 ('a.base("bible","Bíblia Livre • leitura offline");','a.base("bible","");'),
 ('title("Bíblia Sagrada",header);','title("Bíblia",header);'),
 ('LinearLayout tabs=new LinearLayout(a);Button at=a.button("Antigo Testamento",()->{}),nt=a.button("Novo Testamento",()->{});','LinearLayout tabs=new LinearLayout(a);Button at=compactTab("Antigo Testamento",()->{}),nt=compactTab("Novo Testamento",()->{});'),
 ('at.setBackground(a.bg(testament[0]==0?a.BUTTON:a.surface()));nt.setBackground(a.bg(testament[0]==1?a.BUTTON:a.surface()));at.setTextColor(testament[0]==0?Color.WHITE:a.NAVY);nt.setTextColor(testament[0]==1?Color.WHITE:a.NAVY);','styleTab(at,testament[0]==0);styleTab(nt,testament[0]==1);'),
 ('EditText q=a.edit("Pesquisar livro bíblico","",false);','EditText q=a.edit("Buscar livro","",false);styleSearch(q);'),
 ('cell.setMinimumHeight(dp(76));cell.setGravity(Gravity.CENTER);cell.addView(caption(Bible.CODES[b],19,a.GOLD));TextView n=caption(Bible.NAMES[b],13,a.NAVY);n.setMaxLines(2);cell.addView(n);','cell.setPadding(dp(5),dp(4),dp(5),dp(4));cell.setGravity(Gravity.CENTER);cell.setBackground(a.bg(a.surface()));TextView n=caption(Bible.NAMES[b],14,a.NAVY);n.setTypeface(null,Typeface.BOLD);n.setMaxLines(2);cell.addView(n);TextView ab=caption(PT_BOOKS[b],11,a.NAVY);ab.setAlpha(.65f);ab.setPadding(0,0,0,0);cell.addView(ab);cell.setTag("bible-book:"+b);'),
 ('row.addView(cell,lp);}results.addView(row,new LinearLayout.LayoutParams(-1,-2));}\n   if(ids.isEmpty())','row.addView(cell,lp);}results.addView(row,new LinearLayout.LayoutParams(-1,dp(76)));}\n   if(ids.isEmpty())'),
 ('a.base("bibleChapters","Bíblia Livre");a.dashboardLink("bible","‹ Todos os livros",this::bible);a.heading(Bible.NAMES[b]);a.label("Selecione o capítulo");','a.base("bibleChapters","");LinearLayout head=new LinearLayout(a);head.setGravity(Gravity.CENTER_VERTICAL);TextView back=caption("‹",28,a.NAVY);head.addView(back,new LinearLayout.LayoutParams(dp(44),dp(44)));action(back,"Todos os livros",this::bible);title(Bible.NAMES[b],head);a.content.addView(head);a.label("Capítulos");'),
 (' void readingHeader(String focus){',''' static final String[] PT_BOOKS={"Gn","Êx","Lv","Nm","Dt","Js","Jz","Rt","1Sm","2Sm","1Rs","2Rs","1Cr","2Cr","Ed","Ne","Et","Jó","Sl","Pv","Ec","Ct","Is","Jr","Lm","Ez","Dn","Os","Jl","Am","Ob","Jn","Mq","Na","Hc","Sf","Ag","Zc","Ml","Mt","Mc","Lc","Jo","At","Rm","1Co","2Co","Gl","Ef","Fp","Cl","1Ts","2Ts","1Tm","2Tm","Tt","Fm","Hb","Tg","1Pe","2Pe","1Jo","2Jo","3Jo","Jd","Ap"};
 Button compactTab(String title,Runnable r){Button b=a.button(title,r);b.setMinHeight(dp(44));b.setMinimumHeight(dp(44));b.setPadding(dp(5),0,dp(5),0);b.setTextSize(13);b.setElevation(0);b.setStateListAnimator(null);return b;}
 void styleTab(Button b,boolean active){b.setBackground(a.bg(active?(a.privacy.getBoolean("dark",false)?0xff41484e:0xffe4e7e8):Color.TRANSPARENT));b.setTextColor(a.NAVY);b.setTypeface(null,active?Typeface.BOLD:Typeface.NORMAL);b.setSelected(active);}
 void styleSearch(EditText e){e.setBackground(a.bg(a.surface()));e.setTextSize(15);e.setPadding(dp(12),dp(8),dp(12),dp(8));e.setMinHeight(dp(44));LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.setMargins(0,dp(5),0,dp(9));e.setLayoutParams(p);}
 void readingHeader(String focus){''')
])
edit(pkg/'LibraryShelf.java',[
 ('a.base("library","Sua estante offline");','a.base("library","");'),
 ('title("Minha biblioteca",header);','title("Biblioteca",header);'),
 ('"Alternar grade / lista","Organizar e filtrar acervo","Pesquisar no acervo","Fontes gratuitas","Modo seguro / lista simples","Diagnóstico local"','"Alternar grade / lista","Ordenar livros","Organizar e filtrar acervo","Pesquisar no acervo","Fontes gratuitas","Modo seguro / lista simples","Diagnóstico local"'),
 ('a::libraryLegacy,()->a.twelve.search("")','this::sortMenu,a::libraryLegacy,()->a.twelve.search("")'),
 ('EditText search=a.edit("Pesquisar meus livros","",false);','EditText search=a.edit("Buscar livro","",false);m.styleSearch(search);'),
 ('TextView status=a.text("",14,a.NAVY);a.content.addView(tabs,new LinearLayout.LayoutParams(-1,-2));a.content.addView(status,new LinearLayout.LayoutParams(-1,-2));','a.content.addView(tabs,new LinearLayout.LayoutParams(-1,-2));'),
 ('filters[i]=a.button(names[i],','filters[i]=m.compactTab(names[i],'),
 ('filters[i].setBackground(a.bg(i==selected[0]?a.BUTTON:a.surface()));filters[i].setTextColor(i==selected[0]?Color.WHITE:a.NAVY);','m.styleTab(filters[i],i==selected[0]);'),
 ('if(selected[0]==2)shown.sort((x,y)->Long.compare(y.visited,x.visited));\n    status.setText(shown.size()+" de "+all.size()+" livros na biblioteca");','''String sort=a.store.setting("modern.shelf.sort","added");
    if(selected[0]==2)shown.sort((x,y)->Long.compare(y.visited,x.visited));
    else if(sort.equals("title"))shown.sort((x,y)->displayTitle(x.title).compareToIgnoreCase(displayTitle(y.title)));
    else if(sort.equals("category"))shown.sort(java.util.Comparator.comparing((Entry e)->e.category,String.CASE_INSENSITIVE_ORDER).thenComparing(e->displayTitle(e.title),String.CASE_INSENSITIVE_ORDER));
    else if(sort.equals("manual")){java.util.List<Long> order=manualOrder();shown.sort(java.util.Comparator.comparingInt(e->{int rank=order.indexOf(e.id);return rank<0?Integer.MAX_VALUE:rank;}));}
    if(focus>0)for(int k=0;k<shown.size();k++)if(shown.get(k).id==focus){Entry e=shown.remove(k);shown.add(0,e);break;}'''),
 ('dp(grid?284:90)','dp(grid?272:90)'),
 ('a.bookOptions(e.id,e.title,e.path);','bookMenu(e);'),
 ('TextView name=a.text((e.favorite?"★ ":"")+e.title,15,a.NAVY);name.setTypeface(null,Typeface.BOLD);name.setMaxLines(2);name.setEllipsize(TextUtils.TruncateAt.END);name.setTag("shelf-title:"+e.id);info.addView(name,new LinearLayout.LayoutParams(-1,-2));','''LinearLayout titleRow=new LinearLayout(a);titleRow.setGravity(Gravity.CENTER_VERTICAL);info.addView(titleRow,new LinearLayout.LayoutParams(-1,-2));
  TextView name=a.text((e.favorite?"★ ":"")+displayTitle(e.title),14,a.NAVY);name.setTypeface(null,Typeface.BOLD);name.setMaxLines(2);name.setEllipsize(TextUtils.TruncateAt.END);name.setTag("shelf-title:"+e.id);titleRow.addView(name,new LinearLayout.LayoutParams(0,-2,1));
  TextView options=m.caption("⋮",21,a.NAVY);options.setPadding(0,0,0,0);options.setTag("shelf-options:"+e.id);titleRow.addView(options,new LinearLayout.LayoutParams(dp(40),dp(44)));m.action(options,"Organizar "+displayTitle(e.title),()->bookMenu(e));'''),
 ('12,a.GOLD);type.setMaxLines(1);','12,a.NAVY);type.setAlpha(.65f);type.setMaxLines(1);'),
 ('if(!grid)m.more(cell,"Opções de "+e.title,()->a.bookOptions(e.id,e.title,e.path));',''),
 (' View card(Entry e,boolean grid){',''' static String displayTitle(String title){
  String t=title==null?"":title.trim();
  if(t.matches("(?i).*\\\\.(pdf|epub|txt)$")){t=t.replaceFirst("(?i)\\\\.(pdf|epub|txt)$","").replaceFirst("(?i)^livro[-_ ]+ebook[-_ ]+","").replace('_',' ').replace('-',' ').trim();if(!t.isEmpty())t=Character.toUpperCase(t.charAt(0))+t.substring(1);}
  return t.isEmpty()?"Livro sem título":t;
 }
 java.util.List<Long> manualOrder(){
  java.util.ArrayList<Long> order=new java.util.ArrayList<>();
  for(String token:a.store.setting("modern.shelf.manual","").split(","))try{long id=Long.parseLong(token);if(id>0&&!order.contains(id))order.add(id);}catch(NumberFormatException ignored){}
  try(Cursor c=a.store.getReadableDatabase().rawQuery("SELECT id FROM books ORDER BY id DESC",null)){java.util.ArrayList<Long> existing=new java.util.ArrayList<>();while(c.moveToNext())existing.add(c.getLong(0));order.retainAll(existing);for(long id:existing)if(!order.contains(id))order.add(id);}
  return order;
 }
 void move(long id,int direction){
  java.util.List<Long> order=manualOrder();int index=order.indexOf(id);if(index<0)return;int target=direction==0?0:Math.max(0,Math.min(order.size()-1,index+direction));order.remove(index);order.add(target,id);
  StringBuilder saved=new StringBuilder();for(long item:order){if(saved.length()>0)saved.append(',');saved.append(item);}
  a.store.settingPut("modern.shelf.manual",saved.toString());a.store.settingPut("modern.shelf.sort","manual");a.library();
 }
 void sortMenu(){
  String[] keys={"added","title","category","manual"};String[] labels={"Mais recentes adicionados","Título de A a Z","Categoria","Minha ordem"};
  int current=java.util.Arrays.asList(keys).indexOf(a.store.setting("modern.shelf.sort","added"));
  new AlertDialog.Builder(a).setTitle("Ordenar biblioteca").setSingleChoiceItems(labels,Math.max(0,current),(d,i)->{a.store.settingPut("modern.shelf.sort",keys[i]);d.dismiss();a.library();}).setNegativeButton("Cancelar",null).show();
 }
 void bookMenu(Entry e){
  String[] options={"Editar título, autor e categoria",e.favorite?"Remover dos favoritos":"Adicionar aos favoritos","Mover para o início","Mover uma posição acima","Mover uma posição abaixo"};
  new AlertDialog.Builder(a).setTitle(displayTitle(e.title)).setItems(options,(d,i)->{if(i==0)a.bookOptions(e.id,displayTitle(e.title),e.path);else if(i==1){a.bookPut(e.id,"favorite",e.favorite?"0":"1");a.library();}else move(e.id,i==2?0:i==3?-1:1);}).setNegativeButton("Fechar",null).show();
 }
 View card(Entry e,boolean grid){''')
])
edit(pkg/'LibrarySafety.java',[('Caderno Bíblico Pro 19.0.5','Caderno Bíblico Pro 19.0.6'),('a.base("library","Modo seguro • seus livros permanecem armazenados");','a.base("library","");')])
edit(root/'app/build.gradle',[("versionCode 50; versionName '19.0.5'","versionCode 51; versionName '19.0.6'")])
edit(root/'tests/seventeen_candidate.py',[("c.version(build)=='19.0.5'","c.version(build)=='19.0.6'")])
p=root/'app/src/androidTest/java/br/com/cadernobiblico/pro/LibrarySmoke.java'
edit(p,[
 ('getText().toString().contains(title)','getText().toString().contains(LibraryShelf.displayTitle(title))'),
 ('check(importOne(a,pdf)==pid,"Duplicate reveals same book");','''check(importOne(a,pdf)==pid,"Duplicate reveals same book");
   check(ui(()->a.root.findViewWithTag("shelf-options:"+pid)!=null),"Book options accessible");
   check(LibraryShelf.displayTitle("livro-ebook-a-cruz-de-cristo.pdf").equals("A cruz de cristo"),"Clean display title");
   ui(()->{new LibraryShelf(a).move(tid,0);return null;});waitForIdleSync();
   check(ui(()->new LibraryShelf(a).manualOrder().get(0)==tid),"Custom shelf order saved");
   check(ui(()->a.store.setting("modern.shelf.sort","").equals("manual")),"Manual ordering enabled");
   ui(()->{a.bibleMenu();return null;});waitForIdleSync();
   check(ui(()->a.root.findViewWithTag("bible-book:0")!=null),"Compact Bible book grid");
   ui(()->{a.library();return null;});waitForIdleSync();''')
])
print('19.0.6: navegação neutra, títulos editáveis, ordem personalizada e Bíblia compacta.')
