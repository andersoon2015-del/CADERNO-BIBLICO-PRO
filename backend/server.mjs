import http from 'node:http';
import {readFile} from 'node:fs/promises';
import {randomUUID} from 'node:crypto';
import {Pool} from 'pg';
import {hardenHttpServer} from './http-hardening.mjs';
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
// Limite básico por endereço e usuário para mitigar tentativas repetidas de senha.
// Em implantação com múltiplas instâncias, use um limitador compartilhado no proxy/Redis.
const loginAttempts=new Map();
function loginKey(req,username){
  // Não confiar em X-Forwarded-For enviado diretamente pelo cliente.
  return (req.socket.remoteAddress||'unknown')+':'+username.trim().toLowerCase();
}
function checkLoginLimit(key){
  const now=Date.now(),item=loginAttempts.get(key);
  if(item&&item.until>now&&item.failures>=5)fail(429,'Muitas tentativas de login. Tente novamente em 15 minutos');
  if(item&&item.until<=now)loginAttempts.delete(key);
}
function recordLoginFailure(key){
  const now=Date.now();
  const prev=loginAttempts.get(key);
  const failures=prev&&prev.until>now?prev.failures+1:1;
  if(loginAttempts.size>10000){
    for(const [k,v] of loginAttempts){if(v.until<=now)loginAttempts.delete(k);}
    if(loginAttempts.size>10000)loginAttempts.clear();
  }
  loginAttempts.set(key,{failures,until:now+15*60*1000});
}

