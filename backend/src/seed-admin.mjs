import 'dotenv/config';
import bcrypt from 'bcryptjs';
import {Pool} from 'pg';
const {DATABASE_URL,ADMIN_USERNAME,ADMIN_PASSWORD}=process.env;
if(!DATABASE_URL||!ADMIN_USERNAME||!ADMIN_PASSWORD||ADMIN_PASSWORD.length<12) throw Error('Configure DATABASE_URL, ADMIN_USERNAME e ADMIN_PASSWORD (12+ caracteres)');
const db=new Pool({connectionString:DATABASE_URL});
try {
 const hash=await bcrypt.hash(ADMIN_PASSWORD,12);
 await db.query("INSERT INTO app_users(username,password_hash,role,status) VALUES($1,$2,'admin','active') ON CONFLICT(username) DO UPDATE SET password_hash=EXCLUDED.password_hash,role='admin',status='active'",[ADMIN_USERNAME,hash]);
 console.log('Administrador cadastrado ou atualizado');
} finally {await db.end();}
