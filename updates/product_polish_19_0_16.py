#!/usr/bin/env python3
"""Visual finish after personal_study_19_0_16.py; no new dependencies."""
from pathlib import Path
import sys
root=Path(sys.argv[1]);pkg=root/'app/src/main/java/br/com/cadernobiblico/pro';res=root/'app/src/main/res/drawable'
def edit(path,changes):
    s=path.read_text(encoding='utf-8')
    for old,new in changes:
        if s.count(old)!=1:raise RuntimeError(f'{path.name}: expected one match: {old[:150]}')
        s=s.replace(old,new,1)
    path.write_text(s,encoding='utf-8')
# Coherent 24dp outline icons, with no emoji or font-symbol dependency.
icons={
 'save':'M19,21 H5 Q3,21 3,19 V5 Q3,3 5,3 H16 L21,8 V19 Q21,21 19,21 M7,3 V9 H16 V3 M7,21 V14 H17 V21',
 'copy':'M8,8 H19 Q21,8 21,10 V19 Q21,21 19,21 H10 Q8,21 8,19 V10 Q8,8 10,8 M16,8 V5 Q16,3 14,3 H5 Q3,3 3,5 V14 Q3,16 5,16 H8',
 'share':'M18,8 A3,3 0 1,0 18,2 A3,3 0 1,0 18,8 M6,15 A3,3 0 1,0 6,9 A3,3 0 1,0 6,15 M18,22 A3,3 0 1,0 18,16 A3,3 0 1,0 18,22 M8.6,10.5 L15.4,6.5 M8.6,13.5 L15.4,17.5',
 'image':'M5,3 H19 Q21,3 21,5 V19 Q21,21 19,21 H5 Q3,21 3,19 V5 Q3,3 5,3 M3,17 L9,11 L14,16 L17,13 L21,17 M16,9 A2,2 0 1,0 16,5 A2,2 0 1,0 16,9',
 'compare':'M4,7 H20 M16,3 L20,7 L16,11 M20,17 H4 M8,13 L4,17 L8,21',
 'heart':'M12,21 L4.5,13.5 C-1,8 6,1 12,7 C18,1 25,8 19.5,13.5 Z',
 'pen':'M4,20 L5,14 L16,3 Q17,2 19,4 L20,5 Q22,7 21,8 L10,19 Z M14,5 L19,10',
 'cards':'M5,3 H19 V17 H5 Z M8,21 H16 M8,7 H16 M8,11 H14',
 'lock':'M6,10 H18 Q20,10 20,12 V20 H4 V12 Q4,10 6,10 M7,10 V7 A5,5 0 0,1 17,7 V10 M12,14 V17',
 'palette':'M12,3 C5,3 2,8 3,13 C4,20 13,23 15,18 C16,16 13,15 16,14 H19 C23,13 21,6 16,4 Z M7,9 L7.1,9 M11,6 L11.1,6 M16,8 L16.1,8 M6,14 L6.1,14',
 'folder':'M3,7 V20 H21 V7 H12 L9,4 H3 Z',
 'download':'M12,3 V16 M7,11 L12,16 L17,11 M4,17 V21 H20 V17',
 'mic':'M9,4 Q9,1 12,1 Q15,1 15,4 V12 Q15,15 12,15 Q9,15 9,12 Z M5,10 V12 A7,7 0 0,0 19,12 V10 M12,19 V23 M8,23 H16',
 'info':'M12,22 A10,10 0 1,0 12,2 A10,10 0 1,0 12,22 M12,10 V17 M12,6.8 L12,7',
 'history':'M3,10 A9,9 0 1,1 6,19 M3,4 V10 H9 M12,7 V12 L16,15',
 'globe':'M12,22 A10,10 0 1,0 12,2 A10,10 0 1,0 12,22 M2,12 H22 M12,2 C6,7 6,17 12,22 M12,2 C18,7 18,17 12,22',
 'map':'M3,5 L9,3 L15,6 L21,4 V19 L15,21 L9,18 L3,20 Z M9,3 V18 M15,6 V21',
 'list':'M8,5 H21 M8,12 H21 M8,19 H21 M3,5 H4 M3,12 H4 M3,19 H4',
 'check':'M4,12 L9,17 L20,6'
}
for key,path in icons.items():
    (res/f'product_{key}.xml').write_text(f'<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="24dp" android:height="24dp" android:viewportWidth="24" android:viewportHeight="24"><path android:fillColor="#00000000" android:strokeColor="#20262A" android:strokeWidth="1.7" android:strokeLineCap="round" android:strokeLineJoin="round" android:pathData="{path}"/></vector>',encoding='utf-8')
