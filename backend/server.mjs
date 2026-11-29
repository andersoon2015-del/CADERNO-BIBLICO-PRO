import http from 'node:http';
import {readFile} from 'node:fs/promises';
import {randomUUID} from 'node:crypto';
import {Pool} from 'pg';
import {hashPassword,verifyPassword,issueToken,readToken} from './auth.mjs';

const port=Number(process.env.PORT||4000);
const secret=process.env.NEXUS_JWT_SECRET;
if(!process.env.DATABASE_URL||!secret||Buffer.byteLength(secret)<32){
  console.error('Configure DATABASE_URL e NEXUS_JWT_SECRET com pelo menos 32 bytes');process.exit(1);
}
const pool=new Pool({connectionString:process.env.DATABASE_URL,
  ssl:process.env.DATABASE_SSL==='true'?{rejectUnauthorized:true}:undefined});
const UUID=/^[a-f\d]{8}-[a-f\d]{4}-[1-8][a-f\d]{3}-[89ab][a-f\d]{3}-[a-f\d]{12}$/i;
const allowedKinds=new Set(['live','movie','series','anime']);
function send(res,status,data){
  res.writeHead(status,{'Content-Type':'application/json; charset=utf-8','Cache-Control':'no-store',
    'X-Content-Type-Options':'nosniff','Referrer-Policy':'no-referrer'});
  res.end(JSON.stringify(data));
}
async function body(req){
  let raw='';for await(const chunk of req){
    raw+=chunk;if(raw.length>65536)throw Object.assign(Error('Corpo muito grande'),{status:413});
  }
  try{return JSON.parse(raw||'{}');}catch{throw Object.assign(Error('JSON inválido'),{status:400});}
}
function fail(status,message){throw Object.assign(Error(message),{status});}
function validString(x,max=250){return typeof x==='string'&&x.trim().length>0&&x.length<=max;}
async function requireUser(req,admin=false){
  const match=/^Bearer (.+)$/.exec(req.headers.authorization||'');
  const token=readToken(match?.[1],secret);
  if(!token)fail(401,'Sessão inválida ou expirada');
  const r=await pool.query('SELECT id,username,role,active,expires_at FROM users WHERE id=$1',[token.sub]);
  const u=r.rows[0];
  if(!u||!u.active|| (u.expires_at&&new Date(u.expires_at).getTime()<=Date.now()))fail(403,'Conta inativa ou expirada');
  if(admin&&u.role!=='admin')fail(403,'Apenas administradores');
  return u;
}
function uuid(x){if(!UUID.test(x))fail(400,'Identificador inválido');return x;}
async function handler(req,res){
  const pathname=new URL(req.url||'/', 'http://localhost').pathname;
  const method=req.method||'GET';
  if(pathname==='/health'&&method==='GET'){send(res,200,{ok:true});return;}
  if(pathname==='/admin'&&method==='GET'){
    const html=await readFile(new URL('./admin.html',import.meta.url));
    res.writeHead(200,{'Content-Type':'text/html; charset=utf-8','Cache-Control':'no-store',
      'Content-Security-Policy':"default-src 'self'; script-src 'self'; style-src 'self' 'unsafe-inline'; connect-src 'self'; object-src 'none'; base-uri 'none'; frame-ancestors 'none'",
      'X-Frame-Options':'DENY','X-Content-Type-Options':'nosniff'});
    res.end(html);return;
  }
  if(pathname==='/admin.js'&&method==='GET'){
    const js=await readFile(new URL('./admin.js',import.meta.url));
    res.writeHead(200,{'Content-Type':'text/javascript; charset=utf-8','Cache-Control':'no-store','X-Content-Type-Options':'nosniff'});
    res.end(js);return;
  }
  if(pathname==='/auth/login'&&method==='POST'){
    const p=await body(req);
    if(!validString(p.username,80)||!validString(p.password,256))fail(400,'Credenciais inválidas');
    const r=await pool.query('SELECT * FROM users WHERE username=$1',[p.username.trim()]);
    const user=r.rows[0];
    if(!user||!verifyPassword(p.password,user.password_hash))fail(401,'Usuário ou senha inválidos');
    if(!user.active||(user.expires_at&&new Date(user.expires_at).getTime()<=Date.now()))fail(403,'Conta desativada ou vencida');
    send(res,200,{token:issueToken(user,secret),role:user.role,username:user.username});return;
  }
  if(pathname==='/catalog'&&method==='GET'){
    await requireUser(req);
    const r=await pool.query("SELECT id,title,kind,synopsis,(stream_url IS NOT NULL AND stream_url <> '') AS has_stream FROM content WHERE published=true ORDER BY created_at DESC LIMIT 1000");
    send(res,200,r.rows);return;
  }
  if(pathname==='/favorites'&&method==='GET'){
    const u=await requireUser(req);
    const r=await pool.query('SELECT f.content_id FROM favorites f JOIN content c ON c.id=f.content_id WHERE f.user_id=$1 AND c.published=true',[u.id]);
    send(res,200,r.rows.map(x=>x.content_id));return;
  }
  const fav=/^\/favorites\/([^/]+)$/.exec(pathname);
  if(fav&&['POST','DELETE'].includes(method)){
    const u=await requireUser(req),id=uuid(fav[1]);
    if(method==='POST'){
      const result=await pool.query('INSERT INTO favorites(user_id,content_id) SELECT $1,id FROM content WHERE id=$2 AND published=true ON CONFLICT DO NOTHING',[u.id,id]);
      if(!result.rowCount) {
        const exists=await pool.query('SELECT 1 FROM content WHERE id=$1 AND published=true',[id]);
        if(!exists.rowCount)fail(404,'Conteúdo indisponível');
      }
    }else await pool.query('DELETE FROM favorites WHERE user_id=$1 AND content_id=$2',[u.id,id]);
    send(res,200,{ok:true});return;
  }
  if(pathname==='/playback/start'&&method==='POST'){
    const u=await requireUser(req),p=await body(req);
    uuid(p.content_id);
    if(!validString(p.device_id,200))fail(400,'Dispositivo inválido');
    const result=await pool.query("SELECT stream_url FROM content WHERE id=$1 AND published=true AND stream_url IS NOT NULL AND stream_url <> ''",[p.content_id]);
    if(!result.rows[0])fail(404,'Conteúdo sem transmissão autorizada');
    // Restringir contas a duas sessões válidas simultâneas.
    const client=await pool.connect();
    let sessionId;
    try{
      await client.query('BEGIN');
      await client.query('SELECT id FROM users WHERE id=$1 FOR UPDATE',[u.id]);
      await client.query('DELETE FROM playback_sessions WHERE user_id=$1 AND expires_at<NOW()',[u.id]);
      const count=await client.query('SELECT COUNT(*)::int AS total FROM playback_sessions WHERE user_id=$1',[u.id]);
      if(count.rows[0].total>=2)fail(429,'Limite de duas reproduções simultâneas');
      sessionId=randomUUID();
      await client.query("INSERT INTO playback_sessions(id,user_id,content_id,device_id,expires_at) VALUES($1,$2,$3,$4,NOW()+INTERVAL '90 seconds')",[sessionId,u.id,p.content_id,p.device_id]);
      await client.query('COMMIT');
    }catch(e){await client.query('ROLLBACK');throw e;}finally{client.release();}
    send(res,200,{session_id:sessionId,stream_url:result.rows[0].stream_url});return;
  }
  const playback=/^\/playback\/([^/]+)\/(heartbeat|stop)$/.exec(pathname);
  if(playback&&method==='POST'){
    const u=await requireUser(req),id=uuid(playback[1]);
    if(playback[2]==='stop'){
      await pool.query('DELETE FROM playback_sessions WHERE id=$1 AND user_id=$2',[id,u.id]);
      send(res,200,{ok:true});return;
    }
    const r=await pool.query("UPDATE playback_sessions SET expires_at=NOW()+INTERVAL '90 seconds' WHERE id=$1 AND user_id=$2 AND expires_at>NOW() RETURNING id",[id,u.id]);
    if(!r.rowCount)fail(403,'Sessão de reprodução encerrada');
    send(res,200,{ok:true});return;
  }
  if(pathname==='/admin/summary'&&method==='GET'){
    await requireUser(req,true);
    const [users,contents,active]=await Promise.all([
      pool.query('SELECT COUNT(*)::int AS n FROM users'),pool.query('SELECT COUNT(*)::int AS n FROM content'),
      pool.query('SELECT COUNT(*)::int AS n FROM playback_sessions WHERE expires_at>NOW()')
    ]);
    send(res,200,{users:users.rows[0].n,contents:contents.rows[0].n,active_sessions:active.rows[0].n});return;
  }
  if(pathname==='/admin/content'&&method==='GET'){
    await requireUser(req,true);
    const r=await pool.query("SELECT id,title,kind,synopsis,published,(stream_url IS NOT NULL AND stream_url <> '') AS has_stream,created_at FROM content ORDER BY created_at DESC LIMIT 1000");
    send(res,200,r.rows);return;
  }
  if(pathname==='/admin/content'&&method==='POST'){
    await requireUser(req,true);const p=await body(req);
    if(!validString(p.title,200)||!allowedKinds.has(p.kind)||typeof p.published!=='boolean')fail(400,'Título, tipo ou publicação inválidos');
    if(p.synopsis!=null && (typeof p.synopsis!=='string'||p.synopsis.length>2000))fail(400,'Sinopse inválida');
    if(p.stream_url!=null && p.stream_url!=='' && (typeof p.stream_url!=='string'||p.stream_url.length>2000||!/^(https?:)\/\//.test(p.stream_url)))fail(400,'URL de transmissão inválida');
    const id=randomUUID();
    await pool.query('INSERT INTO content(id,title,kind,synopsis,stream_url,published) VALUES($1,$2,$3,$4,$5,$6)',
      [id,p.title.trim(),p.kind,p.synopsis||'',p.stream_url||null,p.published]);
    send(res,201,{id});return;
  }
  const contentMatch=/^\/admin\/content\/([^/]+)$/.exec(pathname);
  if(contentMatch&&method==='PATCH'){
    await requireUser(req,true);
    const id=uuid(contentMatch[1]), p=await body(req);
    const fields=Object.keys(p);
    const allowed=new Set(['title','kind','synopsis','published','stream_url']);
    if(fields.length===0||fields.some(k=>!allowed.has(k)))fail(400,'Campos inválidos');
    if('title' in p&&!validString(p.title,200))fail(400,'Título inválido');
    if('kind' in p&&!allowedKinds.has(p.kind))fail(400,'Tipo inválido');
    if('synopsis' in p&&(typeof p.synopsis!=='string'||p.synopsis.length>2000))fail(400,'Sinopse inválida');
    if('published' in p&&typeof p.published!=='boolean')fail(400,'Publicação inválida');
    if('stream_url' in p&&p.stream_url!==null&&p.stream_url!==''&&
       (typeof p.stream_url!=='string'||p.stream_url.length>2000||
       !/^https:\/\//i.test(p.stream_url)))fail(400,'Use uma URL de transmissão HTTPS');
    const assignments=[], params=[];
    for(const field of fields){
      params.push(field==='stream_url'?(p[field]||null):field==='title'?p[field].trim():p[field]);
      assignments.push(field+'=$'+params.length);
    }
    params.push(id);
    const result=await pool.query('UPDATE content SET '+assignments.join(', ')+' WHERE id=$'+params.length+' RETURNING id',params);
    if(!result.rowCount)fail(404,'Conteúdo não encontrado');
    if(p.published===false)await pool.query('DELETE FROM playback_sessions WHERE content_id=$1',[id]);
    send(res,200,{ok:true,id});return;
  }
  if(contentMatch&&method==='DELETE'){
    await requireUser(req,true);const id=uuid(contentMatch[1]);
    await pool.query('DELETE FROM content WHERE id=$1',[id]);send(res,200,{ok:true});return;
  }
  if(pathname==='/admin/users'&&method==='GET'){
    await requireUser(req,true);
    const r=await pool.query('SELECT id,username,role,active,expires_at,created_at FROM users ORDER BY created_at DESC LIMIT 1000');
    send(res,200,r.rows);return;
  }
  if(pathname==='/admin/users'&&method==='POST'){
    await requireUser(req,true);const p=await body(req);
    if(!validString(p.username,80)||typeof p.password!=='string')fail(400,'Usuário e senha obrigatórios');
    const hash=hashPassword(p.password);
    const expires=p.expires_at==null||p.expires_at===''?null:new Date(p.expires_at);
    if(expires&&Number.isNaN(expires.getTime()))fail(400,'Validade inválida');
    await pool.query("INSERT INTO users(id,username,password_hash,role,expires_at) VALUES($1,$2,$3,'viewer',$4)",
      [randomUUID(),p.username.trim(),hash,expires]);
    send(res,201,{ok:true});return;
  }
  const userMatch=/^\/admin\/users\/([^/]+)\/status$/.exec(pathname);
  if(userMatch&&method==='POST'){
    const admin=await requireUser(req,true);const id=uuid(userMatch[1]),p=await body(req);
    if(id===admin.id)fail(400,'Não é permitido desativar a própria conta');
    if(typeof p.active!=='boolean')fail(400,'Status inválido');
    const r=await pool.query('UPDATE users SET active=$1 WHERE id=$2 AND role=\'viewer\' RETURNING id',[p.active,id]);
    if(!r.rowCount)fail(404,'Usuário não encontrado');
    if(!p.active)await pool.query('DELETE FROM playback_sessions WHERE user_id=$1',[id]);
    send(res,200,{ok:true});return;
  }
  fail(404,'Rota não encontrada');
}
http.createServer(async(req,res)=>{
  try{await handler(req,res);}
  catch(e){
    if(e.code==='23505'){send(res,409,{error:'Nome de usuário já cadastrado'});return;}
    if(e.code==='23503'){send(res,404,{error:'Registro relacionado não encontrado'});return;}
    if(!e.status)console.error('Erro interno:',e);
    send(res,e.status||500,{error:e.status?e.message:'Erro interno do servidor'});
  }
}).listen(port,'0.0.0.0',()=>console.log('Nexus Play API escutando na porta '+port));
+params.length);
    }
    params.push(id);
    const result=await pool.query('UPDATE content SET '+assignments.join(', ')+' WHERE id=
    await requireUser(req,true);const id=uuid(contentMatch[1]);
    await pool.query('DELETE FROM content WHERE id=$1',[id]);send(res,200,{ok:true});return;
  }
  if(pathname==='/admin/users'&&method==='GET'){
    await requireUser(req,true);
    const r=await pool.query('SELECT id,username,role,active,expires_at,created_at FROM users ORDER BY created_at DESC LIMIT 1000');
    send(res,200,r.rows);return;
  }
  if(pathname==='/admin/users'&&method==='POST'){
    await requireUser(req,true);const p=await body(req);
    if(!validString(p.username,80)||typeof p.password!=='string')fail(400,'Usuário e senha obrigatórios');
    const hash=hashPassword(p.password);
    const expires=p.expires_at==null||p.expires_at===''?null:new Date(p.expires_at);
    if(expires&&Number.isNaN(expires.getTime()))fail(400,'Validade inválida');
    await pool.query("INSERT INTO users(id,username,password_hash,role,expires_at) VALUES($1,$2,$3,'viewer',$4)",
      [randomUUID(),p.username.trim(),hash,expires]);
    send(res,201,{ok:true});return;
  }
  const userMatch=/^\/admin\/users\/([^/]+)\/status$/.exec(pathname);
  if(userMatch&&method==='POST'){
    const admin=await requireUser(req,true);const id=uuid(userMatch[1]),p=await body(req);
    if(id===admin.id)fail(400,'Não é permitido desativar a própria conta');
    if(typeof p.active!=='boolean')fail(400,'Status inválido');
    const r=await pool.query('UPDATE users SET active=$1 WHERE id=$2 AND role=\'viewer\' RETURNING id',[p.active,id]);
    if(!r.rowCount)fail(404,'Usuário não encontrado');
    if(!p.active)await pool.query('DELETE FROM playback_sessions WHERE user_id=$1',[id]);
    send(res,200,{ok:true});return;
  }
  fail(404,'Rota não encontrada');
}
http.createServer(async(req,res)=>{
  try{await handler(req,res);}
  catch(e){
    if(e.code==='23505'){send(res,409,{error:'Nome de usuário já cadastrado'});return;}
    if(e.code==='23503'){send(res,404,{error:'Registro relacionado não encontrado'});return;}
    if(!e.status)console.error('Erro interno:',e);
    send(res,e.status||500,{error:e.status?e.message:'Erro interno do servidor'});
  }
}).listen(port,'0.0.0.0',()=>console.log('Nexus Play API escutando na porta '+port));
+params.length+' RETURNING id',params);
    if(!result.rowCount)fail(404,'Conteúdo não encontrado');
    // Evite novas sessões para conteúdo despublicado.
    if(p.published===false)await pool.query('DELETE FROM playback_sessions WHERE content_id=$1',[id]);
    send(res,200,{ok:true,id});return;
  }
  if(contentMatch&&method==='DELETE'){
    await requireUser(req,true);const id=uuid(contentMatch[1]);
    await pool.query('DELETE FROM content WHERE id=$1',[id]);send(res,200,{ok:true});return;
  }
  if(pathname==='/admin/users'&&method==='GET'){
    await requireUser(req,true);
    const r=await pool.query('SELECT id,username,role,active,expires_at,created_at FROM users ORDER BY created_at DESC LIMIT 1000');
    send(res,200,r.rows);return;
  }
  if(pathname==='/admin/users'&&method==='POST'){
    await requireUser(req,true);const p=await body(req);
    if(!validString(p.username,80)||typeof p.password!=='string')fail(400,'Usuário e senha obrigatórios');
    const hash=hashPassword(p.password);
    const expires=p.expires_at==null||p.expires_at===''?null:new Date(p.expires_at);
    if(expires&&Number.isNaN(expires.getTime()))fail(400,'Validade inválida');
    await pool.query("INSERT INTO users(id,username,password_hash,role,expires_at) VALUES($1,$2,$3,'viewer',$4)",
      [randomUUID(),p.username.trim(),hash,expires]);
    send(res,201,{ok:true});return;
  }
  const userMatch=/^\/admin\/users\/([^/]+)\/status$/.exec(pathname);
  if(userMatch&&method==='POST'){
    const admin=await requireUser(req,true);const id=uuid(userMatch[1]),p=await body(req);
    if(id===admin.id)fail(400,'Não é permitido desativar a própria conta');
    if(typeof p.active!=='boolean')fail(400,'Status inválido');
    const r=await pool.query('UPDATE users SET active=$1 WHERE id=$2 AND role=\'viewer\' RETURNING id',[p.active,id]);
    if(!r.rowCount)fail(404,'Usuário não encontrado');
    if(!p.active)await pool.query('DELETE FROM playback_sessions WHERE user_id=$1',[id]);
    send(res,200,{ok:true});return;
  }
  fail(404,'Rota não encontrada');
}
http.createServer(async(req,res)=>{
  try{await handler(req,res);}
  catch(e){
    if(e.code==='23505'){send(res,409,{error:'Nome de usuário já cadastrado'});return;}
    if(e.code==='23503'){send(res,404,{error:'Registro relacionado não encontrado'});return;}
    if(!e.status)console.error('Erro interno:',e);
    send(res,e.status||500,{error:e.status?e.message:'Erro interno do servidor'});
  }
}).listen(port,'0.0.0.0',()=>console.log('Nexus Play API escutando na porta '+port));
