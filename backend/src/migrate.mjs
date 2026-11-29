import 'dotenv/config';
import fs from 'node:fs';
import {fileURLToPath} from 'node:url';
import {Pool} from 'pg';
if (!process.env.DATABASE_URL) throw Error('Configure DATABASE_URL');
const db=new Pool({connectionString:process.env.DATABASE_URL});
try {
 for (const filename of ['001_base.sql','002_playback.sql','003_imports.sql','004_epg.sql','005_favorites.sql','006_payments.sql']) {
   const sql=fs.readFileSync(fileURLToPath(new URL('../sql/'+filename,import.meta.url)),'utf8');
   await db.query(sql);
 }
 console.log('Migração aplicada');
} finally {await db.end();}
