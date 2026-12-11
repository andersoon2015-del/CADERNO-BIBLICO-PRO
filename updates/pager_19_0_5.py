#!/usr/bin/env python3
from pathlib import Path
import sys
root=Path(sys.argv[1]);pkg=root/'app/src/main/java/br/com/cadernobiblico/pro'
def edit(path,changes):
    s=path.read_text(encoding='utf-8')
    for old,new in changes:
        if s.count(old)!=1: raise RuntimeError(f'{path.name}: expected one match: {old[:120]}')
        s=s.replace(old,new,1)
    path.write_text(s,encoding='utf-8')
edit(pkg/'LibraryShelf.java',[
 ('ImageView cover=a.dashboardIcon("library",a.GOLD);cover.setBackground(a.bg(StudyFifteenTools.coverColor(e.category,a.privacy.getBoolean("dark",false))));','ImageView cover=new ImageView(a);cover.setImageResource(android.R.drawable.ic_menu_agenda);cover.setBackgroundColor(0xffeeeae1);'),
 ('name.setMaxLines(2);','name.setMaxLines(2);'),
 ('dp(grid?258:90)','dp(grid?284:90)')
])
edit(pkg/'BookCover.java',[
 ('if(path==null)return;File file=new File(path);','image.clearColorFilter();image.setImageTintList(null);if(path==null)return;File file=new File(path);'),
 ('if(hit!=null){image.setImageBitmap(hit);image.setContentDescription("Capa do livro");return;}','if(hit!=null){display(image,hit);return;}'),
 ('{image.setImageBitmap(result);image.setContentDescription("Capa do livro");}','{display(image,result);}'),
 (' static Bitmap pdf(File f)throws IOException{',''' static void display(ImageView image,Bitmap bitmap){
  image.clearColorFilter();image.setImageTintList(null);image.setBackgroundColor(Color.TRANSPARENT);image.setImageBitmap(bitmap);image.setContentDescription("Capa do livro");
 }
 static Bitmap pdf(File f)throws IOException{'''),
 ('cover="pdf".equalsIgnoreCase(kind)?pdf(file):"epub".equalsIgnoreCase(kind)?epub(file):null;','String lower=file.getName().toLowerCase(Locale.ROOT);cover=("pdf".equalsIgnoreCase(kind)||lower.endsWith(".pdf"))?pdf(file):("epub".equalsIgnoreCase(kind)||lower.endsWith(".epub"))?epub(file):null;')
])
edit(pkg/'CleanReader.java',[
 ('ListView list; TextView progress;', 'ListView list; FrameLayout pager; boolean chromeVisible=false; TextView progress;'),
 ('  list=new ListView(a);','''  if(isPdf){showPdfPager(paper,ink);return;}
  list=new ListView(a);'''),
 (' void persist(){',''' void showPdfPager(int paper,int ink){
  pager=new FrameLayout(a);pager.setTag("clean-reader-pager");pager.setBackgroundColor(paper);
  a.root.addView(pager,new LinearLayout.LayoutParams(-1,0,1));
  footer=new LinearLayout(a);footer.setGravity(Gravity.END);footer.setPadding(dp(12),dp(1),dp(12),dp(3));
  progress=a.text("",11,ink);progress.setTag("clean-reader-progress");footer.addView(progress,new LinearLayout.LayoutParams(-2,-2));a.root.addView(footer,new LinearLayout.LayoutParams(-1,-2));
  pager.setFocusable(true);pager.setContentDescription("Página do livro. Deslize para virar a página; toque para mostrar opções.");
  pager.setOnTouchListener(new View.OnTouchListener(){
   float x,y;boolean multi;
   public boolean onTouch(View v,MotionEvent e){switch(e.getActionMasked()){
    case MotionEvent.ACTION_DOWN:x=e.getX();y=e.getY();multi=false;return true;
    case MotionEvent.ACTION_POINTER_DOWN:multi=true;return true;
    case MotionEvent.ACTION_CANCEL:multi=true;return true;
    case MotionEvent.ACTION_UP:
     if(multi)return true;float dx=e.getX()-x,dy=e.getY()-y;float distance=Math.max(Math.abs(dx),Math.abs(dy));
     if(distance>=dp(38)){float axis=Math.abs(dx)>=Math.abs(dy)?dx:dy;selectPage(current+(axis<0?1:-1));}
     else if(distance<=dp(10)){chromeVisible=!chromeVisible;toggleChrome(chromeVisible);v.performClick();}
     return true;
    default:return true;
   }}
  });
  pager.setOnClickListener(v->{});pager.setOnKeyListener((v,key,event)->{if(event.getAction()!=KeyEvent.ACTION_UP)return false;if(key==KeyEvent.KEYCODE_DPAD_RIGHT||key==KeyEvent.KEYCODE_DPAD_DOWN){selectPage(current+1);return true;}if(key==KeyEvent.KEYCODE_DPAD_LEFT||key==KeyEvent.KEYCODE_DPAD_UP){selectPage(current-1);return true;}return false;});
  renderPdfPage();toggleChrome(false);
 }
 void selectPage(int page){
  if(isPdf){int next=Math.max(0,Math.min(count-1,page));if(next==current)return;current=next;renderPdfPage();}
  else list.setSelection(Math.max(0,Math.min(count-1,page)));
 }
 void renderPdfPage(){
  if(pager==null)return;
  View old=pager.getChildCount()>0?pager.getChildAt(0):null;
  if(old instanceof ImageView){((ImageView)old).setImageDrawable(null);}
  pager.removeAllViews();View page=pdfRow(current,old);page.setClickable(false);page.setFocusable(false);
  if(page instanceof ImageView){ImageView image=(ImageView)page;image.setAdjustViewBounds(false);image.setPadding(0,0,0,0);image.setScaleType(ImageView.ScaleType.FIT_CENTER);}
  pager.addView(page,new FrameLayout.LayoutParams(-1,-1,Gravity.CENTER));
  progress.setText(Math.round(100.0*(current+1)/count)+"%");persist();
 }
 void persist(){'''),
 ('  toolbar.setVisibility(show?View.VISIBLE:View.GONE);footer.setVisibility(show?View.VISIBLE:View.GONE);','''  if(isPdf){chromeVisible=show;toolbar.setVisibility(show?View.VISIBLE:View.GONE);footer.setVisibility(View.VISIBLE);
   a.getWindow().getDecorView().setSystemUiVisibility(show?0:View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);return;}
  toolbar.setVisibility(show?View.VISIBLE:View.GONE);footer.setVisibility(show?View.VISIBLE:View.GONE);'''),
 ('list.setSelection(p-1);','selectPage(p-1);'),
 ('(x,y)->list.setSelection(hits.get(y).page)','(x,y)->selectPage(hits.get(y).page)')
])
edit(pkg/'LibrarySafety.java',[('Caderno Bíblico Pro 19.0.4','Caderno Bíblico Pro 19.0.5')])
edit(root/'app/build.gradle',[("versionCode 49; versionName '19.0.4'","versionCode 50; versionName '19.0.5'")])
edit(root/'tests/seventeen_candidate.py',[("c.version(build)=='19.0.4'","c.version(build)=='19.0.5'")])
test=root/'app/src/androidTest/java/br/com/cadernobiblico/pro/LibrarySmoke.java'
edit(test,[
 ('&&((android.widget.ImageView)image).getDrawable()!=null;','&&((android.widget.ImageView)image).getDrawable() instanceof android.graphics.drawable.BitmapDrawable&&((android.widget.ImageView)image).getColorFilter()==null&&((android.widget.ImageView)image).getImageTintList()==null;'),
 ('cover(a,eid);cover(a,pid);','''cover(a,eid);cover(a,pid);
   check(ui(()->{android.widget.ImageView v=(android.widget.ImageView)((android.widget.LinearLayout)a.root.findViewWithTag("shelf-book:"+eid)).getChildAt(0);android.graphics.Bitmap b=((android.graphics.drawable.BitmapDrawable)v.getDrawable()).getBitmap();return b.getPixel(b.getWidth()/2,b.getHeight()/2)==android.graphics.Color.BLUE;}),"EPUB original blue cover not recolored");'''),
 ('''check(ui(()->reopened.root.findViewWithTag("clean-reader-scroll") instanceof android.widget.ListView),"Continuous PDF reader visible");
   ui(()->{((android.widget.ListView)reopened.root.findViewWithTag("clean-reader-scroll")).setSelection(2);return null;});waitForIdleSync();
   check(ui(()->{android.widget.ListView l=(android.widget.ListView)reopened.root.findViewWithTag("clean-reader-scroll");return l.getFirstVisiblePosition()>=1&&Integer.parseInt(reopened.bookMeta(pid,"page","0"))>=1;}),"Scroll progress persisted");''','''check(ui(()->reopened.root.findViewWithTag("clean-reader-pager") instanceof android.widget.FrameLayout&&reopened.root.findViewWithTag("clean-reader-scroll")==null),"PDF uses page gestures rather than free scrolling");
   int before=ui(()->reopened.pdfPage);
   ui(()->{android.view.View pager=reopened.root.findViewWithTag("clean-reader-pager");float w=pager.getWidth(),h=pager.getHeight();long time=android.os.SystemClock.uptimeMillis();
    android.view.MotionEvent down=android.view.MotionEvent.obtain(time,time,android.view.MotionEvent.ACTION_DOWN,w*.8f,h*.5f,0),up=android.view.MotionEvent.obtain(time,time+180,android.view.MotionEvent.ACTION_UP,w*.2f,h*.5f,0);
    pager.dispatchTouchEvent(down);pager.dispatchTouchEvent(up);down.recycle();up.recycle();return null;});waitForIdleSync();
   check(ui(()->reopened.pdfPage==Math.min(3,before+1)&&Integer.parseInt(reopened.bookMeta(pid,"page","0"))==reopened.pdfPage),"Swipe advances exactly one page and persists progress");''')
])
print('19.0.5: PDF por gestos, tela limpa e capas sem filtro de cor.')
