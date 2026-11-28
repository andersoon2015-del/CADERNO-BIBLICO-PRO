const API=(import.meta.env.VITE_API_BASE_URL||'http://localhost:4000').replace(/\/$/,'');
let token=sessionStorage.getItem('nexus_admin_token')||'';
const $=id=>document.getElementById(id),notify=t=>{$('notice').textContent=t};
async function request(path,opts={}){const r=await fetch(API+path,{...opts,headers:{'Content-Type':'application/json',...(token?{Authorization:'Bearer '+token}:{}),...opts.headers}});const data=await r.json().catch(()=>({}));if(!r.ok)throw Error(data.error||'Erro '+r.status);return data;}
function screen(on){$('app').classList.toggle('hidden',!on);$('login').classList.toggle('hidden',on);$('logout').classList.toggle('hidden',!on)}
function td(row,text){const cell=document.createElement('td');cell.textContent=text??'—';row.append(cell);return cell;}
function switchView(id){['dashboard','clients','contents','imports'].forEach(x=>$(x).classList.toggle('hidden',x!==id));notify('');load(id).catch(e=>notify(e.message))}
async function load(id){if(id==='dashboard'){const d=await request('/admin/dashboard');$('stats').replaceChildren();[['Clientes ativos',d.clients.active],['Vencidos',d.clients.expired],['Bloqueados',d.clients.blocked],['Conteúdos',d.contents.total],['Publicados',d.contents.published]].forEach(([name,count])=>{const x=document.createElement('div');x.className='stat';const n=document.createElement('small');n.textContent=name;x.textContent=count??0;x.append(n);$('stats').append(x)})}
if(id==='clients'){const list=await request('/admin/clients');$('clientRows').replaceChildren();list.forEach(u=>{const tr=document.createElement('tr');td(tr,u.username);td(tr,u.status);td(tr,u.expires_at?new Date(u.expires_at).toLocaleDateString('pt-BR'):'Sem vencimento');const cell=document.createElement('td');const btn=document.createElement('button');btn.className='secondary';btn.textContent=u.status==='active'?'Bloquear':'Desbloquear';btn.onclick=async()=>{try{await request('/admin/clients/'+encodeURIComponent(u.id),{method:'PATCH',body:JSON.stringify({status:u.status==='active'?'blocked':'active'})});await load('clients')}catch(e){notify(e.message)}};cell.append(btn);
const sessions=document.createElement('button');
sessions.className='secondary';sessions.textContent='Ver telas';
sessions.style.marginLeft='8px';
sessions.onclick=()=>showSessions(u);
cell.append(sessions);tr.append(cell);$('clientRows').append(tr)})}
if(id==='contents'){const list=await request('/admin/contents');$('contentRows').replaceChildren();list.forEach(c=>{const p=document.createElement('p');p.textContent=c.title+' · '+c.kind+' · '+(c.published?'Publicado':'Rascunho');$('contentRows').append(p)})}}
$('loginForm').onsubmit=async e=>{e.preventDefault();try{const r=await request('/auth/login',{method:'POST',body:JSON.stringify({username:$('user').value,password:$('pass').value})});if(r.role!=='admin')throw Error('Conta sem acesso administrativo');token=r.token;sessionStorage.setItem('nexus_admin_token',token);$('pass').value='';screen(true);switchView('dashboard')}catch(err){alert(err.message)}};
$('logout').onclick=()=>{sessionStorage.removeItem('nexus_admin_token');token='';screen(false)};
$('refresh').onclick=()=>switchView('dashboard');
document.querySelectorAll('[data-view]').forEach(b=>b.onclick=()=>switchView(b.dataset.view));
$('clientForm').onsubmit=async e=>{e.preventDefault();const f=new FormData(e.target);try{await request('/admin/clients',{method:'POST',body:JSON.stringify({username:f.get('username'),password:f.get('password'),expires_at:new Date(f.get('expires_at')).toISOString()})});e.target.reset();notify('Cliente cadastrado');await load('clients')}catch(err){notify(err.message)}};
$('contentForm').onsubmit=async e=>{e.preventDefault();const f=new FormData(e.target);try{await request('/admin/contents',{method:'POST',body:JSON.stringify({title:f.get('title'),kind:f.get('kind'),synopsis:f.get('synopsis')||'',stream_url:f.get('stream_url')||null,published:f.has('published')})});e.target.reset();notify('Conteúdo cadastrado');await load('contents')}catch(err){notify(err.message)}};
if(token){request('/auth/me').then(u=>{if(u.role!=='admin')throw Error('Sem permissão');screen(true);switchView('dashboard')}).catch(()=>$('logout').click())}

