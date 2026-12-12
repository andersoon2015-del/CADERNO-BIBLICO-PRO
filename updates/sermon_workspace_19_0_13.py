#!/usr/bin/env python3
from pathlib import Path
import sys,shutil
root=Path(sys.argv[1]);pkg=root/'app/src/main/java/br/com/cadernobiblico/pro'
def edit(path,changes):
    s=path.read_text(encoding='utf-8')
    for old,new in changes:
        if s.count(old)!=1:raise RuntimeError(f'{path.name}: expected one match: {old[:150]}')
        s=s.replace(old,new,1)
    path.write_text(s,encoding='utf-8')
# The earlier support-screen test counted redundant shortcuts. Verify the new
# accessible About route instead, while retaining all PIX safety assertions.
edit(root/'tests/project_support_static.py',[
 ("assert m.count('Sobre e apoie este projeto')>=3\nassert 'a::about' in (p/'StudyNine.java').read_text()",'''more=(p/'MoreUi.java').read_text()
assert '"more-about"' in more and 'a::about' in more
assert 'MoreUi.show(a)' in (p/'StudyNine.java').read_text()''')
])
shutil.copyfile(Path(__file__).with_name('SermonWorkspace.java'),pkg/'SermonWorkspace.java')
p=pkg/'MainActivity.java';s=p.read_text(encoding='utf-8')
start=s.index(' void editor(long id,')
end=s.index('\n',start)
line=s[start:end]
assert line.endswith('endGroup(editorParent);}')
s=s[:start]+line[:-1]+'SermonWorkspace.compact(this);}'+s[end:]
start=s.index(' void pulpitLegacy(')
end=s.index('\n',start)
s=s[:start]+s[end:]
p.write_text(s,encoding='utf-8')
edit(p,[
 ('if(screen.equals("edit")){flush();notes();}else if(screen.equals("pulpit")){if(noteId>0)openSermon(noteId);else notes();}', 'if(screen.equals("edit")){flush();if(noteId>0)SermonWorkspace.preview(this,noteId);else notes();}else if(screen.equals("sermonPreview"))notes();else if(screen.equals("pulpit")){if(noteId>0){if(pulpitFromPreview)SermonWorkspace.preview(this,noteId);else openSermon(noteId);}else notes();}'),
 ('void pulpit(String t,String s){SermonView.show(this,t,s);}', 'boolean pulpitFromPreview=false;\n void pulpit(String t,String s){SermonView.show(this,t,s);}')
])
edit(pkg/'SermonView.java',[
 ('item.setOnClickListener(v->a.openSermon(id));','item.setOnClickListener(v->SermonWorkspace.preview(a,id));'),
 ('static void show(MainActivity a,String title,String text){\n  long id=a.noteId;String original=a.bodyEdit.getText().toString(),outline=a.outlineEdit.getText().toString();','''static void show(MainActivity a,String title,String text){
  showSaved(a,a.noteId,title,a.bodyEdit.getText().toString(),a.outlineEdit.getText().toString(),text,false);
 }
 static void showSaved(MainActivity a,long id,String title,String original,String outline,String text,boolean fromPreview){
  a.pulpitFromPreview=fromPreview;'''),
 ('a.base("pulpit","");a.getWindow().addFlags','a.base("pulpit","");a.noteId=id;a.getWindow().addFlags'),
 ('back.setContentDescription("Voltar ao editor");back.setOnClickListener(v->a.editor(id,title,original,outline));','back.setContentDescription("Voltar");back.setOnClickListener(v->{if(fromPreview)SermonWorkspace.preview(a,id);else a.editor(id,title,original,outline);});'),
 ('reading.setTextIsSelectable(true);body.addView(reading,','''reading.setTextIsSelectable(false);
  int[] tap={0};reading.setOnTouchListener((v,e)->{if(e.getAction()==MotionEvent.ACTION_DOWN)tap[0]=reading.getOffsetForPosition(e.getX(),e.getY());return false;});
  reading.setOnClickListener(v->SermonWorkspace.focus(a,reading,tap[0],dark[0]));
  body.addView(reading,'''),
 ('"Ir para o começo","Modo por blocos (avançado)","Voltar ao editor"','"Ir para o começo","Voltar"'),
 ('()->scroll.smoothScrollTo(0,0),()->a.pulpitLegacy(title,text),()->a.editor(id,title,original,outline)','()->scroll.smoothScrollTo(0,0),()->{if(fromPreview)SermonWorkspace.preview(a,id);else a.editor(id,title,original,outline);}')
])
edit(pkg/'DailyHome.java',[('()->a.openSermon(id)','()->SermonWorkspace.preview(a,id)')])
edit(pkg/'LibrarySafety.java',[('Caderno Bíblico Pro 19.0.12','Caderno Bíblico Pro 19.0.13')])
edit(root/'app/build.gradle',[("versionCode 57; versionName '19.0.12'","versionCode 58; versionName '19.0.13'")])
edit(root/'tests/seventeen_candidate.py',[("c.version(build)=='19.0.12'","c.version(build)=='19.0.13'")])
p=root/'app/src/androidTest/java/br/com/cadernobiblico/pro/LibrarySmoke.java'
edit(p,[
 ('"Pulpit access near editor title");','''"Pulpit access near editor title");
   check(ui(()->a.root.findViewWithTag("sermon-edit-original")!=null&&a.root.findViewWithTag("sermon-edit-outline")!=null&&a.root.findViewWithTag("sermon-tools")!=null&&a.root.findViewWithTag("sermon-save")!=null),"Editor keeps essential controls and separates original and outline");'''),
 ('"Clean sermon list available");','''"Clean sermon list available");
   long savedId=ui(()->{try(Cursor c=a.store.getReadableDatabase().rawQuery("SELECT id FROM notes WHERE title=?",new String[]{"sermon-rich"})){return c.moveToFirst()?c.getLong(0):0L;}});
   check(savedId>0,"Saved sermon available");
   ui(()->{a.root.findViewWithTag("sermon:"+savedId).performClick();return null;});waitForIdleSync();
   check(ui(()->a.screen.equals("sermonPreview")&&a.root.findViewWithTag("sermon-preview-text")!=null&&a.root.findViewWithTag("sermon-preview-edit")!=null),"Saved sermon opens in read-only preview");
   ui(()->{a.root.findViewWithTag("sermon-preview-pulpit").performClick();return null;});waitForIdleSync();
   check(ui(()->a.screen.equals("pulpit")&&a.root.findViewWithTag("pulpit-clean-text").isClickable()),"Direct pulpit from preview with tap-to-focus");
   ui(()->{a.onBackPressed();return null;});waitForIdleSync();
   check(ui(()->a.screen.equals("sermonPreview")),"Pulpit returns to preview without editor");
   ui(()->{a.root.findViewWithTag("sermon-preview-edit").performClick();return null;});waitForIdleSync();
   check(ui(()->a.screen.equals("edit")),"Explicit edit resumes saved sermon");
   ui(()->{a.root.findViewWithTag("sermon-save").performClick();return null;});waitForIdleSync();
   check(ui(()->a.screen.equals("sermonPreview")),"Save returns to readable sermon");''')
])
print('19.0.13: editor essencial, leitura de esboço salvo, modo foco e menu anterior corrigido.')
