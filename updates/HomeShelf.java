package br.com.cadernobiblico.pro;

import android.database.Cursor;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.SystemClock;
import android.text.TextUtils;
import android.view.*;
import android.view.accessibility.AccessibilityManager;
import android.widget.*;
import android.content.Context;
import java.io.File;
import java.util.*;

/** A local, bounded shelf preview, using the same books and cover cache as the library. */
final class HomeShelf {
 final MainActivity a;
 final int ink,muted,surface,accent;
 HomeShelf(MainActivity a){
  this.a=a;boolean dark=a.privacy.getBoolean("dark",false);
  ink=dark?0xfff1f1ef:0xff20262a;muted=dark?0xffb4b9ba:0xff636b6e;
  surface=dark?0xff252829:Color.WHITE;accent=dark?0xff374a54:0xff203743;
 }
 int dp(int n){return a.dp(n);}
 GradientDrawable shape(int color,int radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;}
 TextView text(String s,int size,int color,boolean bold){TextView t=a.text(s,size,color);if(bold)t.setTypeface(null,Typeface.BOLD);return t;}
 void action(View v,String label,Runnable r){v.setContentDescription(label);v.setFocusable(true);v.setOnClickListener(w->r.run());}
 void title(String title,String label,Runnable run){
  LinearLayout head=new LinearLayout(a);head.setGravity(Gravity.CENTER_VERTICAL);head.setPadding(0,dp(14),0,dp(6));
  head.addView(text(title,21,ink,true),new LinearLayout.LayoutParams(0,-2,1));
  if(run!=null){TextView link=text(label,13,ink,true);link.setGravity(Gravity.CENTER);link.setPadding(dp(8),0,dp(8),0);action(link,label,run);head.addView(link,new LinearLayout.LayoutParams(-2,dp(48)));}
  a.content.addView(head,new LinearLayout.LayoutParams(-1,-2));
 }
 static final class Carousel extends HorizontalScrollView{
  final MainActivity a;final int step;boolean auto;long lastTouch=0;final Runnable advance=new Runnable(){
   public void run(){if(!isAttachedToWindow())return;
    AccessibilityManager manager=(AccessibilityManager)a.getSystemService(Context.ACCESSIBILITY_SERVICE);
    boolean explore=manager!=null&&manager.isTouchExplorationEnabled();
    if(auto&&!explore&&isShown()&&getGlobalVisibleRect(new android.graphics.Rect())&&hasWindowFocus()&&"home".equals(a.screen)&&!a.locked&&getChildCount()>0&&SystemClock.uptimeMillis()-lastTouch>5500){
     int max=Math.max(0,getChildAt(0).getWidth()-getWidth());
     if(max>0)smoothScrollTo(getScrollX()>=max-8?0:Math.min(max,getScrollX()+step),0);
    }
    postDelayed(this,4500);
   }
  };
  Carousel(MainActivity a,int step,boolean auto){super(a);this.a=a;this.step=step;this.auto=auto;setHorizontalScrollBarEnabled(false);setOverScrollMode(View.OVER_SCROLL_NEVER);setClipToPadding(false);}
  @Override protected void onAttachedToWindow(){super.onAttachedToWindow();removeCallbacks(advance);postDelayed(advance,4500);}
  @Override protected void onDetachedFromWindow(){removeCallbacks(advance);super.onDetachedFromWindow();}
  @Override public boolean dispatchTouchEvent(android.view.MotionEvent e){lastTouch=SystemClock.uptimeMillis();return super.dispatchTouchEvent(e);}
 }
 static void render(MainActivity a){new HomeShelf(a).books();}
 void books(){
  title("Meus livros","Ver todos",a::library);
  ArrayList<LibraryShelf.Entry> books=new ArrayList<>();
  try(Cursor c=a.store.getReadableDatabase().rawQuery("SELECT id,title,path,kind FROM books ORDER BY id DESC",null)){
   while(c.moveToNext()){
    LibraryShelf.Entry e=new LibraryShelf.Entry(c);
    if(e.path==null||!new File(e.path).isFile())continue;
    try{e.visited=Long.parseLong(a.bookMeta(e.id,"visited","0"));}catch(NumberFormatException ignored){}
    e.author=a.bookMeta(e.id,"author","");books.add(e);
   }
  }
  if("manual".equals(a.store.setting("modern.shelf.sort","added"))){
   List<Long> order=new LibraryShelf(a).manualOrder();books.sort(Comparator.comparingInt(e->{int rank=order.indexOf(e.id);return rank<0?Integer.MAX_VALUE:rank;}));
  }else if("title".equals(a.store.setting("modern.shelf.sort","added")))books.sort((x,y)->LibraryShelf.displayTitle(x.title).compareToIgnoreCase(LibraryShelf.displayTitle(y.title)));
  else books.sort((x,y)->Long.compare(y.visited,x.visited));
  if(books.isEmpty()){
   LinearLayout empty=new LinearLayout(a);empty.setOrientation(1);empty.setPadding(dp(14),dp(12),dp(14),dp(12));empty.setBackground(shape(surface,14));empty.setTag("home-books-empty");
   empty.addView(text("Sua estante começa aqui",17,ink,true));empty.addView(text("Adicione PDF, EPUB ou TXT à sua biblioteca.",14,muted,false));
   Button add=a.modern.compactTab("Adicionar livro",()->a.pick(12,"*/*"));a.modern.styleTab(add,false);empty.addView(add,new LinearLayout.LayoutParams(-1,dp(48)));a.content.addView(empty,a.cardParams());return;
  }
  // Keep cover decoding and retained bitmaps bounded even in very large libraries.
  int count=Math.min(12,books.size());int width=132;
  boolean auto="1".equals(a.store.setting("home.books.auto","1"));
  Carousel scroll=new Carousel(a,dp(width+12),auto&&count>1);scroll.setTag("home-book-carousel");
  LinearLayout strip=new LinearLayout(a);strip.setGravity(Gravity.TOP);strip.setPadding(0,0,dp(4),0);scroll.addView(strip,new HorizontalScrollView.LayoutParams(-2,-2));
  for(int i=0;i<count;i++){
   LibraryShelf.Entry e=books.get(i);String name=LibraryShelf.displayTitle(e.title);
   LinearLayout cell=new LinearLayout(a);cell.setOrientation(1);cell.setPadding(dp(6),dp(6),dp(6),dp(6));cell.setBackground(shape(surface,12));cell.setTag("home-book:"+e.id);
   ImageView cover=new ImageView(a);cover.setImageResource(R.drawable.home_book_placeholder);cover.setBackground(shape(a.privacy.getBoolean("dark",false)?0xff303638:0xffeeefeb,8));cover.setScaleType(ImageView.ScaleType.FIT_CENTER);cover.setContentDescription("Livro sem capa disponível");cell.addView(cover,new LinearLayout.LayoutParams(-1,dp(156)));BookCover.load(a,cover,e.path,e.kind);
   TextView t=text(name,14,ink,true);t.setMaxLines(2);t.setMinLines(2);t.setEllipsize(TextUtils.TruncateAt.END);t.setPadding(dp(2),dp(7),dp(2),0);cell.addView(t,new LinearLayout.LayoutParams(-1,-2));
   if(!e.author.trim().isEmpty()){TextView author=text(e.author,11,muted,false);author.setSingleLine(true);author.setEllipsize(TextUtils.TruncateAt.END);cell.addView(author);}
   LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(width),-2);lp.setMargins(0,0,dp(12),0);strip.addView(cell,lp);
   action(cell,"Abrir "+name,()->LibrarySafety.open(a,e.id));
  }
  a.content.addView(scroll,new LinearLayout.LayoutParams(-1,-2));
  LinearLayout foot=new LinearLayout(a);foot.setGravity(Gravity.CENTER_VERTICAL);
  TextView hint=text(books.size()>count?"Deslize para explorar · "+count+" de "+books.size()+" livros":"Deslize para explorar",12,muted,false);foot.addView(hint,new LinearLayout.LayoutParams(0,-2,1));
  if(count>1){
   TextView toggle=text(auto?"Pausar":"Animar",13,ink,true);toggle.setGravity(Gravity.CENTER);toggle.setTag("home-carousel-toggle");toggle.setPadding(dp(12),0,dp(12),0);
   action(toggle,auto?"Pausar carrossel":"Animar carrossel",()->{scroll.auto=!scroll.auto;a.store.settingPut("home.books.auto",scroll.auto?"1":"0");toggle.setText(scroll.auto?"Pausar":"Animar");toggle.setContentDescription(scroll.auto?"Pausar carrossel":"Animar carrossel");scroll.lastTouch=SystemClock.uptimeMillis();});foot.addView(toggle,new LinearLayout.LayoutParams(-2,dp(48)));
  }
  a.content.addView(foot,new LinearLayout.LayoutParams(-1,-2));
 }
 void tile(LinearLayout row,String tag,String icon,String title,String subtitle,boolean primary,Runnable run){
  int fg=primary?Color.WHITE:ink;LinearLayout cell=new LinearLayout(a);cell.setOrientation(1);cell.setPadding(dp(12),dp(12),dp(10),dp(12));cell.setBackground(shape(primary?accent:surface,14));cell.setMinimumHeight(dp(primary?108:88));cell.setTag(tag);
  ImageView image=a.dashboardIcon(icon,fg);image.setScaleType(ImageView.ScaleType.CENTER_INSIDE);cell.addView(image,new LinearLayout.LayoutParams(dp(27),dp(27)));
  TextView label=text(title,16,fg,true);label.setPadding(0,dp(8),0,0);cell.addView(label,new LinearLayout.LayoutParams(-1,-2));
  if(!subtitle.isEmpty())cell.addView(text(subtitle,12,primary?0xffdbe4e7:muted,false));
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.setMargins(dp(3),dp(4),dp(3),dp(4));row.addView(cell,lp);action(cell,title,run);
 }
 static void shortcuts(MainActivity a){
  HomeShelf ui=new HomeShelf(a);ui.title("Estude e prepare","Ver mais",a.nine::menu);
  LinearLayout first=new LinearLayout(a);first.setBaselineAligned(false);
  ui.tile(first,"home-study","studyLibrary","Ferramentas de estudo","Explore a Palavra",true,()->new MoreUi(a).study());
  ui.tile(first,"home-new-sermon","notes","Nova pregação","Prepare sua mensagem",false,()->a.editor(0,"","",""));a.content.addView(first,new LinearLayout.LayoutParams(-1,-2));
  LinearLayout second=new LinearLayout(a);second.setBaselineAligned(false);
  ui.tile(second,"home-devotional","plan","Devocional","",false,a.ten::daily);
  ui.tile(second,"home-reading-plan","plan","Plano de leitura","",false,a::readingPlan);
  a.content.addView(second,new LinearLayout.LayoutParams(-1,-2));
  LinearLayout third=new LinearLayout(a);third.setBaselineAligned(false);
  ui.tile(third,"home-search","contextSearch","Pesquisar","",false,a::contextualSearch);
  ui.tile(third,"home-journal","journal","Diário e oração","",false,a.journal::open);
  a.content.addView(third,new LinearLayout.LayoutParams(-1,-2));
 }
}
