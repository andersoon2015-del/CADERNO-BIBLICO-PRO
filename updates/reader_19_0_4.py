#!/usr/bin/env python3
from pathlib import Path
import sys,shutil
root=Path(sys.argv[1]);pkg=root/'app/src/main/java/br/com/cadernobiblico/pro'
def edit(path,changes):
    s=path.read_text(encoding='utf-8')
    for old,new in changes:
        if s.count(old)!=1:raise RuntimeError(f'{path.name}: expected one match: {old[:100]}')
        s=s.replace(old,new,1)
    path.write_text(s,encoding='utf-8')
for name in ['CleanReader.java','BookCover.java']:
    shutil.copyfile(Path(__file__).with_name(name),pkg/name)
p=pkg/'MainActivity.java';s=p.read_text(encoding='utf-8')
# Preserve openBook, annotation storage, search and navigation. Replace only reader presentation.
start=s.index(' void readBook(long id,String title,List<String> pages,int page){')
end=s.index(' void closePdf(){',start)
s=s[:start]+''' void readBook(long id,String title,List<String> pages,int page){
  base("reader","Leitura offline");try{new CleanReader(this,id,title,pages,pages.size(),page).show();}
  catch(RuntimeException e){LibrarySafety.record(e,"reader / continuous",false);fail(e);library();}
 }
'''+s[end:]
start=s.index(' void showPdf(){')
end=s.index('\n',start)
s=s[:start]+''' void showPdf(){
  base("pdf","Leitura de PDF offline");
  try{pdfFd=android.os.ParcelFileDescriptor.open(activePdf,android.os.ParcelFileDescriptor.MODE_READ_ONLY);pdf=new PdfRenderer(pdfFd);int n=pdf.getPageCount();if(n==0)throw new IOException("PDF sem páginas");pdfPage=Math.max(0,Math.min(n-1,pdfPage));new CleanReader(this,activeBookId,activePdfName,null,n,pdfPage).show();}
  catch(Exception|OutOfMemoryError e){LibrarySafety.record(e,"pdf / open continuous",false);closePdf();library();toast("Não foi possível abrir este PDF.");}
 }
'''+s[end+1:]
p.write_text(s,encoding='utf-8')
edit(pkg/'LibraryShelf.java',[
 ('TextView cover=m.caption(RichDocument.initials(e.title),24,Color.WHITE);cover.setBackground(a.bg(StudyFifteenTools.coverColor(e.category,a.privacy.getBoolean("dark",false))));cell.addView(cover,new LinearLayout.LayoutParams(grid?-1:dp(56),dp(grid?102:62)));',
  '''ImageView cover=a.dashboardIcon("library",a.GOLD);cover.setBackground(a.bg(StudyFifteenTools.coverColor(e.category,a.privacy.getBoolean("dark",false))));cover.setScaleType(ImageView.ScaleType.FIT_CENTER);cover.setContentDescription("Livro sem capa disponível");cell.addView(cover,new LinearLayout.LayoutParams(grid?-1:dp(56),dp(grid?168:62)));BookCover.load(a,cover,e.path,e.kind);'''),
 ('dp(grid?202:90)','dp(grid?258:90)')
])
edit(pkg/'LibrarySafety.java',[('Caderno Bíblico Pro 19.0.3','Caderno Bíblico Pro 19.0.4')])
edit(root/'app/build.gradle',[("versionCode 48; versionName '19.0.3'","versionCode 49; versionName '19.0.4'")])
edit(root/'tests/seventeen_candidate.py',[("c.version(build)=='19.0.3'","c.version(build)=='19.0.4'")])
p=root/'app/src/androidTest/java/br/com/cadernobiblico/pro/LibrarySmoke.java'
edit(p,[
 ('private long importOne(MainActivity a,File file)throws Exception{', '''private void cover(MainActivity a,long id)throws Exception{
  long end=SystemClock.elapsedRealtime()+15000;
  while(SystemClock.elapsedRealtime()<end){
   if(ui(()->{android.view.View v=a.root.findViewWithTag("shelf-book:"+id);if(!(v instanceof android.widget.LinearLayout))return false;android.view.View image=((android.widget.LinearLayout)v).getChildAt(0);return image instanceof android.widget.ImageView&&"Capa do livro".contentEquals(image.getContentDescription())&&((android.widget.ImageView)image).getDrawable()!=null;})){check(true,"Actual extracted cover visible "+id);return;}
   SystemClock.sleep(200);
  }throw new AssertionError("Missing actual cover "+id);
 }
 private long importOne(MainActivity a,File file)throws Exception{'''),
 ('z.closeEntry();}', '''z.closeEntry();
    z.putNextEntry(new ZipEntry("META-INF/container.xml"));z.write("<container xmlns='urn:oasis:names:tc:opendocument:xmlns:container'><rootfiles><rootfile full-path='content.opf' media-type='application/oebps-package+xml'/></rootfiles></container>".getBytes(StandardCharsets.UTF_8));z.closeEntry();
    z.putNextEntry(new ZipEntry("content.opf"));z.write("<package xmlns='http://www.idpf.org/2007/opf' version='3.0'><manifest><item id='c' href='cover.png' media-type='image/png' properties='cover-image'/></manifest></package>".getBytes(StandardCharsets.UTF_8));z.closeEntry();
    z.putNextEntry(new ZipEntry("cover.png"));android.graphics.Bitmap cover=android.graphics.Bitmap.createBitmap(120,180,android.graphics.Bitmap.Config.ARGB_8888);cover.eraseColor(android.graphics.Color.BLUE);cover.compress(android.graphics.Bitmap.CompressFormat.PNG,100,z);cover.recycle();z.closeEntry();
   }'''),
 ('PdfDocument.Page page=doc.startPage(new PdfDocument.PageInfo.Builder(400,600,1).create());page.getCanvas().drawText("Local PDF test",30,50,new Paint());doc.finishPage(page);','for(int i=1;i<=4;i++){PdfDocument.Page page=doc.startPage(new PdfDocument.PageInfo.Builder(400,600,i).create());page.getCanvas().drawText("Local PDF test "+i,30,50,new Paint());doc.finishPage(page);}'),
 ('long tid=importOne(a,txt),eid=importOne(a,epub),pid=importOne(a,pdf);','long tid=importOne(a,txt),eid=importOne(a,epub),pid=importOne(a,pdf);cover(a,eid);cover(a,pid);'),
 ('"PDF reopens");ui(()->{reopened.finish();return null;});','''"PDF reopens");
   check(ui(()->reopened.root.findViewWithTag("clean-reader-scroll") instanceof android.widget.ListView),"Continuous PDF reader visible");
   ui(()->{((android.widget.ListView)reopened.root.findViewWithTag("clean-reader-scroll")).setSelection(2);return null;});waitForIdleSync();
   check(ui(()->{android.widget.ListView l=(android.widget.ListView)reopened.root.findViewWithTag("clean-reader-scroll");return l.getFirstVisiblePosition()>=1&&Integer.parseInt(reopened.bookMeta(pid,"page","0"))>=1;}),"Scroll progress persisted");
   check(ui(()->reopened.root.findViewWithTag("clean-reader-progress")!=null),"Discreet progress present");
   ui(()->{reopened.finish();return null;});''')
])
print('19.0.4: leitor contínuo, capas reais e testes de capas e progresso integrados.')
