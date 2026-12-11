package br.com.cadernobiblico.pro;
import android.graphics.*;
import android.graphics.pdf.PdfRenderer;
import android.os.ParcelFileDescriptor;
import android.util.*;
import android.widget.ImageView;
import java.io.*;
import java.net.URI;
import java.util.*;
import java.util.concurrent.*;
import java.util.zip.*;
import org.xmlpull.v1.XmlPullParser;

/** Local cover extraction. No network, no invented cover, no edits to the original book. */
final class BookCover {
 static final ExecutorService worker=Executors.newSingleThreadExecutor();
 static final LruCache<String,Bitmap> cache=new LruCache<String,Bitmap>(8*1024*1024){protected int sizeOf(String k,Bitmap b){return b.getByteCount();}};
 static final Set<String> absent=Collections.synchronizedSet(new HashSet<>());
 static void load(MainActivity a,ImageView image,String path,String kind){
  if(path==null)return;File file=new File(path);if(!file.isFile())return;
  String key=file.getAbsolutePath()+":"+file.length()+":"+file.lastModified();
  image.setTag(key);Bitmap hit=cache.get(key);if(hit!=null){image.setImageBitmap(hit);image.setContentDescription("Capa do livro");return;}if(absent.contains(key))return;
  worker.execute(()->{Bitmap cover=null;try{cover="pdf".equalsIgnoreCase(kind)?pdf(file):"epub".equalsIgnoreCase(kind)?epub(file):null;}catch(Exception|OutOfMemoryError ex){Log.w("CBP-Cover","Capa indisponível",ex);}
   final Bitmap result=cover;if(result!=null)cache.put(key,result);else absent.add(key);
   a.runOnUiThread(()->{if(result!=null&&key.equals(image.getTag())&&!a.isDestroyed()){image.setImageBitmap(result);image.setContentDescription("Capa do livro");}});
  });
 }
 static Bitmap pdf(File f)throws IOException{
  try(ParcelFileDescriptor fd=ParcelFileDescriptor.open(f,ParcelFileDescriptor.MODE_READ_ONLY);PdfRenderer renderer=new PdfRenderer(fd)){
   if(renderer.getPageCount()==0)return null;
   try(PdfRenderer.Page p=renderer.openPage(0)){int w=320,h=Math.max(1,(int)((double)w*p.getHeight()/p.getWidth()));if(h>480){w=Math.max(1,(int)((double)w*480/h));h=480;}Bitmap b=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);b.eraseColor(Color.WHITE);p.render(b,null,null,PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);return b;}
  }
 }
 static byte[] read(ZipFile z,String path,int limit)throws IOException{
  ZipEntry e=z.getEntry(path);if(e==null||e.isDirectory()||e.getSize()>limit)throw new IOException("Arquivo interno indisponível");try(InputStream in=z.getInputStream(e);ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1){if(out.size()+n>limit)throw new IOException("Limite de capa");out.write(b,0,n);}return out.toByteArray();}
 }
 static XmlPullParser xml(byte[] bytes)throws Exception{
  String sample=new String(bytes,java.nio.charset.StandardCharsets.UTF_8).toUpperCase(Locale.ROOT);if(sample.contains("<!DOCTYPE")||sample.contains("<!ENTITY"))throw new IOException("DTD não permitido");
  XmlPullParser p=Xml.newPullParser();p.setFeature(XmlPullParser.FEATURE_PROCESS_DOCDECL,false);p.setInput(new ByteArrayInputStream(bytes),null);return p;
 }
 static String resolve(String opf,String href)throws Exception{
  URI u=new URI(href);if(u.isAbsolute()||u.getAuthority()!=null||u.getPath()==null)return null;
  String path=new URI(null,null,"/"+opf,null).resolve(u).normalize().getPath();if(path==null||!path.startsWith("/")||path.contains("/../"))return null;return path.substring(1);
 }
 static Bitmap epub(File f)throws Exception{
  try(ZipFile z=new ZipFile(f)){
   if(z.size()>4000)return null;String opf=null;
   XmlPullParser c=xml(read(z,"META-INF/container.xml",128*1024));
   for(int event=c.getEventType();event!=XmlPullParser.END_DOCUMENT;event=c.next())if(event==XmlPullParser.START_TAG&&"rootfile".equals(c.getName())){opf=c.getAttributeValue(null,"full-path");break;}
   if(opf==null)return null;
   XmlPullParser p=xml(read(z,opf,1024*1024));String coverId=null,coverHref=null;Map<String,String> images=new HashMap<>();
   for(int event=p.getEventType();event!=XmlPullParser.END_DOCUMENT;event=p.next()){
    if(event!=XmlPullParser.START_TAG)continue;
    if("meta".equals(p.getName())&&"cover".equalsIgnoreCase(p.getAttributeValue(null,"name")))coverId=p.getAttributeValue(null,"content");
    if("item".equals(p.getName())){
     String id=p.getAttributeValue(null,"id"),href=p.getAttributeValue(null,"href"),media=p.getAttributeValue(null,"media-type"),props=p.getAttributeValue(null,"properties");
     if(href==null||media==null||!media.startsWith("image/"))continue;
     if(id!=null)images.put(id,href);
     if(props!=null&&Arrays.asList(props.trim().split("\\s+")).contains("cover-image"))coverHref=href;
    }
   }
   if(coverHref==null&&coverId!=null)coverHref=images.get(coverId);
   if(coverHref==null)for(String href:images.values())if(href.toLowerCase(Locale.ROOT).matches("(^|.*/)cover\\.(jpg|jpeg|png|webp)")){coverHref=href;break;}
   if(coverHref==null)return null;String path=resolve(opf,coverHref);if(path==null)return null;
   byte[] data=read(z,path,12*1024*1024);BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;BitmapFactory.decodeByteArray(data,0,data.length,o);if(o.outWidth<=0||o.outHeight<=0)return null;
   o.inSampleSize=1;while(Math.max(o.outWidth,o.outHeight)/o.inSampleSize>700)o.inSampleSize*=2;o.inJustDecodeBounds=false;return BitmapFactory.decodeByteArray(data,0,data.length,o);
  }
 }
}
