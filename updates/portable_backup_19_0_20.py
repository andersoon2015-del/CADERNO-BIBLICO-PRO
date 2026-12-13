#!/usr/bin/env python3
"""Portable backup v6: preserve all imported translation packs and EBD attachments."""
from pathlib import Path
import sys
root=Path(sys.argv[1]);pkg=root/'app/src/main/java/br/com/cadernobiblico/pro'
def edit(p,changes):
    s=p.read_text(encoding='utf-8')
    for old,new in changes:
        if s.count(old)!=1: raise RuntimeError(f'{p.name}: expected one match: {old[:120]}')
        s=s.replace(old,new,1)
    p.write_text(s,encoding='utf-8')
p=pkg/'FullBackup.java'
edit(p,[
 ('"recordings","journal"};','"recordings","journal","cbp_translation_pack","ebd_files"};'),
 ('"answered_date","updated"}};','"answered_date","updated"},{"pack","book","chapter","verse","body"},{"id","lesson_key","title","path","kind"}};'),
 ('private static boolean numeric(String col)','''private static void ensure(SQLiteDatabase db){TranslationCatalog.ensure(db);EbdFiles.ensure(db);}
 private static String pathEntry(int t,long id,String kind)throws IOException{return t==11?AudioTools.entry(id):t==14?EbdFiles.entry(id,kind):bookEntry(id,kind);}
 private static boolean numeric(String col)'''),
 ('SQLiteDatabase db=store.getWritableDatabase();db.beginTransaction();try(ZipOutputStream','SQLiteDatabase db=store.getWritableDatabase();ensure(db);db.beginTransaction();try(ZipOutputStream'),
 ('new JSONObject().put("format","caderno-biblico-full-v5")','new JSONObject().put("format","caderno-biblico-full-v6")'),
 ('String key=TABLES[t].equals("recordings")?AudioTools.entry(c.getLong(0)):bookEntry(c.getLong(0),c.getString(3));','String key=pathEntry(t,c.getLong(0),t==11?"":c.getString(t==14?4:3));'),
 ('Set<String> notes=new HashSet<>();boolean[][] coverage=','Set<String> notes=new HashSet<>();Set<String> lessons=new HashSet<>();boolean[][] coverage='),
 ('else if(t==7){key=r.getString("key");}else if(t==8)','''else if(t==7){key=r.getString("key");try{if(StudySixTools.TYPES[2].equals(new JSONObject(r.getString("value")).optString("type")))lessons.add(key);}catch(Exception ignored){}}
    else if(t==13){String pack=r.getString("pack");if(pack.isEmpty()||pack.length()>160)throw new IOException("Identificador de tradução inválido");StudySeventeenTools.reference(r.getLong("book"),r.getLong("chapter"),r.getString("verse"));String body=r.getString("body");if(body.trim().isEmpty()||body.length()>32768)throw new IOException("Texto de tradução inválido");key=pack+":"+r.getLong("book")+":"+r.getLong("chapter")+":"+r.getString("verse");}
    else if(t==14){key=StudySeventeenTools.id(r.getLong("id"));if(!lessons.contains(r.getString("lesson_key"))||!EbdFiles.TYPES.contains(r.getString("kind")))throw new IOException("Anexo EBD inválido ou aula ausente");}
    else if(t==8)'''),
 ('caderno-biblico-full-v[1-5]','caderno-biblico-full-v[1-6]'),
 ('version==4?12:TABLES.length','version==4?12:version==5?13:TABLES.length'),
 ('if(TABLES[t].equals("books")||TABLES[t].equals("recordings")){String key=t==3?bookEntry(row.getLong("id"),row.getString("kind")):AudioTools.entry(row.getLong("id"));','if(t==3||t==11||t==14){String key=pathEntry(t,row.getLong("id"),t==11?"":row.getString("kind"));'),
 ('Map<String,File> incoming=new LinkedHashMap<>();','File ebdDir=EbdFiles.dir(context);Map<String,File> incoming=new LinkedHashMap<>();'),
 ('if(!legacy&&!v2&&!v3&&!v4&&!format.equals("caderno-biblico-full-v5"))','boolean v5=format.equals("caderno-biblico-full-v5");if(!legacy&&!v2&&!v3&&!v4&&!v5&&!format.equals("caderno-biblico-full-v6"))'),
 ('validateRows(root,legacy?4:v2?8:v3?11:v4?12:TABLES.length);','validateRows(root,legacy?4:v2?8:v3?11:v4?12:v5?13:TABLES.length);'),
 ('}}ZipEntry e;while((e=z.getNextEntry())!=null)','''}}if(!legacy&&!v2&&!v3&&!v4&&!v5){JSONArray files=root.getJSONArray("ebd_files");for(int i=0;i<files.length();i++){JSONObject r=files.getJSONObject(i);String key=EbdFiles.entry(r.getLong("id"),r.getString("kind"));if(!key.equals(r.getString("path"))||!expected.add(key))throw new IOException("Anexo EBD duplicado ou inválido");}}
  ZipEntry e;while((e=z.getNextEntry())!=null)'''),
 ('new File(key.startsWith("recordings/")?audioDir:dir,','new File(key.startsWith("recordings/")?audioDir:key.startsWith("ebd_files/")?ebdDir:dir,'),
 ('if(key.startsWith("recordings/")&&f.length()==0)','if((key.startsWith("recordings/")||key.startsWith("ebd_files/"))&&f.length()==0)'),
 ('SQLiteDatabase db=store.getWritableDatabase();db.beginTransaction();try{try(Cursor c=db.query("books"','SQLiteDatabase db=store.getWritableDatabase();ensure(db);db.beginTransaction();try{try(Cursor c=db.query("books"'),
 ('for(int t=0;t<TABLES.length;t++){db.delete(TABLES[t],null,null);','try(Cursor c=db.query("ebd_files",new String[]{"path"},null,null,null,null,null)){while(c.moveToNext())old.add(new File(c.getString(0)));}for(int t=0;t<TABLES.length;t++){db.delete(TABLES[t],null,null);'),
 ('||v4&&t>=12)?new JSONArray()','||v4&&t>=12||v5&&t>=13)?new JSONArray()'),
 ('||audioDir.getCanonicalFile().equals(f.getCanonicalFile().getParentFile()))f.delete();','||audioDir.getCanonicalFile().equals(f.getCanonicalFile().getParentFile())||ebdDir.getCanonicalFile().equals(f.getCanonicalFile().getParentFile()))f.delete();')
])
# Extend all matching archive size checks together; still retain per-file and manifest safeguards.
for filename,old,new in [('FullBackup.java','MAX_TOTAL=500L*1024*1024','MAX_TOTAL=1024L*1024*1024'),('StudyThirteenTools.java','MAX_TOTAL=500L*1024*1024','MAX_TOTAL=1024L*1024*1024'),('SecureBackup.java','MAX=550L*1024*1024','MAX=1100L*1024*1024')]:
    edit(pkg/filename,[(old,new)])
