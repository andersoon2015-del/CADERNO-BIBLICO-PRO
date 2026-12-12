package br.com.cadernobiblico.pro;

import android.content.Context;
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader;
import com.tom_roush.pdfbox.pdmodel.PDDocument;
import com.tom_roush.pdfbox.pdmodel.font.PDFontDescriptor;
import com.tom_roush.pdfbox.text.PDFTextStripper;
import com.tom_roush.pdfbox.text.TextPosition;
import java.io.*;
import java.util.*;
import org.json.*;

/** Extract original text and actual font emphasis; no invented outline. */
final class SermonPdfImport {
 final String text,rich;
 SermonPdfImport(String text,String rich){this.text=text;this.rich=rich;}
 static SermonPdfImport read(Context context,byte[] data)throws IOException{
  PDFBoxResourceLoader.init(context.getApplicationContext());
  try(PDDocument doc=PDDocument.load(data)){
   if(doc.isEncrypted())throw new IOException("PDF protegido não aceito");
   if(doc.getNumberOfPages()>100)throw new IOException("Limite de 100 páginas por pregação");
   StringWriter writer=new StringWriter();ArrayList<int[]> ranges=new ArrayList<>();
   PDFTextStripper stripper=new PDFTextStripper(){
    @Override protected void writeString(String value,List<TextPosition> positions)throws IOException{
     int base=writer.getBuffer().length(),cursor=0;
     for(TextPosition p:positions){
      String u=p.getUnicode();if(u==null||u.isEmpty())continue;
      int start=value.indexOf(u,cursor);if(start<0)continue;cursor=start+u.length();
      if(!u.trim().isEmpty()&&bold(p)){
       int from=base+start,to=base+cursor;
       if(!ranges.isEmpty()&&ranges.get(ranges.size()-1)[1]==from)ranges.get(ranges.size()-1)[1]=to;
       else if(ranges.size()<5000)ranges.add(new int[]{from,to});
      }
     }
     super.writeString(value,positions);
    }
   };
   stripper.setSortByPosition(true);stripper.setLineSeparator("\n");stripper.setParagraphEnd("\n\n");stripper.setPageEnd("\n\n");stripper.writeText(doc,writer);
   String untrimmed=writer.toString(),text=untrimmed.trim();
   if(text.isEmpty())throw new IOException("PDF sem texto extraível; imagens digitalizadas precisam de OCR");
   if(text.length()>512*1024)throw new IOException("Texto extraído excede o limite");
   int offset=untrimmed.indexOf(text);
   try{
    JSONArray spans=new JSONArray();for(int[] r:ranges){int start=Math.max(0,r[0]-offset),end=Math.min(text.length(),r[1]-offset);if(start<end)spans.put(new JSONArray().put(start).put(end).put("Negrito"));}
    return new SermonPdfImport(text,new JSONObject().put("digest",StudyFourTools.digest(text)).put("spans",spans).toString());
   }catch(JSONException e){throw new IOException("Não foi possível armazenar a formatação",e);}
  }
 }
 static boolean bold(TextPosition p){
  try{
   String name=p.getFont().getName().toLowerCase(Locale.ROOT);
   if(name.contains("bold")||name.contains("demi")||name.contains("semibold")||name.contains("black")||name.contains("heavy")||name.contains("negrito"))return true;
   PDFontDescriptor d=p.getFont().getFontDescriptor();
   return d!=null&&(d.isForceBold()||d.getFontWeight()>=600);
  }catch(RuntimeException e){return false;}
 }
}
