#!/usr/bin/env python3
from pathlib import Path
import sys,shutil
root=Path(sys.argv[1]);pkg=root/'app/src/main/java/br/com/cadernobiblico/pro'
def edit(path,changes):
    s=path.read_text(encoding='utf-8')
    for old,new in changes:
        if s.count(old)!=1:raise RuntimeError(f'{path.name}: expected one match: {old[:120]}')
        s=s.replace(old,new,1)
    path.write_text(s,encoding='utf-8')
for name in ('SermonPdfImport.java','SermonView.java'):
    shutil.copyfile(Path(__file__).with_name(name),pkg/name)
p=pkg/'MainActivity.java'
s=p.read_text(encoding='utf-8')
start=s.index(' void notes(){')
end=s.index('\n',start)
assert 'modern.sermonAdd();}' in s[start:end]
s=s[:start]+' void notes(){SermonView.notes(this);}'+s[end:]
p.write_text(s,encoding='utf-8')
edit(p,[
 ('void pulpit(String t,String s){long id=noteId;', 'void pulpit(String t,String s){SermonView.show(this,t,s);}\n void pulpitLegacy(String t,String s){long id=noteId;'),
 ('else if(screen.equals("sermonTrash")','else if(screen.equals("pulpit")){if(noteId>0)openSermon(noteId);else notes();}else if(screen.equals("sermonTrash")'),
 ('String raw=lower.endsWith(".docx")?DocxText.read(in):lower.endsWith(".pdf")?PdfText.readSermon(this,limited(in,20*1024*1024)):new String(limited(in,512*1024),StandardCharsets.UTF_8);', '''SermonPdfImport formatted=lower.endsWith(".pdf")?SermonPdfImport.read(this,limited(in,20*1024*1024)):null;
 String raw=formatted!=null?formatted.text:lower.endsWith(".docx")?DocxText.read(in):new String(limited(in,512*1024),StandardCharsets.UTF_8);'''),
 ('long imported=store.save(0,cleanTitle,raw,organized);runOnUiThread','''long imported;
 android.database.sqlite.SQLiteDatabase db=store.getWritableDatabase();db.beginTransaction();try{imported=store.save(0,cleanTitle,raw,organized);if(formatted!=null)store.settingPut("four.rich."+imported,formatted.rich);db.setTransactionSuccessful();}finally{db.endTransaction();}
 runOnUiThread'''),
 ('outlineEdit=edit("Esboço organizado (editável)",o,true);','outlineEdit=edit("Esboço organizado (editável)",o,true);if(id>0&&!o.isEmpty())outlineEdit.setText(SermonView.styled(this,id,b,o));'),
 ('heading("Editor de pregação");titleEdit=edit("Tema ou título",t,false);','heading("Editor de pregação");titleEdit=edit("Tema ou título",t,false);'),
 ('addButton("Salvar e voltar",()->{flush();notes();});addButton("Modo púlpito",()->{flush();pulpit(titleEdit.getText().toString(),outlineEdit.length()>0?outlineEdit.getText().toString():bodyEdit.getText().toString());});LinearLayout editorParent=beginGroup("Organizar e estudar a mensagem",true);','addButton("Salvar e voltar",()->{flush();notes();});LinearLayout editorParent=beginGroup("Organizar e estudar a mensagem",false);'),
 ('titleEdit=edit("Tema ou título",t,false);bodyEdit=edit','titleEdit=edit("Tema ou título",t,false);Button startPulpit=button("Abrir modo púlpito",()->{flush();pulpit(titleEdit.getText().toString(),outlineEdit.length()>0?outlineEdit.getText().toString():bodyEdit.getText().toString());});startPulpit.setTag("sermon-open-pulpit");content.addView(startPulpit,new LinearLayout.LayoutParams(-1,dp(48)));bodyEdit=edit'),
 ('void organize(){outlineEdit.setText(Organizer.readingLayout(bodyEdit.getText().toString()));flush();toast("Texto organizado. Confira os tópicos originais.");}','void organize(){flush();String raw=bodyEdit.getText().toString();outlineEdit.setText(SermonView.styled(this,noteId,raw,Organizer.readingLayout(raw)));flush();toast("Texto organizado. Confira os tópicos originais.");}')
])
edit(pkg/'LibrarySafety.java',[('Caderno Bíblico Pro 19.0.10','Caderno Bíblico Pro 19.0.11')])
edit(root/'app/build.gradle',[("versionCode 55; versionName '19.0.10'","versionCode 56; versionName '19.0.11'")])
edit(root/'tests/seventeen_candidate.py',[("c.version(build)=='19.0.10'","c.version(build)=='19.0.11'")])
p=root/'app/src/androidTest/java/br/com/cadernobiblico/pro/LibrarySmoke.java'
edit(p,[
 ('"PDF sermon imported with original text and organized outline");','''"PDF sermon imported with original text and organized outline");
   // Real PDF fonts, not guessed uppercase. A mixed-case heading must retain
   // bold, while a normal sentence must not be marked by font extraction.
   File richPdf=new File(getTargetContext().getCacheDir(),"sermon-rich.pdf");
   com.tom_roush.pdfbox.android.PDFBoxResourceLoader.init(getTargetContext());
   try(com.tom_roush.pdfbox.pdmodel.PDDocument pd=new com.tom_roush.pdfbox.pdmodel.PDDocument()){
    com.tom_roush.pdfbox.pdmodel.PDPage pg=new com.tom_roush.pdfbox.pdmodel.PDPage();pd.addPage(pg);
    try(com.tom_roush.pdfbox.pdmodel.PDPageContentStream stream=new com.tom_roush.pdfbox.pdmodel.PDPageContentStream(pd,pg)){
     stream.beginText();stream.setFont(com.tom_roush.pdfbox.pdmodel.font.PDType1Font.HELVETICA_BOLD,16);stream.newLineAtOffset(40,730);stream.showText("Confianca no Senhor");stream.newLineAtOffset(0,-32);stream.setFont(com.tom_roush.pdfbox.pdmodel.font.PDType1Font.HELVETICA,12);stream.showText("Uma mensagem de esperanca.");stream.endText();
    }pd.save(richPdf);
   }
   ui(()->{a.notes();a.onActivityResult(11,Activity.RESULT_OK,new Intent().setData(Uri.fromFile(richPdf)));return null;});idle(a);
   check(ui(()->{try(Cursor c=a.store.getReadableDatabase().rawQuery("SELECT id,body,outline FROM notes WHERE title=?",new String[]{"sermon-rich"})){if(!c.moveToFirst())return false;String body=c.getString(1);int first=body.indexOf("Confianca"),last=body.indexOf("Uma mensagem");boolean bold=false;for(RichDocument.Mark mark:StudyNine.marks(body,a.store.setting("four.rich."+c.getLong(0),""))){if(mark.start<=first&&mark.end>first&&"Negrito".equals(mark.kind))bold=true;if(mark.start<=last&&mark.end>last)return false;}return bold&&last>first;}}),"PDF font emphasis preserved without marking regular text");
   check(ui(()->a.root.findViewWithTag("sermon-open-pulpit")!=null),"Pulpit access near editor title");
   ui(()->{a.root.findViewWithTag("sermon-open-pulpit").performClick();return null;});waitForIdleSync();
   check(ui(()->{android.widget.TextView reading=(android.widget.TextView)a.root.findViewWithTag("pulpit-clean-text");if(reading==null||a.root.findViewWithTag("pulpit-clean-scroll")==null)return false;android.text.Spanned sp=(android.text.Spanned)reading.getText();return sp.getSpans(0,sp.length(),android.text.style.StyleSpan.class).length>0&&sp.toString().contains("Uma mensagem de esperanca.")&&a.root.getChildCount()==3;}),"Clean pulpit has continuous styled reading and only compact header");
   ui(()->{a.onBackPressed();return null;});waitForIdleSync();
   check(ui(()->a.screen.equals("edit")),"Pulpit back returns to editor");
   ui(()->{a.notes();return null;});waitForIdleSync();
   check(ui(()->a.root.findViewWithTag("sermon-list")!=null),"Clean sermon list available");''')
])
print('19.0.11: negrito real de PDF, pregações simplificadas e púlpito contínuo.')
