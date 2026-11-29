import 'dotenv/config';
import fs from 'node:fs';
import {fileURLToPath} from 'node:url';
import {createDbPool} from './db.mjs';
const db=createDbPool();
try {
 for (const filename of ['001_base.sql','002_playback.sql','003_imports.sql','004_epg.sql','005_favorites.sql','006_payments.sql','007_payment_audit.sql','008_session_revocation.sql','009_subscription_events.sql']) {
   const sql=fs.readFileSync(fileURLToPath(new URL('../sql/'+filename,import.meta.url)),'utf8');
   await db.query(sql);
 }
 console.log('Migração aplicada');
} finally {await db.end();}
