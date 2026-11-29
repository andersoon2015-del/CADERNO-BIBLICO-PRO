import 'dotenv/config';
import express from 'express';
import cors from 'cors';
import helmet from 'helmet';
import bcrypt from 'bcryptjs';
import jwt from 'jsonwebtoken';
import rateLimit from 'express-rate-limit';
import {createDbPool} from './db.mjs';
import {z} from 'zod';
import {createPlaybackRouter} from './playback.mjs';
import {createImportsRouter} from './imports.mjs';
import {createEpgRouter} from './epg.mjs';
import {createFavoritesRouter} from './favorites.mjs';
import {createPaymentsRouter} from './payments.mjs';

const {JWT_SECRET,ADMIN_ORIGIN='http://localhost:5173',PORT='4000'}=process.env;
if(!JWT_SECRET||JWT_SECRET.length<32) throw Error('Configure JWT_SECRET (32+ caracteres)');
const db=createDbPool();
const app=express(); app.use(helmet()); app.use(express.json({limit:'1.5mb'}));
app.use(cors({origin:ADMIN_ORIGIN.split(',').map(x=>x.trim())}));
const wrap=fn=>(req,res,next)=>Promise.resolve(fn(req,res,next)).catch(next);
const auth=wrap(async(req,res,next)=>{
 const raw=req.headers.authorization?.replace(/^Bearer /i,'');
 if(!raw)return res.status(401).json({error:'Acesso não autorizado'});
 let claims;
 try{claims=jwt.verify(raw,JWT_SECRET,{algorithms:['HS256']});}
 catch{return res.status(401).json({error:'Sessão inválida'});}
 const {rows}=await db.query('SELECT token_version FROM app_users WHERE id=$1',[claims.sub]);
 if(!rows[0]||!Number.isSafeInteger(claims.ver)||claims.ver!==rows[0].token_version)
   return res.status(401).json({error:'Sessão revogada'});
 req.user=claims;next();
});
const admin=(req,res,next)=>req.user.role==='admin'?next():res.status(403).json({error:'Sem permissão'});
const loginSchema=z.object({username:z.string().min(1).max(120),password:z.string().min(1)});
const clientSchema=z.object({username:z.string().min(3).max(80),password:z.string().min(8),expires_at:z.string().datetime({offset:true}).nullable().optional()});
const contentSchema=z.object({title:z.string().min(1).max(250),kind:z.enum(['live','movie','series','anime']),synopsis:z.string().max(4000).default(''),stream_url:z.string().url().max(3000).nullable().optional(),published:z.boolean().default(false)});
const limiter=rateLimit({windowMs:15*60*1000,limit:process.env.NODE_ENV==='test'?150:15,standardHeaders:'draft-7',legacyHeaders:false});
app.get('/health',(_req,res)=>res.json({ok:true,service:'nexus-play-api'}));
app.get('/health/ready',wrap(async(_req,res)=>{
 const [connection,tables]=await Promise.all([
  db.query('SELECT 1'),
  db.query("SELECT to_regclass('public.app_users') AS users, to_regclass('public.contents') AS catalog, to_regclass('public.favorites') AS favorites, to_regclass('public.payments') AS payments, to_regclass('public.payment_events') AS payment_events, to_regclass('public.subscription_events') AS subscription_events, to_regclass('public.playback_sessions') AS sessions")
 ]);
 const ready=connection.rowCount===1&&Object.values(tables.rows[0]||{}).every(Boolean);
 res.status(ready?200:503).json({ready});
}));
app.post('/auth/login',limiter,wrap(async(req,res)=>{
 const input=loginSchema.safeParse(req.body);if(!input.success)return res.status(400).json({error:'Dados inválidos'});
 const {rows}=await db.query('SELECT id,username,password_hash,role,status,expires_at,token_version FROM app_users WHERE username=$1',[input.data.username]);
 const user=rows[0];if(!user||!await bcrypt.compare(input.data.password,user.password_hash))return res.status(401).json({error:'Credenciais inválidas'});
 if(user.status!=='active'||user.role==='client'&&(!user.expires_at||new Date(user.expires_at)<=new Date()))return res.status(403).json({error:'Acesso bloqueado ou vencido'});
 const token=jwt.sign({sub:user.id,role:user.role,ver:user.token_version},JWT_SECRET,{algorithm:'HS256',expiresIn:'12h'});
 res.json({token,role:user.role,expires_at:user.expires_at});
}));
app.get('/auth/me',auth,wrap(async(req,res)=>{
 const {rows}=await db.query('SELECT id,username,role,status,expires_at FROM app_users WHERE id=$1',[req.user.sub]);
 if(!rows[0])return res.status(401).json({error:'Conta inexistente'});res.json(rows[0]);
}));
const allowed=wrap(async(req,res,next)=>{
 const {rows}=await db.query('SELECT role,status,expires_at FROM app_users WHERE id=$1',[req.user.sub]);
 const u=rows[0];if(!u||u.status!=='active'||u.role==='client'&&(!u.expires_at||new Date(u.expires_at)<=new Date()))return res.status(403).json({error:'Assinatura inativa'});
 req.user.role=u.role;next();
});
const ownPasswordSchema=z.object({current_password:z.string().min(1),new_password:z.string().min(12).max(200)}).strict();
app.post('/auth/change-password',auth,allowed,limiter,wrap(async(req,res)=>{
 const input=ownPasswordSchema.safeParse(req.body);
 if(!input.success)return res.status(400).json({error:'Informe a senha atual e nova senha de 12 a 200 caracteres'});
 const {current_password,new_password}=input.data;
 if(current_password===new_password)return res.status(400).json({error:'A nova senha deve ser diferente'});
 const {rows}=await db.query('SELECT password_hash FROM app_users WHERE id=$1',[req.user.sub]);
 if(!rows[0]||!await bcrypt.compare(current_password,rows[0].password_hash))
  return res.status(403).json({error:'Senha atual incorreta'});
 const hash=await bcrypt.hash(new_password,12);
 const result=await db.query(
  'UPDATE app_users SET password_hash=$2,token_version=token_version+1 WHERE id=$1 AND password_hash=$3 RETURNING id',
  [req.user.sub,hash,rows[0].password_hash]
 );
 if(!result.rowCount)return res.status(409).json({error:'Senha alterada em outra sessão; entre novamente'});
 res.json({ok:true,requires_login:true});
}));
app.get('/catalog',auth,allowed,wrap(async(req,res)=>{
 const {rows}=await db.query('SELECT id,title,kind,synopsis,logo_url,group_name,(stream_url IS NOT NULL AND stream_url <> \'\') AS has_stream FROM contents WHERE published=true ORDER BY created_at DESC LIMIT 1000');
 res.json(rows);
}));
app.get('/admin/dashboard',auth,allowed,admin,wrap(async(_req,res)=>{
 const [a,b]=await Promise.all([
  db.query("SELECT count(*) FILTER(WHERE status='active' AND expires_at>now())::int AS active,count(*) FILTER(WHERE status='blocked')::int AS blocked,count(*) FILTER(WHERE expires_at<=now())::int AS expired FROM app_users WHERE role='client'"),
  db.query('SELECT count(*)::int AS total,count(*) FILTER(WHERE published)::int AS published FROM contents')
 ]);
 res.json({clients:a.rows[0],contents:b.rows[0]});
}));
app.get('/admin/subscriptions/attention',auth,allowed,admin,wrap(async(_req,res)=>{
 const [totals,list]=await Promise.all([
  db.query(
   "SELECT count(*) FILTER(WHERE expires_at<=now())::int AS expired_count, count(*) FILTER(WHERE expires_at>now() AND expires_at<=now()+interval '7 days')::int AS expiring_soon_count FROM app_users WHERE role='client' AND status='active' AND expires_at IS NOT NULL"
  ),
  db.query(
   "SELECT id,username,expires_at,CASE WHEN expires_at<=now() THEN 'expired' ELSE 'soon' END AS urgency FROM app_users WHERE role='client' AND status='active' AND expires_at IS NOT NULL AND expires_at<=now()+interval '7 days' ORDER BY expires_at ASC LIMIT 100"
  )
 ]);
 res.json({summary:totals.rows[0],clients:list.rows,limit:100,window_days:7});
}));
const clientSearchSchema=z.object({
 q:z.string().max(80).default(''),
 filter:z.enum(['all','active','blocked','expired','soon']).default('all'),
 limit:z.coerce.number().int().min(1).max(100).default(30),
 offset:z.coerce.number().int().min(0).max(100000).default(0)
}).strict();
const clientWhere=String.raw`WHERE role='client' AND ($1='' OR strpos(lower(username),lower($1))>0)
  AND ($2='all'
   OR ($2='active' AND status='active' AND expires_at>now())
   OR ($2='blocked' AND status='blocked')
   OR ($2='expired' AND status='active' AND expires_at<=now())
   OR ($2='soon' AND status='active' AND expires_at>now() AND expires_at<=now()+interval '7 days'))`;