function send(res,status,data){
  res.writeHead(status,{'Content-Type':'application/json; charset=utf-8','Cache-Control':'no-store',
    'X-Content-Type-Options':'nosniff','Referrer-Policy':'no-referrer'});
  res.end(JSON.stringify(data));
}
async function body(req){
  const contentType=(req.headers['content-type']||'').split(';',1)[0].trim().toLowerCase();
  if(contentType!=='application/json')fail(415,'Envie JSON com Content-Type application/json');
  const parts=[];
  let bytes=0;
  for await(const chunk of req){
    bytes+=chunk.length;
    if(bytes>65536)fail(413,'Corpo muito grande');
    parts.push(chunk);
  }
  let data;
  try{data=JSON.parse(Buffer.concat(parts).toString('utf8'));}
  catch{fail(400,'JSON inválido');}
  if(!data||typeof data!=='object'||Array.isArray(data))
    fail(400,'Envie um objeto JSON válido');
  return data;
}
function fail(status,message){throw Object.assign(Error(message),{status});}
function validString(x,max=250){return typeof x==='string'&&x.trim().length>0&&x.length<=max;}
async function requireUser(req,admin=false){
  const match=/^Bearer (.+)$/.exec(req.headers.authorization||'');
  const token=readToken(match?.[1],secret);
  if(!token)fail(401,'Sessão inválida ou expirada');
  const r=await pool.query('SELECT id,username,role,active,expires_at,token_version FROM users WHERE id=$1',[token.sub]);
  const u=r.rows[0];
  if(!u||!u.active|| (u.expires_at&&new Date(u.expires_at).getTime()<=Date.now()))fail(403,'Conta inativa ou expirada');
  if(!Number.isSafeInteger(token.ver)||token.ver!==u.token_version)fail(401,'Sessão revogada. Entre novamente');
  if(admin&&u.role!=='admin')fail(403,'Apenas administradores');
  return u;
}
function uuid(x){if(!UUID.test(x))fail(400,'Identificador inválido');return x;}
async function handler(req,res){
  const pathname=new URL(req.url||'/', 'http://localhost').pathname;
  const method=req.method||'GET';
  if(pathname==='/health'&&method==='GET'){send(res,200,{ok:true});return;}
  if(pathname==='/ready'&&method==='GET'){
    // A verificação de prontidão valida o banco, mas não revela detalhes da conexão.
    try{
      await pool.query('SELECT 1');
      send(res,200,{ready:true});
    }catch{
      send(res,503,{ready:false});
    }
    return;
  }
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
    const key=loginKey(req,p.username);
    checkLoginLimit(key);
    const r=await pool.query('SELECT * FROM users WHERE username=$1',[p.username.trim()]);
    const user=r.rows[0];
    if(!user||!verifyPassword(p.password,user.password_hash)){
      recordLoginFailure(key);
      fail(401,'Usuário ou senha inválidos');
    }
    if(!user.active||(user.expires_at&&new Date(user.expires_at).getTime()<=Date.now()))fail(403,'Conta desativada ou vencida');
    loginAttempts.delete(key);
    send(res,200,{token:issueToken(user,secret),role:user.role,username:user.username});return;
  }
  if(pathname==='/account'&&method==='GET'){
    const u=await requireUser(req);
    const result=await pool.query(
      "SELECT u.username,u.role,u.active,u.expires_at,p.name AS plan_name,"+
      "p.duration_days AS plan_duration_days FROM users u "+
      "LEFT JOIN plans p ON p.id=u.plan_id WHERE u.id=$1",
      [u.id]);
    const account=result.rows[0];
    if(!account)fail(404,'Conta não encontrada');
    send(res,200,account);return;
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
      // Uma TV Box tem um único slot de reprodução. Ao iniciar novamente na
      // mesma TV, encerrar a sessão anterior ANTES da contagem impede que
      // reconexões consumam a segunda vaga. O novo ID impede que um player
      // antigo consiga manter a sessão substituída por heartbeat.
      await client.query('DELETE FROM playback_sessions WHERE user_id=$1 AND device_id=$2',[u.id,p.device_id]);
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
    if(p.stream_url!=null && p.stream_url!=='' && (typeof p.stream_url!=='string'||p.stream_url.length>2000||!/^https:\/\//i.test(p.stream_url)))fail(400,'URL de transmissão inválida');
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
  if(pathname==='/admin/finance/summary'&&method==='GET'){
    await requireUser(req,true);
    // Totais globais: não limitados aos últimos 500 pagamentos exibidos no painel.
    const result=await pool.query(
      "SELECT COUNT(*)::int AS total_records, "+
      "COUNT(*) FILTER (WHERE status='paid')::int AS paid_records, "+
      "COUNT(*) FILTER (WHERE status='pending')::int AS pending_records, "+
      "COALESCE(SUM(amount_cents) FILTER (WHERE status='paid'),0)::text AS paid_cents, "+
      "COALESCE(SUM(amount_cents) FILTER (WHERE status='pending'),0)::text AS pending_cents "+
      "FROM payments");
    send(res,200,result.rows[0]);return;
  }
  if(pathname==='/admin/finance/monthly'&&method==='GET'){
    await requireUser(req,true);
    const result=await pool.query(
      "WITH months AS ("+
      " SELECT generate_series(date_trunc('month',NOW()) - INTERVAL '5 months',"+
      " date_trunc('month',NOW()),INTERVAL '1 month') AS month"+
      "), totals AS ("+
      " SELECT date_trunc('month',paid_at) AS month,SUM(amount_cents)::bigint AS cents,"+
      " COUNT(*)::int AS records FROM payments"+
      " WHERE status='paid' AND paid_at>=date_trunc('month',NOW())-INTERVAL '5 months'"+
      " GROUP BY 1"+
      ") SELECT to_char(m.month,'YYYY-MM') AS month,"+
      " COALESCE(t.cents,0)::text AS cents,COALESCE(t.records,0)::int AS records"+
      " FROM months m LEFT JOIN totals t ON m.month=t.month ORDER BY m.month");
    send(res,200,result.rows);return;
  }
  if(pathname==='/admin/payments'&&method==='GET'){
    await requireUser(req,true);
    const r=await pool.query(
      "SELECT pay.id,pay.user_id,u.username,pay.plan_id,pl.name AS plan_name,pay.amount_cents,pay.method,pay.status,pay.reference,pay.note,pay.created_at,pay.paid_at,pay.recorded_by FROM payments pay JOIN users u ON u.id=pay.user_id LEFT JOIN plans pl ON pl.id=pay.plan_id ORDER BY pay.created_at DESC LIMIT 500");
    send(res,200,r.rows);return;
  }
  if(pathname==='/admin/payments'&&method==='POST'){
    const admin=await requireUser(req,true);
    const p=await body(req);
    const methods=new Set(['pix','cash','transfer','card','other']);
    if(!Number.isSafeInteger(p.amount_cents)||p.amount_cents<1||p.amount_cents>100000000||
       !methods.has(p.method)||!['pending','paid'].includes(p.status)||
       !validString(p.reference,120)||p.reference.trim().length<6||
       (p.note!==undefined&&(typeof p.note!=='string'||p.note.length>500)))
      fail(400,'Dados do pagamento inválidos');
    const userId=uuid(p.user_id);
    const linked=await pool.query("SELECT id,plan_id FROM users WHERE id=$1 AND role='viewer'",[userId]);
    if(!linked.rowCount)fail(404,'Cliente não encontrado');
    const id=randomUUID();
    await pool.query(
      "INSERT INTO payments(id,user_id,plan_id,amount_cents,method,status,reference,note,recorded_by,paid_at) VALUES($1,$2,$3,$4,$5,$6,$7,$8,$9,CASE WHEN $6='paid' THEN NOW() ELSE NULL END)",
      [id,userId,linked.rows[0].plan_id,p.amount_cents,p.method,p.status,p.reference.trim(),p.note||'',admin.id]);
    send(res,201,{id});return;
  }
  const paymentConfirm=/^\/admin\/payments\/([^/]+)\/confirm$/.exec(pathname);
  if(paymentConfirm&&method==='POST'){
    await requireUser(req,true);
    const id=uuid(paymentConfirm[1]);
    const r=await pool.query("UPDATE payments SET status='paid',paid_at=NOW() WHERE id=$1 AND status='pending' RETURNING id",[id]);
    if(!r.rowCount)fail(409,'Pagamento inexistente ou já confirmado');
    send(res,200,{ok:true});return;
  }
  if(pathname==='/admin/plans'&&method==='GET'){
    await requireUser(req,true);
    const r=await pool.query('SELECT id,name,price_cents,duration_days,active,created_at FROM plans ORDER BY created_at DESC');
    send(res,200,r.rows);return;
  }
  if(pathname==='/admin/plans'&&method==='POST'){
    await requireUser(req,true);
    const p=await body(req);
    if(!validString(p.name,100)||
       !Number.isSafeInteger(p.price_cents)||p.price_cents<0||p.price_cents>100000000||
       !Number.isSafeInteger(p.duration_days)||p.duration_days<1||p.duration_days>3650)
      fail(400,'Nome, preço em centavos ou duração inválidos');
    const id=randomUUID();
    await pool.query('INSERT INTO plans(id,name,price_cents,duration_days) VALUES($1,$2,$3,$4)',
      [id,p.name.trim(),p.price_cents,p.duration_days]);
    send(res,201,{id});return;
  }
  const planStatus=/^\/admin\/plans\/([^/]+)\/status$/.exec(pathname);
  if(planStatus&&method==='POST'){
    await requireUser(req,true);
    const id=uuid(planStatus[1]),p=await body(req);
    if(typeof p.active!=='boolean')fail(400,'Status inválido');
    const r=await pool.query('UPDATE plans SET active=$1 WHERE id=$2 RETURNING id',[p.active,id]);
    if(!r.rowCount)fail(404,'Plano não encontrado');
    send(res,200,{ok:true});return;
  }
  const planAssign=/^\/admin\/users\/([^/]+)\/plan$/.exec(pathname);
  if(planAssign&&method==='POST'){
    await requireUser(req,true);
    const id=uuid(planAssign[1]),p=await body(req);
    if(!Object.hasOwn(p,'plan_id'))fail(400,'Plano obrigatório');
    const planId=p.plan_id===null?null:uuid(p.plan_id);
    if(planId!==null){
      const found=await pool.query('SELECT id FROM plans WHERE id=$1 AND active=true',[planId]);
      if(!found.rowCount)fail(400,'Plano inexistente ou inativo');
    }
    const updated=await pool.query("UPDATE users SET plan_id=$1 WHERE id=$2 AND role='viewer' RETURNING id",[planId,id]);
    if(!updated.rowCount)fail(404,'Cliente não encontrado');
    send(res,200,{ok:true});return;
  }
  if(pathname==='/admin/renewals'&&method==='GET'){
    await requireUser(req,true);
    const result=await pool.query(
      "SELECT r.id,r.user_id,u.username,r.plan_id,p.name AS plan_name,r.reference,r.duration_days,r.previous_expiry,r.new_expiry,r.recorded_by,r.created_at FROM manual_renewals r JOIN users u ON u.id=r.user_id JOIN plans p ON p.id=r.plan_id ORDER BY r.created_at DESC LIMIT 500");
    send(res,200,result.rows);return;
  }
  const renewMatch=/^\/admin\/users\/([^/]+)\/renew$/.exec(pathname);
  if(renewMatch&&method==='POST'){
    const admin=await requireUser(req,true);
    const id=uuid(renewMatch[1]);
    const p=await body(req);
    if(!validString(p.reference,120)||p.reference.trim().length<8)
      fail(400,'Referência única de renovação inválida');
    const client=await pool.connect();
    try{
      await client.query('BEGIN');
      const user=await client.query(
        "SELECT u.id,u.plan_id,u.expires_at,p.duration_days,p.active AS plan_active FROM users u LEFT JOIN plans p ON p.id=u.plan_id WHERE u.id=$1 AND u.role='viewer' FOR UPDATE OF u",[id]);
      if(!user.rowCount)fail(404,'Cliente não encontrado');
      const account=user.rows[0];
      if(!account.plan_id||!account.plan_active)fail(400,'Atribua um plano ativo antes de renovar');
      if(account.expires_at===null)fail(400,'Conta sem vencimento: defina uma validade antes de renovar');
      const renewalId=randomUUID();
      const updated=await client.query(
        "UPDATE users SET expires_at=GREATEST(expires_at,NOW()) + (CAST($1 AS INTEGER) * INTERVAL '1 day') WHERE id=$2 RETURNING expires_at",
        [account.duration_days,id]);
      await client.query(
        'INSERT INTO manual_renewals(id,user_id,plan_id,reference,duration_days,previous_expiry,new_expiry,recorded_by) VALUES($1,$2,$3,$4,$5,$6,$7,$8)',
        [renewalId,id,account.plan_id,p.reference.trim(),account.duration_days,account.expires_at,updated.rows[0].expires_at,admin.id]);
      await client.query('COMMIT');
      send(res,200,{ok:true,id:renewalId,expires_at:updated.rows[0].expires_at});return;
    }catch(e){await client.query('ROLLBACK');throw e;}finally{client.release();}
  }
  if(pathname==='/admin/users'&&method==='GET'){
    await requireUser(req,true);
    const r=await pool.query('SELECT u.id,u.username,u.role,u.active,u.expires_at,u.created_at,u.plan_id,p.name AS plan_name FROM users u LEFT JOIN plans p ON p.id=u.plan_id ORDER BY u.created_at DESC LIMIT 1000');
    send(res,200,r.rows);return;
  }
  if(pathname==='/admin/users'&&method==='POST'){
    await requireUser(req,true);const p=await body(req);
    if(!validString(p.username,80)||typeof p.password!=='string'||p.password.length<12||p.password.length>256)fail(400,'Usuário inválido ou senha fora do intervalo de 12 a 256 caracteres');
    const hash=hashPassword(p.password);
    const expires=p.expires_at==null||p.expires_at===''?null:new Date(p.expires_at);
    if(expires&&Number.isNaN(expires.getTime()))fail(400,'Validade inválida');
    await pool.query("INSERT INTO users(id,username,password_hash,role,expires_at) VALUES($1,$2,$3,'viewer',$4)",
      [randomUUID(),p.username.trim(),hash,expires]);
    send(res,201,{ok:true});return;
  }
  const expiryMatch=/^\/admin\/users\/([^/]+)\/expiry$/.exec(pathname);
  if(expiryMatch&&method==='POST'){
    await requireUser(req,true);
    const id=uuid(expiryMatch[1]);
    const p=await body(req);
    if(!Object.hasOwn(p,'expires_at') ||
       (p.expires_at!==null && (typeof p.expires_at!=='string' ||
        !/^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}\.\d{3}Z$/.test(p.expires_at) ||
        !Number.isFinite(Date.parse(p.expires_at)))))fail(400,'Validade inválida');
    const result=await pool.query(
      "UPDATE users SET expires_at=$1 WHERE id=$2 AND role='viewer' RETURNING id",
      [p.expires_at,id]
    );
    if(!result.rowCount)fail(404,'Cliente não encontrado');
    if(p.expires_at!==null&&Date.parse(p.expires_at)<=Date.now())
      await pool.query('DELETE FROM playback_sessions WHERE user_id=$1',[id]);
    send(res,200,{ok:true});return;
  }
  const resetMatch=/^\/admin\/users\/([^/]+)\/password$/.exec(pathname);
  if(resetMatch&&method==='POST'){
    await requireUser(req,true);
    const id=uuid(resetMatch[1]);
    const p=await body(req);
    if(typeof p.password!=='string'||p.password.length>256)fail(400,'Senha inválida');
    if(p.password.length<12)fail(400,'A nova senha deve ter pelo menos 12 caracteres');
    const passwordHash=hashPassword(p.password);
    const client=await pool.connect();
    try{
      await client.query('BEGIN');
      const updated=await client.query(
        "UPDATE users SET password_hash=$1,token_version=token_version+1 WHERE id=$2 AND role='viewer' RETURNING id",
        [passwordHash,id]);
      if(!updated.rowCount)fail(404,'Cliente não encontrado');
      await client.query('DELETE FROM playback_sessions WHERE user_id=$1',[id]);
      await client.query('COMMIT');
    }catch(e){await client.query('ROLLBACK');throw e;}finally{client.release();}
    send(res,200,{ok:true});return;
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
let shuttingDown=false;
const server=http.createServer(async(req,res)=>{
  if(shuttingDown){
    send(res,503,{error:'Servidor em encerramento'});
    return;
  }
  try{await handler(req,res);}
  catch(e){
    if(e.code==='23505'){send(res,409,{error:e.constraint==='payments_reference_key'?'Referência de pagamento já utilizada':'Registro já cadastrado'});return;}
    if(e.code==='23503'){send(res,404,{error:'Registro relacionado não encontrado'});return;}
    if(!e.status)console.error('Erro interno:',e);
    send(res,e.status||500,{error:e.status?e.message:'Erro interno do servidor'});
  }
});
hardenHttpServer(server);
server.listen(port,'0.0.0.0',()=>console.log('Nexus Play API escutando na porta '+port));

async function shutdown(signal){
  if(shuttingDown)return;
  shuttingDown=true;
  console.log('Encerrando Nexus Play API por '+signal);
  const forceExit=setTimeout(()=>{
    console.error('Tempo de encerramento esgotado');
    process.exit(1);
  },10000);
  forceExit.unref();
  try{
    await new Promise((resolve,reject)=>server.close(err=>err?reject(err):resolve()));
    await pool.end();
    clearTimeout(forceExit);
    console.log('Nexus Play API encerrada com segurança');
    process.exitCode=0;
  }catch(err){
    console.error('Falha no encerramento:',err);
    process.exitCode=1;
  }
}
process.on('SIGTERM',()=>{void shutdown('SIGTERM');});
process.on('SIGINT',()=>{void shutdown('SIGINT');});