async function showSessions(user){
 const host=$('sessionArea');host.replaceChildren();
 const title=document.createElement('h3');title.textContent='Telas conectadas — '+user.username;host.append(title);
 try{
   const sessions=await request('/admin/clients/'+encodeURIComponent(user.id)+'/sessions');
   if(!sessions.length){const p=document.createElement('p');p.textContent='Nenhuma reprodução ativa';host.append(p);return;}
   for(const session of sessions){
     const row=document.createElement('div');row.style.padding='12px';row.style.borderBottom='1px solid #294160';
     const label=document.createElement('span');
     label.textContent=(session.content||'Conteúdo')+' · Dispositivo '+session.device_id.slice(0,10)+' · Ativo desde '+new Date(session.started_at).toLocaleString('pt-BR');
     const stop=document.createElement('button');stop.className='secondary';stop.style.marginLeft='10px';stop.textContent='Desconectar';
     stop.onclick=async()=>{try{await request('/admin/sessions/'+encodeURIComponent(session.id)+'/stop',{method:'POST'});await showSessions(user)}catch(err){notify(err.message)}};
     row.append(label,stop);host.append(row);
   }
 }catch(err){notify(err.message)}
}

let confirmedM3U=null;
function m3uPayload(){return {
 playlist:$('m3uText').value,
 fallback:$('m3uFallback').value,
 publish:$('m3uPublish').checked
};}
function invalidateM3U(){confirmedM3U=null;$('m3uCommit').disabled=true;}
$('m3uText').oninput=invalidateM3U;
$('m3uFallback').onchange=invalidateM3U;
$('m3uPublish').onchange=invalidateM3U;
$('m3uFile').onchange=async e=>{
 const file=e.target.files?.[0];if(!file)return;
 invalidateM3U();
 if(file.size>1024*1024){notify('Arquivo acima de 1 MB');return;}
 $('m3uText').value=await file.text();
};
$('m3uPreview').onclick=async()=>{
 invalidateM3U();
 const payload=m3uPayload();
 try{
  const result=await request('/admin/imports/preview',{method:'POST',body:JSON.stringify(payload)});
  const target=$('m3uResults');target.replaceChildren();
  const summary=document.createElement('p');
  summary.textContent='Itens únicos: '+result.total+' | Indefinidos: '+result.unclassified+' | Duplicados na lista: '+result.duplicates+' | Links inválidos: '+result.invalid;
  target.append(summary);
  for(const entry of result.entries){
   const p=document.createElement('p');
   p.textContent=entry.title+' · '+(entry.kind||'Sem categoria')+' · '+entry.group_name;
   target.append(p);
  }
  confirmedM3U=JSON.stringify(payload);
  $('m3uCommit').disabled=false;
 }catch(e){notify(e.message);}
};
$('importForm').onsubmit=async e=>{
 e.preventDefault();
 if(!confirmedM3U||confirmedM3U!==JSON.stringify(m3uPayload())){notify('Confira a prévia novamente');return;}
 $('m3uCommit').disabled=true;
 try{
  const result=await request('/admin/imports/commit',{method:'POST',body:confirmedM3U});
  confirmedM3U=null;
  notify('Importados: '+result.inserted+' | Já existentes: '+result.alreadyExists+' | Indefinidos ignorados: '+result.skipped);
 }catch(err){notify(err.message);}
};