p=pkg/'StudyThirteenTools.java'
edit(p,[('name.startsWith("recordings/")&&len==0','(name.startsWith("recordings/")||name.startsWith("ebd_files/"))&&len==0')])
# Update labels; preserve existing encryption and legacy backup controls.
p=pkg/'MainActivity.java'
s=p.read_text(encoding='utf-8')
s=s.replace('heading("Backup e restauração");','heading("Transferência e backup");',1)
s=s.replace('Exportar backup completo ZIP','Exportar todos os dados (ZIP)')
s=s.replace('Restaurar backup completo ZIP','Restaurar todos os dados (ZIP)')
s=s.replace('O backup completo ZIP inclui gravações','O backup completo ZIP inclui todas as traduções pessoais armazenadas, materiais das aulas EBD, conquistas, agenda e gravações')
s=s.replace('O arquivo não é criptografado. Restaurar substitui os dados atuais.','Limite total descompactado: 1 GB, conforme espaço livre; 100 MB por arquivo e 64 MB de dados textuais. O arquivo não é criptografado. Guarde uma cópia fora do aparelho. Restaurar substitui os dados atuais.')
p.write_text(s,encoding='utf-8')
# Existing protected verification message must reflect the new capacity.
p=pkg/'StudyFourteen.java'
s=p.read_text(encoding='utf-8').replace('Reserve pelo menos 678 MiB livres para a verificação protegida.','Libere espaço para verificar o backup protegido de até 1.100 MiB.')
p.write_text(s,encoding='utf-8')
print('Backup v6: traduções, anexos e dados locais, restauração de versões anteriores.')