p=pkg/'MainActivity.java'
edit(p,[
 ('b.setBackground(bg(BUTTON));b.setPadding(dp(13),dp(10),dp(13),dp(10));','''b.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x24ffffff),bg(BUTTON),null));b.setElevation(0);b.setStateListAnimator(null);b.setMinWidth(0);b.setMinimumWidth(0);b.setPadding(dp(13),dp(10),dp(13),dp(10));'''),
 ('void addButton(String s,Runnable r){Button b=button(s,r);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.setMargins(0,dp(6),0,dp(6));content.addView(b,p);}', '''void addButton(String s,Runnable r){Button b=button(s,r);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.setMargins(0,dp(4),0,dp(4));
  // Plain navigation actions should not compete with primary save/read controls.
  if(!screen.equals("edit")&&!screen.equals("chapter")&&!screen.equals("pulpit")){
   GradientDrawable neutral=bg(surface());neutral.setStroke(dp(1),privacy.getBoolean("dark",false)?0xff405158:0xffe0e4e5);
   b.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x16203743),neutral,null));b.setTextColor(NAVY);
  }
  content.addView(b,p);}'''),
 ('void readingSettings(Runnable after){','void readingSettings(Runnable after){'),
 ('TextView caption=text("Tamanho: "+size,16,NAVY);form.addView(caption);','''TextView preview=new TextView(this);preview.setText("Leitura da Bíblia");preview.setTypeface(android.graphics.Typeface.SERIF);preview.setTextSize(size);preview.setPadding(dp(14),dp(14),dp(14),dp(14));preview.setTextColor("1".equals(store.setting("bible_night","0"))?0xffeeeeee:0xff202224);preview.setBackground(bg("1".equals(store.setting("bible_night","0"))?0xff121212:0xfffcfcfa));form.addView(preview);
  TextView caption=text("Tamanho da letra: "+size,16,NAVY);form.addView(caption);'''),
 ('caption.setText("Tamanho: "+(16+progress));','caption.setText("Tamanho da letra: "+(16+progress));preview.setTextSize(16+progress);'),
 ('night.setText("Fundo escuro na leitura bíblica");','night.setText("Modo escuro");'),
 ('form.addView(night);new AlertDialog.Builder(this).setTitle("Preferências de leitura")','form.addView(night);night.setOnCheckedChangeListener((v,on)->{preview.setTextColor(on?0xffeeeeee:0xff202224);preview.setBackground(bg(on?0xff121212:0xfffcfcfa));});new AlertDialog.Builder(this).setTitle("Aparência da Bíblia")'),
 ('case "home":return R.drawable.nav_home;','''case "security":return R.drawable.product_lock;case "appearance":return R.drawable.product_palette;case "folder":return R.drawable.product_folder;case "download":return R.drawable.product_download;case "backup":return R.drawable.product_save;case "recording":return R.drawable.product_mic;case "info":return R.drawable.product_info;case "history":return R.drawable.product_history;case "atlas":return R.drawable.product_map;case "home":return R.drawable.nav_home;'''),
 ('label("Importe uma segunda tradução para comparar.");addButton("Gerenciar segunda tradução",()->alternateSetup());','label("Adicione uma Bíblia pessoal para comparar.");addButton("Minhas Bíblias",()->PersonalBible.show(this,()->compareChapter(focus)));'),
 ('void importAlternate(Uri uri){','void importAlternate(Uri uri){')
])
p=pkg/'BibleReader.java'
edit(p,[
 ('TextView icon=text(symbol,25,ink);tile.addView(icon);','''ImageView icon=new ImageView(a);int resource;
  switch(label){case "Salvar":case "Salvo":resource=R.drawable.nav_star;break;case "Anotação":case "Pregar":resource=R.drawable.product_pen;break;case "Copiar":resource=R.drawable.product_copy;break;case "Compartilhar":resource=R.drawable.product_share;break;case "Imagem":resource=R.drawable.product_image;break;case "Comparar":resource=R.drawable.product_compare;break;case "Orar":resource=R.drawable.product_heart;break;case "Memorizar":resource=R.drawable.product_cards;break;default:resource=R.drawable.nav_search;}
  icon.setImageResource(resource);icon.setColorFilter(ink);icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);tile.addView(icon,new LinearLayout.LayoutParams(dp(25),dp(25)));'''),
 ('new LinearLayout.LayoutParams(dp(84),dp(68))','new LinearLayout.LayoutParams(dp(84),dp(68))')
])
p=pkg/'MoreUi.java'
edit(p,[
 ('"settings-privacy","tools"','"settings-privacy","security"'),
 ('"settings-reading","bible"','"settings-reading","appearance"'),
 ('"settings-storage","library"','"settings-storage","folder"'),
 ('"settings-backup","tools"','"settings-backup","backup"'),
 ('"more-about","bible"','"more-about","info"'),
 ('"ministry-recordings","notes"','"ministry-recordings","recording"'),
 ('"more-ministry","notes"','"more-ministry","recording"'),
 ('start("nineMenu","Mais","Estudo, oração e preparação da Palavra.");','start("nineMenu","Mais","");'),
 ('"Registre suas reflexões e pedidos"','""'),
 ('"Organize suas ideias e esboços"','""'),
 ('"Conheça o projeto"','"Apoio e créditos"'),
 ('"settings-collections","library"','"settings-collections","folder"')
])
edit(pkg/'StudyPlus.java',[('a.addButton("Interlinear — dados importados",this::interlinear);','')])
edit(pkg/'StudyTen.java',[('a.addButton("Interlinear TSV",a.plus::interlinear);','')])
edit(pkg/'StudySix.java',[('a.addButton("Curso bíblico — 12 lições",this::course);','')])
p=pkg/'SermonWorkspace.java'
edit(p,[
 ('if(organizer!=null){organizer.performClick();outlineTab.run();}','''if(organizer!=null){
    Runnable arrangeNow=()->{organizer.performClick();outlineTab.run();};
    if(a.outlineEdit.length()>0)new AlertDialog.Builder(a).setTitle("Reorganizar esboço?").setMessage("O esboço atual será substituído pelo texto reorganizado. Salve uma versão antes se quiser manter suas alterações.").setNegativeButton("Cancelar",null).setPositiveButton("Reorganizar",(d,i)->arrangeNow.run()).show();
    else arrangeNow.run();
   }''')
])
# Do not duplicate the selected personal Bible in the list.
p=pkg/'PersonalBible.java'
edit(p,[('if(!official(a)&&!a.store.setting("alternate_name","").isEmpty())','if(!official(a)&&!a.store.setting("alternate_name","").isEmpty()&&!a.store.setting("alternate_credit","").contains("Identificador: personal."))')])
# Preserve all personal imports when switching editions or importing a new USFX.
p=pkg/'TranslationCatalog.java';s=p.read_text(encoding='utf-8')
start=s.index(' static void preserveManual(');end=s.index(' static void activate(',start)
s=s[:start]+''' static boolean activePersonalPack(MainActivity a,SQLiteDatabase d){
  String key=a.store.setting("catalog.active.key","");
  return key.startsWith("personal.")&&count(d,key)>0&&a.store.setting(key+".name","").equals(a.store.setting("alternate_name",""))&&a.store.setting(key+".credit","").equals(a.store.setting("alternate_credit",""));
 }
 static void preserveManual(MainActivity a,SQLiteDatabase d){
  String name=a.store.setting("alternate_name",""),credit=a.store.setting("alternate_credit","");
  if(name.isEmpty()||isCatalog(name,credit)||activePersonalPack(a,d))return;
  if(android.database.DatabaseUtils.longForQuery(d,"SELECT COUNT(*) FROM alternate",null)==0)return;
  String key="personal."+java.util.UUID.randomUUID();
  d.execSQL("INSERT INTO cbp_translation_pack SELECT ?,book,chapter,verse,body FROM alternate",new Object[]{key});
  a.store.settingPut(key+".name",name);a.store.settingPut(key+".credit",credit);a.store.settingPut("catalog.active.key",key);
 }
 static void preserveBeforeImport(MainActivity a){
  SQLiteDatabase d=a.store.getWritableDatabase();ensure(d);d.beginTransaction();
  try{preserveManual(a,d);d.setTransactionSuccessful();}finally{d.endTransaction();}
 }
'''+s[end:]
p.write_text(s,encoding='utf-8')
edit(p,[
 ('if(!"manual".equals(key))preserveManual(a,d);','preserveManual(a,d);'),
 ('a.store.settingPut("alternate_name",title);a.store.settingPut("alternate_credit",credit);a.store.settingPut("bible.reader.version","alternate");','a.store.settingPut("alternate_name",title);a.store.settingPut("alternate_credit",credit);a.store.settingPut("catalog.active.key",key);a.store.settingPut("bible.reader.version","alternate");')
])
p=pkg/'MainActivity.java'
edit(p,[('store.replaceAlternate(in,meta[0],meta[1]);','TranslationCatalog.preserveBeforeImport(this);store.replaceAlternate(in,meta[0],meta[1]);store.settingPut("catalog.active.key","");')])
p=pkg/'PersonalBible.java'
edit(p,[
 ('!a.store.setting("alternate_credit","").contains("Identificador: personal.")','!TranslationCatalog.activePersonalPack(a,db)'),
 ('  LinearLayout p=ui.group("ARQUIVOS PESSOAIS");','  SQLiteDatabase db=a.store.getWritableDatabase();TranslationCatalog.ensure(db);\n  LinearLayout p=ui.group("ARQUIVOS PESSOAIS");'),
 ('  SQLiteDatabase db=a.store.getWritableDatabase();TranslationCatalog.ensure(db);\n  try(Cursor c=db.rawQuery','  try(Cursor c=db.rawQuery'),
 ('Conferir edição original. Identificador: "+key','Conferir edição original."')
])
# Keep accessible click sizes; keep prior data and formatting tests intact.
print("19.0.16: ícones vetoriais, botões secundários, prévia de fonte e navegação refinada.")
