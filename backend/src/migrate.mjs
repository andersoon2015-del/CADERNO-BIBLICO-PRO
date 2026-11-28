import 'dotenv/config';
import fs from 'node:fs';
import {fileURLToPath} from 'node:url';
import {Pool} from 'pg';
if (!process.env.DATABASE_URL) throw Error('Configure DATABASE_URL');
const db=new Pool({connectionString:process.env.DATABASE_URL});
try {
 const sql=fs.readFileSync(fileURLToPath(new URL('../sql/001_base.sql',import.meta.url)),'utf8');
 await db.query(sql);
 console.log('Migração aplicada');
} finally {await db.end();}
