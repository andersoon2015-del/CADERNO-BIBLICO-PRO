package br.com.cadernobiblico.pro;

import android.app.AlertDialog;
import android.graphics.*;
import android.graphics.pdf.PdfRenderer;
import android.os.ParcelFileDescriptor;
import android.view.*;
import android.widget.*;
import android.text.TextUtils;
import java.io.*;
import java.util.List;

/** Continuous, vertically scrollable reading; only explicit menu taps show commands. */
final class CleanReader {
 final MainActivity a;
 final long id; final String title; final List<String> pages; final boolean isPdf;
 final int count; int current, saved=-1;
 ListView list; TextView progress; ProgressBar line; LinearLayout toolbar, footer;
 CleanReader(MainActivity a,long id,String title,List<String> pages,int count,int start){
  this.a=a;this.id=id;this.title=title;this.pages=pages;isPdf=pages==null;this.count=count;current=Math.max(0,Math.min(count-1,start));
 }
 int dp(int x){return a.dp(x);}
 static String cleanTitle(String title){return title.replaceFirst("(?i)\\.(pdf|epub|txt)$","").replace('_',' ').replace('-',' ').trim();}
 void show(){
  a.root.removeAllViews();a.root.setPadding(0,0,0,0);
  boolean dark=a.privacy.getBoolean("dark",false);
  int paper=dark?0xff202326:0xfffaf8f2,ink=dark?0xffede8df:0xff253039;
  a.root.setBackgroundColor(paper);
  toolbar=new LinearLayout(a);toolbar.setGravity(Gravity.CENTER_VERTICAL);toolbar.setPadding(dp(4),0,dp(4),0);
  TextView back=control("‹","Voltar à biblioteca",ink,()->a.library());toolbar.addView(back,new LinearLayout.LayoutParams(dp(48),dp(48)));
  TextView name=a.text(cleanTitle(title),16,ink);name.setSingleLine(true);name.setEllipsize(TextUtils.TruncateAt.END);name.setTypeface(null,Typeface.BOLD);toolbar.addView(name,new LinearLayout.LayoutParams(0,-2,1));
  TextView more=control("⋮","Opções de leitura",ink,()->{});more.setOnClickListener(v->menu(more));toolbar.addView(more,new LinearLayout.LayoutParams(dp(48),dp(48)));
  a.root.addView(toolbar,new LinearLayout.LayoutParams(-1,-2));
  list=new ListView(a);list.setTag("clean-reader-scroll");list.setBackgroundColor(paper);list.setDivider(null);list.setDividerHeight(0);list.setCacheColorHint(Color.TRANSPARENT);list.setSelector(android.R.color.transparent);list.setVerticalScrollBarEnabled(false);list.setOverScrollMode(View.OVER_SCROLL_NEVER);list.setPadding(0,0,0,0);
  a.root.addView(list,new LinearLayout.LayoutParams(-1,0,1));
  footer=new LinearLayout(a);footer.setOrientation(1);footer.setPadding(dp(14),dp(3),dp(14),dp(5));
  line=new ProgressBar(a,null,android.R.attr.progressBarStyleHorizontal);line.setMax(1000);line.setProgressTintList(android.content.res.ColorStateList.valueOf(a.GOLD));footer.addView(line,new LinearLayout.LayoutParams(-1,dp(3)));
  progress=a.text("",11,ink);progress.setGravity(Gravity.END);progress.setTag("clean-reader-progress");footer.addView(progress,new LinearLayout.LayoutParams(-1,-2));a.root.addView(footer,new LinearLayout.LayoutParams(-1,-2));
  list.setAdapter(new BaseAdapter(){
   public int getCount(){return count;}public Object getItem(int p){return p;}public long getItemId(int p){return p;}
   public View getView(int p,View convert,android.view.ViewGroup parent){return isPdf?pdfRow(p,convert):textRow(p,convert,paper,ink);}
  });
  list.setSelection(current);
  list.setOnScrollListener(new AbsListView.OnScrollListener(){
   public void onScrollStateChanged(AbsListView v,int state){if(state==SCROLL_STATE_IDLE)persist();}
   public void onScroll(AbsListView v,int first,int visible,int total){
    if(visible==0||total==0)return;current=Math.min(count-1,Math.max(0,first));if(isPdf)a.pdfPage=current;
    View top=v.getChildAt(0);double fraction=top==null||top.getHeight()==0?0:Math.max(0,Math.min(1,-(double)top.getTop()/top.getHeight()));
    boolean end=first+visible>=total&&!v.canScrollVertically(1);
    double pct=end?100:100.0*(current+fraction)/count;line.setProgress((int)Math.round(pct*10));progress.setText(Math.round(pct)+"%");
    // Save on page changes, not every touch event; never show a toast or popup while scrolling.
    persist();
   }
  });
  persist();if(a.store.setting("reader.clean.immersive","0").equals("1"))toggleChrome(false);
 }
 void persist(){if(saved==current)return;saved=current;a.bookPut(id,"page",""+current);a.bookPut(id,"totalPages",""+count);a.bookPut(id,"visited",""+System.currentTimeMillis());if(isPdf)a.pdfPage=current;}
 TextView control(String symbol,String label,int color,Runnable r){TextView t=a.text(symbol,27,color);t.setGravity(Gravity.CENTER);t.setContentDescription(label);t.setFocusable(true);t.setOnClickListener(v->r.run());return t;}
 View pdfRow(int p,View old){
  ImageView image=old instanceof ImageView?(ImageView)old:new ImageView(a);image.setImageDrawable(null);image.setBackgroundColor(Color.WHITE);image.setScaleType(ImageView.ScaleType.FIT_CENTER);image.setAdjustViewBounds(true);image.setPadding(0,0,0,dp(5));image.setTag("reader-page:"+p);image.setContentDescription("Página "+(p+1));
  try(PdfRenderer.Page page=a.pdf.openPage(p)){
   int w=Math.min(1200,Math.max(240,a.getResources().getDisplayMetrics().widthPixels));int h=Math.max(1,(int)((double)w*page.getHeight()/page.getWidth()));if(h>2200){w=Math.max(1,(int)((double)w*2200/h));h=2200;}
   Bitmap b=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);b.eraseColor(Color.WHITE);page.render(b,null,null,PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);image.setImageBitmap(b);
   image.setLayoutParams(new AbsListView.LayoutParams(-1,-2));return image;
  }catch(Exception|OutOfMemoryError e){LibrarySafety.record(e,"pdf / continuous render",false);TextView error=a.text("Página "+(p+1)+" indisponível. Continue deslizando.",15,a.NAVY);error.setPadding(dp(16),dp(24),dp(16),dp(24));return error;}
 }
 View textRow(int p,View old,int paper,int ink){
  TextView t=old instanceof TextView?(TextView)old:new TextView(a);t.setTag("reader-page:"+p);t.setText(pages.get(p));t.setTextSize(StudyTwelveTools.font(a.store.setting("twelve.reader.font","19")));t.setTypeface(Typeface.SERIF);t.setLineSpacing(dp(5),1.18f);t.setTextColor(ink);t.setBackgroundColor(paper);t.setPadding(dp(20),dp(p==0?18:0),dp(20),dp(12));t.setTextIsSelectable(true);
  int mark=a.five.bookColor(id,p,pages.get(p));if(mark!=0){t.setBackgroundColor(mark);t.setTextColor(a.INK);}return t;
 }
 void toggleChrome(boolean show){
  toolbar.setVisibility(show?View.VISIBLE:View.GONE);footer.setVisibility(show?View.VISIBLE:View.GONE);
  a.getWindow().getDecorView().setSystemUiVisibility(show?0:View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
  // Explicit tap in immersive mode restores controls. Scroll gestures do not.
  list.setOnTouchListener(show?null:new View.OnTouchListener(){float x,y;public boolean onTouch(View v,android.view.MotionEvent e){if(e.getActionMasked()==MotionEvent.ACTION_DOWN){x=e.getX();y=e.getY();}else if(e.getActionMasked()==MotionEvent.ACTION_UP&&Math.abs(x-e.getX())<dp(10)&&Math.abs(y-e.getY())<dp(10)){a.store.settingPut("reader.clean.immersive","0");toggleChrome(true);}return false;}});
 }
 void menu(View anchor){
  persist();PopupMenu m=new PopupMenu(a,anchor);String[] labels=isPdf?new String[]{"Buscar no PDF","Ir para página","Anotar / destacar página","Tela cheia","Voltar à biblioteca"}:new String[]{"Buscar no livro","Ir para trecho","Anotar / marcar trecho","Criar nota de estudo","Tamanho do texto","Tela cheia","Voltar à biblioteca"};
  for(int i=0;i<labels.length;i++)m.getMenu().add(0,i,i,labels[i]);m.setOnMenuItemClickListener(item->{int i=item.getItemId();if(i==0){if(isPdf)a.pdfSearchDialog(id,a.activePdf,title,1,"");else search();}else if(i==1)jump();else if(i==2){if(isPdf)a.four.pdfNotes(id,current,title);else a.five.bookNote(id,title,current,pages.get(current));}else if(!isPdf&&i==3)createNote();else if(!isPdf&&i==4)font();else if(i==labels.length-2){a.store.settingPut("reader.clean.immersive","1");toggleChrome(false);}else a.library();return true;});m.show();
 }
 void jump(){EditText f=new EditText(a);f.setInputType(2);f.setHint("1–"+count);new AlertDialog.Builder(a).setTitle(isPdf?"Ir para página":"Ir para trecho").setView(f).setNegativeButton("Cancelar",null).setPositiveButton("Abrir",(d,i)->{try{int p=Integer.parseInt(f.getText().toString());if(p<1||p>count)throw new IllegalArgumentException("Posição inválida");list.setSelection(p-1);}catch(Exception e){a.fail(e);}}).show();}
 void search(){EditText f=new EditText(a);f.setSingleLine();f.setHint("Palavra ou frase");new AlertDialog.Builder(a).setTitle("Pesquisar no livro").setView(f).setNegativeButton("Cancelar",null).setPositiveButton("Buscar",(d,i)->{List<BookTools.Hit> hits=BookTools.find(String.join("",pages),f.getText().toString(),40);if(hits.isEmpty()){a.toast("Nenhum trecho correspondente.");return;}String[] labels=new String[hits.size()];for(int j=0;j<hits.size();j++){BookTools.Hit h=hits.get(j);labels[j]="Trecho "+(h.page+1)+" — "+h.excerpt;}new AlertDialog.Builder(a).setTitle("Resultados").setItems(labels,(x,y)->list.setSelection(hits.get(y).page)).setNegativeButton("Fechar",null).show();}).show();}
 void font(){String[] labels={"16","18","20","22","24","28","32"};new AlertDialog.Builder(a).setTitle("Tamanho do texto").setItems(labels,(d,i)->{a.store.settingPut("twelve.reader.font",labels[i]);a.readBook(id,title,pages,current);}).show();}
 void createNote(){final int p=current;new AlertDialog.Builder(a).setMessage("Copiar este trecho para uma nova anotação no caderno?").setNegativeButton("Cancelar",null).setPositiveButton("Criar",(d,i)->{String source="Fonte: "+title+" • "+a.bookMeta(id,"author","Autor não informado")+" • trecho virtual "+(p+1)+"\n\n"+pages.get(p);long note=a.store.save(0,"Estudo: "+title,source,"");a.editor(note,"Estudo: "+title,source,"");}).show();}
}
