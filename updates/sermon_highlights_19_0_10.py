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
edit(pkg/'BibleReader.java',[
 ('int color=BibleReading.color(v.key);if(color!=0){if(dark)color=Color.rgb((int)(Color.red(color)*.25),(int)(Color.green(color)*.25),(int)(Color.blue(color)*.25));out.setSpan(new BackgroundColorSpan(color),start,end,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);}', '''final int color=BibleReading.color(v.key);
   final int verseInk=color!=0?0xff202224:ink;
   if(color!=0){out.setSpan(new BackgroundColorSpan(color),start,end,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);out.setSpan(new ForegroundColorSpan(verseInk),start,end,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);}'''),
 ('p.setColor(ink);p.setUnderlineText(active);','p.setColor(verseInk);p.setUnderlineText(active);'),
 ('swatch.setBackground(bg(BibleReading.color(key),24));','swatch.setBackground(bg(BibleReading.color(key),24));swatch.setTag("bible-highlight:"+key);')
])
# Keep the general PDF/book extraction unchanged; use paragraph boundaries for sermon imports.
edit(pkg/'PdfText.java',[
 ('static String read(Context context,byte[] data)throws IOException{','''static String read(Context context,byte[] data)throws IOException{return extract(context,data,false);}
 static String readSermon(Context context,byte[] data)throws IOException{return extract(context,data,true);}
 private static String extract(Context context,byte[] data,boolean sermon)throws IOException{'''),
 ('stripper.setSortByPosition(true);String raw=','''stripper.setSortByPosition(true);if(sermon){stripper.setLineSeparator("\\n");stripper.setParagraphEnd("\\n\\n");stripper.setPageEnd("\\n\\n");}String raw=''')
])
# A conservative presentation pass: no generic section names, no invented headings,
# no arbitrary splitting into introduction/conclusion, and no removed source words.
edit(pkg/'Organizer.java',[
 ('    public static String highlights(String text){',r'''    private static final Pattern LIST_LINE=Pattern.compile("^(?:[•●▪◦–—-]\\s+|\\(?\\d{1,3}[.)\\-:]\\s+|[IVXLCDM]{1,8}[.)\\-:]\\s+|[a-zA-Z][.)]\\s+).+");
    static boolean layoutHeading(String line){
        if(explicitLabel(line)!=null)return true;
        String clean=line.replaceFirst("^#{1,6}\\s+","");
        if(clean.length()>100||clean.isEmpty()||clean.matches(".*[.!?;]$"))return false;
        int letters=0,upper=0;
        for(int i=0;i<clean.length();i++){char c=clean.charAt(i);if(Character.isLetter(c)){letters++;if(Character.isUpperCase(c))upper++;}}
        return letters>=3&&upper==letters;
    }
    static boolean standaloneReference(String line){
        if(line.length()>95)return false;
        List<References.Ref> refs=References.find(line);
        return !refs.isEmpty()&&line.matches("(?iu)^\\s*(?:[1-3]\\s*)?[\\p{L}.]+(?:\\s+[\\p{L}.]+){0,3}\\s+\\d{1,3}(?:\\s*[:.]\\s*\\d{1,3}(?:\\s*[-–]\\s*\\d{1,3})?)?\\s*[.;]?\\s*$");
    }
    public static String readingLayout(String text){
        if(text==null||text.trim().isEmpty())return "";
        StringBuilder out=new StringBuilder();
        String previous="";boolean gap=false;
        for(String raw:text.replace("\r\n","\n").replace('\r','\n').split("\n",-1)){
            String line=raw.trim().replaceAll("[\\t ]+"," ");
            if(line.isEmpty()){gap=true;continue;}
            boolean list=LIST_LINE.matcher(line).matches(),heading=layoutHeading(line)&&!list,ref=standaloneReference(line);
            boolean priorHeading=layoutHeading(previous)&&!LIST_LINE.matcher(previous).matches(),priorRef=standaloneReference(previous);
            if(out.length()>0){
                // Explicit blocks and original paragraph gaps always win. Join only
                // probable soft line wraps; keep all words and the original order.
                if(gap||heading||priorHeading||ref||priorRef)out.append("\n\n");
                else if(list||previous.matches(".*[.!?;:]$"))out.append('\n');
                else if(previous.length()>=35||Character.isLowerCase(line.codePointAt(0)))out.append(' ');
                else out.append('\n');
            }
            out.append(line);previous=line;gap=false;
        }
        return out.toString();
    }
    public static String highlights(String text){''')
])
edit(pkg/'MainActivity.java',[
 ('void organize(){outlineEdit.setText(Organizer.organize(bodyEdit.getText().toString()));flush();toast("Esboço sugerido. Revise a divisão dos tópicos.");}','void organize(){outlineEdit.setText(Organizer.readingLayout(bodyEdit.getText().toString()));flush();toast("Texto organizado. Confira os tópicos originais.");}'),
 ('lower.endsWith(".pdf")?PdfText.read(this,limited(in,20*1024*1024))','lower.endsWith(".pdf")?PdfText.readSermon(this,limited(in,20*1024*1024))'),
 ('long imported=store.save(0,filename,raw,"");runOnUiThread(()->{busy=false;progress.dismiss();if(screen.equals("notes"))editor(imported,filename,raw,"");','''String cleanTitle=filename.replaceFirst("(?i)\\\\.(pdf|docx|txt)$","").replace('_',' ').trim();
 String organized=Organizer.readingLayout(raw);long imported=store.save(0,cleanTitle,raw,organized);runOnUiThread(()->{busy=false;progress.dismiss();if(screen.equals("notes"))editor(imported,cleanTitle,raw,organized);'''),
 ('outlineEdit=edit("Esboço sugerido (editável)",o,true);','outlineEdit=edit("Esboço organizado (editável)",o,true);'),
 ('Substituir somente o esboço sugerido? O texto original será preservado.','Atualizar o esboço com a estrutura do texto original? O texto importado será preservado.')
])
edit(pkg/'LibrarySafety.java',[('Caderno Bíblico Pro 19.0.9','Caderno Bíblico Pro 19.0.10')])
edit(root/'app/build.gradle',[("versionCode 54; versionName '19.0.9'","versionCode 55; versionName '19.0.10'")])
edit(root/'tests/seventeen_candidate.py',[("c.version(build)=='19.0.9'","c.version(build)=='19.0.10'")])
# Unit test: every source word survives, headings/references stay in order,
# and the cleaned outline does not acquire artificial section labels.
(root/'tests/SermonLayoutTest.java').write_text(r'''import br.com.cadernobiblico.pro.Organizer;
public class SermonLayoutTest{
 public static void main(String[] args){
  String raw="TEMA: A FÉ\nTexto base: João 3:16\n\nINTRODUÇÃO\nUma mensagem que apresenta a esperança\nno Senhor para todos.\n\nI. CONFIANÇA\n1. Perseverar na fé\n2. Orar sempre\n\nCONCLUSÃO\nPermaneça firme.";
  String out=Organizer.readingLayout(raw);
  if(!out.replaceAll("\\s+"," ").equals(raw.replaceAll("\\s+"," ")))throw new AssertionError("Source words changed: "+out);
  if(!out.contains("esperança no Senhor")||!out.contains("INTRODUÇÃO\n\n")||!out.contains("1. Perseverar na fé\n2. Orar sempre"))throw new AssertionError(out);
  if(out.contains("SEÇÃO ORIGINAL")||out.contains("TÓPICO SUGERIDO"))throw new AssertionError(out);
  if(!Organizer.readingLayout("João 3:16\nTexto da mensagem").contains("João 3:16\n\nTexto"))throw new AssertionError("Reference boundary lost");
  System.out.println("Sermon layout OK");
 }
}
''',encoding='utf-8')
p=root/'tests/run.sh';s=p.read_text(encoding='utf-8');s+='\njavac -encoding UTF-8 -cp "$TMP" -d "$TMP" tests/SermonLayoutTest.java\njava -cp "$TMP" SermonLayoutTest\n';p.write_text(s,encoding='utf-8')
p=root/'app/src/androidTest/java/br/com/cadernobiblico/pro/LibrarySmoke.java'
edit(p,[
 ('"Dark Bible theme");','''"Dark Bible theme");
   ui(()->{android.widget.TextView t=(android.widget.TextView)a.root.findViewWithTag("bible-passage");android.text.Spanned sp=(android.text.Spanned)t.getText();sp.getSpans(0,sp.length(),android.text.style.ClickableSpan.class)[0].onClick(t);a.root.findViewWithTag("bible-highlight:yellow").performClick();return null;});waitForIdleSync();
   check(ui(()->{android.widget.TextView t=(android.widget.TextView)a.root.findViewWithTag("bible-passage");android.text.Spanned sp=(android.text.Spanned)t.getText();for(android.text.style.BackgroundColorSpan bg:sp.getSpans(0,sp.length(),android.text.style.BackgroundColorSpan.class)){if(bg.getBackgroundColor()!=BibleReading.color("yellow"))continue;android.text.style.ClickableSpan[] click=sp.getSpans(sp.getSpanStart(bg),sp.getSpanEnd(bg),android.text.style.ClickableSpan.class);for(android.text.style.ClickableSpan c:click){android.text.TextPaint paint=new android.text.TextPaint();c.updateDrawState(paint);if(paint.getColor()==0xff202224)return true;}}return false;}),"Dark theme retains selected color and readable foreground");
   ui(()->{a.store.getWritableDatabase().delete("settings","key=?",new String[]{BibleReading.markKey(0,1,"1")});return null;});'''),
 ('long tid=importOne(a,txt),eid=importOne(a,epub),pid=importOne(a,pdf);','''File sermon=new File(getTargetContext().getCacheDir(),"sermon-layout.pdf");
   PdfDocument sermonDoc=new PdfDocument();try{PdfDocument.Page pg=sermonDoc.startPage(new PdfDocument.PageInfo.Builder(500,600,1).create());Paint pen=new Paint();pen.setTextSize(14);int y=40;for(String line:new String[]{"TEMA: A FE","INTRODUCAO","Uma mensagem de esperanca para todos.","I. CONFIANCA","1. Perseverar","2. Orar sempre","CONCLUSAO","Permanece firme."}){pg.getCanvas().drawText(line,30,y,pen);y+=24;}sermonDoc.finishPage(pg);try(OutputStream out=new FileOutputStream(sermon)){sermonDoc.writeTo(out);}}finally{sermonDoc.close();}
   ui(()->{a.notes();a.onActivityResult(11,Activity.RESULT_OK,new Intent().setData(Uri.fromFile(sermon)));return null;});idle(a);
   check(ui(()->{try(Cursor c=a.store.getReadableDatabase().rawQuery("SELECT body,outline FROM notes WHERE title=?",new String[]{"sermon-layout"})){return c.moveToFirst()&&c.getString(0).contains("CONCLUSAO")&&c.getString(1).contains("I. CONFIANCA")&&c.getString(1).contains("2. Orar sempre")&&!c.getString(1).contains("SEÇÃO ORIGINAL");}}),"PDF sermon imported with original text and organized outline");
   long tid=importOne(a,txt),eid=importOne(a,epub),pid=importOne(a,pdf);''')
])
print('19.0.10: destaques com cor original e organização conservadora de pregações PDF.')