app.get('/admin/clients/search',auth,allowed,admin,wrap(async(req,res)=>{
 const parsed=clientSearchSchema.safeParse(req.query);
 if(!parsed.success)return res.status(400).json({error:'Filtros de clientes inválidos'});
 const {q,filter,limit,offset}=parsed.data;

 const [count,items]=await Promise.all([
  db.query('SELECT count(*)::int AS total FROM app_users '+clientWhere,[q,filter]),
  db.query('SELECT id,username,status,expires_at,created_at FROM app_users '+clientWhere+' ORDER BY created_at DESC,id DESC LIMIT $3 OFFSET $4',[q,filter,limit,offset])
 ]);
 res.json({items:items.rows,total:count.rows[0].total,limit,offset});
}));
const clientExportSchema=clientSearchSchema.pick({q:true,filter:true});
const csvCell=value=>{
 const raw=String(value??'');
 // Não permitir fórmulas ao abrir campos em aplicativos de planilhas.
 const guarded=/^[\s]*[=+\-@]/.test(raw)?'\''+raw:raw;
 return '"'+guarded.replaceAll('"','""')+'"';
};
app.get('/admin/clients/export',auth,allowed,admin,wrap(async(req,res)=>{
 const parsed=clientExportSchema.safeParse(req.query);
 if(!parsed.success)return res.status(400).json({error:'Filtros de exportação inválidos'});
 const {q,filter}=parsed.data;
 const {rows:[counter]}=await db.query(
  'SELECT count(*)::int AS total FROM app_users '+clientWhere,[q,filter]
 );
 if(counter.total>5000)return res.status(409).json({error:'Mais de 5000 clientes encontrados; refine a pesquisa para exportar'});
 const {rows}=await db.query(
  'SELECT username,status,expires_at,created_at FROM app_users '+clientWhere+
  ' ORDER BY created_at DESC,id DESC LIMIT 5000',[q,filter]
 );
 const lines=[
  ['Login','Situação','Vencimento (UTC)','Cadastro (UTC)'].map(csvCell).join(';'),
  ...rows.map(client=>[
   client.username,client.status,
   client.expires_at?new Date(client.expires_at).toISOString():'',
   new Date(client.created_at).toISOString()
  ].map(csvCell).join(';'))
 ];
 res.set('Content-Type','text/csv; charset=utf-8');
 res.set('Content-Disposition','attachment; filename="nexus-play-clientes.csv"');
 res.set('Cache-Control','private, no-store');
 res.send('\uFEFF'+lines.join('\r\n')+'\r\n');
}));
app.get('/admin/clients',auth,allowed,admin,wrap(async(_req,res)=>{
 const {rows}=await db.query("SELECT id,username,status,expires_at,created_at FROM app_users WHERE role='client' ORDER BY created_at DESC LIMIT 500");res.json(rows);
}));
app.post('/admin/clients',auth,allowed,admin,wrap(async(req,res)=>{
 const x=clientSchema.safeParse(req.body);if(!x.success)return res.status(400).json({error:'Dados inválidos'});
 const hash=await bcrypt.hash(x.data.password,12);
 const {rows}=await db.query("INSERT INTO app_users(username,password_hash,role,expires_at) VALUES($1,$2,'client',$3) RETURNING id,username,status,expires_at",[x.data.username,hash,x.data.expires_at??null]);
 res.status(201).json(rows[0]);
}));
app.patch('/admin/clients/:id',auth,allowed,admin,wrap(async(req,res)=>{
 const id=z.string().uuid().safeParse(req.params.id);
 const x=z.object({status:z.enum(['active','blocked']).optional(),expires_at:z.string().datetime({offset:true}).nullable().optional()}).strict().safeParse(req.body);
 if(!id.success||!x.success||Object.keys(x.data).length===0)return res.status(400).json({error:'Dados inválidos'});
 const conn=await db.connect();
 try{
  await conn.query('BEGIN');
  const {rows}=await conn.query(
   "UPDATE app_users SET status=COALESCE($2,status),expires_at=CASE WHEN $3 THEN $4::timestamptz ELSE expires_at END,token_version=CASE WHEN $2='blocked' AND status<>'blocked' THEN token_version+1 ELSE token_version END WHERE id=$1 AND role='client' RETURNING id,username,status,expires_at",
   [id.data,x.data.status??null,Object.hasOwn(x.data,'expires_at'),x.data.expires_at??null]
  );
  if(!rows[0]){await conn.query('ROLLBACK');return res.status(404).json({error:'Cliente não encontrado'});}
  if(x.data.status==='blocked'){
   await conn.query('UPDATE playback_sessions SET stopped_at=now() WHERE user_id=$1 AND stopped_at IS NULL',[id.data]);
  }
  await conn.query('COMMIT');
  res.json(rows[0]);
 }catch(error){await conn.query('ROLLBACK').catch(()=>{});throw error;}
 finally{conn.release();}
}));
const renewalSchema=z.object({days:z.number().int().min(1).max(365)}).strict();
app.post('/admin/clients/:id/renew',auth,allowed,admin,wrap(async(req,res)=>{
 const id=z.string().uuid().safeParse(req.params.id);
 const body=renewalSchema.safeParse(req.body);
 if(!id.success||!body.success)return res.status(400).json({error:'Informe um cliente e prazo de 1 a 365 dias'});
 const conn=await db.connect();
 try{
  await conn.query('BEGIN');
  const result=await conn.query(
   "UPDATE app_users SET expires_at=GREATEST(COALESCE(expires_at,now()),now())+($2::int * interval '1 day'),status='active' WHERE id=$1 AND role='client' RETURNING id,username,status,expires_at",
   [id.data,body.data.days]
  );
  if(!result.rowCount){await conn.query('ROLLBACK');return res.status(404).json({error:'Cliente não encontrado'});}
  await conn.query('INSERT INTO subscription_events(client_id,actor_id,days,expires_at) VALUES($1,$2,$3,$4)',
   [id.data,req.user.sub,body.data.days,result.rows[0].expires_at]);
  await conn.query('COMMIT');
  res.json(result.rows[0]);
 }catch(error){await conn.query('ROLLBACK').catch(()=>{});throw error;}
 finally{conn.release();}
}));
app.get('/admin/subscriptions/audit',auth,allowed,admin,wrap(async(_req,res)=>{
 const {rows}=await db.query(
  'SELECT e.id,e.client_id,c.username AS client_name,a.username AS actor,e.days,e.expires_at,e.created_at FROM subscription_events e JOIN app_users c ON c.id=e.client_id JOIN app_users a ON a.id=e.actor_id ORDER BY e.created_at DESC,e.id DESC LIMIT 200'
 );
 res.json(rows);
}));
const passwordResetSchema=z.object({password:z.string().min(12).max(200)}).strict();
app.post('/admin/clients/:id/reset-password',auth,allowed,admin,wrap(async(req,res)=>{
 const id=z.string().uuid().safeParse(req.params.id);
 const body=passwordResetSchema.safeParse(req.body);
 if(!id.success||!body.success)return res.status(400).json({error:'Informe um cliente e senha de 12 a 200 caracteres'});
 const passwordHash=await bcrypt.hash(body.data.password,12);
 const result=await db.query(
  "UPDATE app_users SET password_hash=$2,token_version=token_version+1 WHERE id=$1 AND role='client' RETURNING id,username",
  [id.data,passwordHash]
 );
 if(!result.rowCount)return res.status(404).json({error:'Cliente não encontrado'});
 res.json({ok:true,id:result.rows[0].id});
}));
app.get('/admin/contents',auth,allowed,admin,wrap(async(_req,res)=>{const {rows}=await db.query('SELECT id,title,kind,synopsis,published,created_at FROM contents ORDER BY created_at DESC LIMIT 500');res.json(rows);}));
app.post('/admin/contents',auth,allowed,admin,wrap(async(req,res)=>{
 const x=contentSchema.safeParse(req.body);if(!x.success)return res.status(400).json({error:'Dados inválidos'});
 const {rows}=await db.query('INSERT INTO contents(title,kind,synopsis,stream_url,published) VALUES($1,$2,$3,$4,$5) RETURNING id,title,kind,published',[x.data.title,x.data.kind,x.data.synopsis,x.data.stream_url??null,x.data.published]);res.status(201).json(rows[0]);
}));
const contentPatchSchema=z.object({
 title:z.string().min(1).max(250).optional(),
 kind:z.enum(['live','movie','series','anime']).optional(),
 synopsis:z.string().max(4000).optional(),
 published:z.boolean().optional(),
 stream_url:z.string().url().max(3000).nullable().optional()
}).strict().refine(x=>Object.keys(x).length>0);
app.patch('/admin/contents/:id',auth,allowed,admin,wrap(async(req,res)=>{
 const id=z.string().uuid().safeParse(req.params.id);
 const parsed=contentPatchSchema.safeParse(req.body);
 if(!id.success||!parsed.success)return res.status(400).json({error:'Dados do conteúdo inválidos'});
 const x=parsed.data;
 const conn=await db.connect();
 try{
  await conn.query('BEGIN');
  const update=await conn.query(
   "UPDATE contents SET title=COALESCE($2,title),kind=COALESCE($3,kind),synopsis=COALESCE($4,synopsis),published=COALESCE($5,published),stream_url=CASE WHEN $6 THEN $7 ELSE stream_url END WHERE id=$1 RETURNING id,title,kind,synopsis,published,created_at",
   [id.data,x.title??null,x.kind??null,x.synopsis??null,x.published??null,
    Object.prototype.hasOwnProperty.call(x,'stream_url'),x.stream_url??null]
  );
  if(!update.rows.length){await conn.query('ROLLBACK');return res.status(404).json({error:'Conteúdo não encontrado'});}
  // Ocultar ou trocar a origem invalida sessões autorizadas anteriormente.
  if(x.published===false||Object.hasOwn(x,'stream_url')){
   await conn.query('UPDATE playback_sessions SET stopped_at=now() WHERE content_id=$1 AND stopped_at IS NULL',[id.data]);
  }
  await conn.query('COMMIT');
  res.json(update.rows[0]);
 }catch(error){await conn.query('ROLLBACK').catch(()=>{});throw error;}
 finally{conn.release();}
}));

app.use(createPlaybackRouter({db,auth,allowed,admin,wrap}));
app.use(createImportsRouter({db,auth,allowed,admin,wrap}));
app.use(createEpgRouter({db,auth,allowed,admin,wrap}));
app.use(createFavoritesRouter({db,auth,allowed,wrap}));
app.use(createPaymentsRouter({db,auth,allowed,admin,wrap}));
app.use((err,req,res,next)=>{console.error('Erro na API:',err.code||err.message);res.status(err.code==='23505'?409:500).json({error:err.code==='23505'?'Já existe cadastro com esses dados':'Erro interno'});});
app.listen(Number(PORT),()=>console.log('Nexus Play API na porta '+PORT));
