import {Pool} from 'pg';
import {randomUUID} from 'node:crypto';
import {hashPassword} from './auth.mjs';
const name = process.env.NEXUS_ADMIN_USERNAME;
const pass = process.env.NEXUS_ADMIN_PASSWORD;
if(!process.env.DATABASE_URL||!name||!pass||name.length>80){console.error('Configure DATABASE_URL, NEXUS_ADMIN_USERNAME e NEXUS_ADMIN_PASSWORD');process.exit(1);}
const pool=new Pool({connectionString:process.env.DATABASE_URL,ssl:process.env.DATABASE_SSL==='true'?{rejectUnauthorized:true}:undefined});
try{
  const hash=hashPassword(pass);
  await pool.query(`INSERT INTO users(id,username,password_hash,role) VALUES($1,$2,$3,'admin')
  ON CONFLICT(username) DO UPDATE SET password_hash=EXCLUDED.password_hash,role='admin',active=true,token_version=users.token_version+1`,[randomUUID(),name,hash]);
  console.log('Administrador criado ou atualizado.');
}catch(e){console.error('Falha ao configurar administrador:',e.message);process.exitCode=1;}finally{await pool.end();}
