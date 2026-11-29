const API=(import.meta.env.VITE_API_BASE_URL||'http://localhost:4000').replace(/\/$/,'');
let token=sessionStorage.getItem('nexus_admin_token')||'';
const $=id=>document.getElementById(id),notify=t=>{$('notice').textContent=t};
async function request(path,opts={}){const r=await fetch(API+path,{...opts,headers:{'Content-Type':'application/json',...(token?{Authorization:'Bearer '+token}:{}),...opts.headers}});const data=await r.json().catch(()=>({}));if(!r.ok)throw Error(data.error||'Erro '+r.status);return data;}
function screen(on){$('app').classList.toggle('hidden',!on);$('login').classList.toggle('hidden',on);$('logout').classList.toggle('hidden',!on)}
function td(row,text){const cell=document.createElement('td');cell.textContent=text??'—';row.append(cell);return cell;}
function switchView(id){['dashboard','clients','contents','imports','epg','finance','security'].forEach(x=>$(x).classList.toggle('hidden',x!==id));notify('');load(id).catch(e=>notify(e.message))}
let clientPage=0;
const clientPageSize=30;
async function load(id){if(id==='dashboard'){const [d,attention]=await Promise.all([request('/admin/dashboard'),request('/admin/subscriptions/attention')]);$('stats').replaceChildren();[['Clientes ativos',d.clients.active],['Vencidos',d.clients.expired],['Bloqueados',d.clients.blocked],['Conteúdos',d.contents.total],['Publicados',d.contents.published]].forEach(([name,count])=>{const x=document.createElement('div');x.className='stat';const n=document.createElement('small');n.textContent=name;x.textContent=count??0;x.append(n);$('stats').append(x)});
 const attentionStats=$('subscriptionAttentionStats');
 attentionStats.textContent='Vencidos: '+attention.summary.expired_count+
  ' · Vencem nos próximos 7 dias: '+attention.summary.expiring_soon_count;
 const area=$('subscriptionAttentionRows');area.replaceChildren();
 if(!attention.clients.length){
  const p=document.createElement('p');p.textContent='Nenhum cliente ativo vencido ou próximo do vencimento.';area.append(p);
 }
 for(const item of attention.clients){
  const row=document.createElement('p');
  row.textContent=item.username+' · '+
   (item.urgency==='expired'?'Vencido':'Vence em breve')+
   ' · '+new Date(item.expires_at).toLocaleString('pt-BR');
  area.append(row);
 }
 if(attention.clients.length===attention.limit){
  const note=document.createElement('p');note.textContent='Mostrando os primeiros 100 registros. Consulte Clientes para a lista completa.';area.append(note);
 }
}
if(id==='clients'){
 await loadSubscriptionAudit();
 const params=new URLSearchParams({
  q:$('clientSearchQuery').value.trim(),
  filter:$('clientSearchFilter').value,
  limit:String(clientPageSize),
  offset:String(clientPage*clientPageSize)
 });
 const result=await request('/admin/clients/search?'+params.toString());
 const totalPages=Math.max(1,Math.ceil(result.total/clientPageSize));
 if(clientPage>=totalPages){clientPage=totalPages-1;return load('clients');}
 $('clientSearchCount').textContent='Clientes encontrados: '+result.total;
 $('clientPageCount').textContent='Página '+(clientPage+1)+' de '+totalPages;
 $('clientPrevious').disabled=clientPage===0;
 $('clientNext').disabled=clientPage+1>=totalPages;
 const list=result.items;
 $('clientRows').replaceChildren();
 if(!list.length){
  const tr=document.createElement('tr');
  const empty=td(tr,'Nenhum cliente encontrado');empty.colSpan=4;
  $('clientRows').append(tr);
 }
 list.forEach(u=>{const tr=document.createElement('tr');td(tr,u.username);td(tr,u.status);td(tr,u.expires_at?new Date(u.expires_at).toLocaleDateString('pt-BR'):'Sem vencimento');const cell=document.createElement('td');const btn=document.createElement('button');btn.className='secondary';btn.textContent=u.status==='active'?'Bloquear':'Desbloquear';btn.onclick=async()=>{try{await request('/admin/clients/'+encodeURIComponent(u.id),{method:'PATCH',body:JSON.stringify({status:u.status==='active'?'blocked':'active'})});await load('clients')}catch(e){notify(e.message)}};cell.append(btn);
const sessions=document.createElement('button');
sessions.className='secondary';sessions.textContent='Ver telas';
sessions.style.marginLeft='8px';
sessions.onclick=()=>showSessions(u);
cell.append(sessions);
const renew=document.createElement('button');
renew.className='secondary';renew.textContent='Renovar +30 dias';
renew.style.marginLeft='8px';
renew.onclick=async()=>{
  try{
    await request('/admin/clients/'+encodeURIComponent(u.id)+'/renew',{
      method:'POST',body:JSON.stringify({days:30})
    });
    notify('Assinatura renovada por mais 30 dias.');
    await load('clients');
  }catch(e){notify(e.message);}
};
cell.append(renew);
const reset=document.createElement('button');
reset.className='secondary';reset.style.marginLeft='8px';reset.textContent='Trocar senha';
reset.onclick=()=>{
 $('resetClientId').value=u.id;
 $('resetClientLabel').textContent='Cliente: '+u.username;
 $('resetClientPassword').value='';
 $('resetClientPasswordForm').classList.remove('hidden');
 $('resetClientPassword').focus();
};
cell.append(reset);
tr.append(cell);$('clientRows').append(tr)})}
if(id==='epg'){await loadGuide();}
if(id==='finance'){await loadPayments();}
if(id==='contents'){const list=await request('/admin/contents');$('contentRows').replaceChildren();list.forEach(c=>{
 const item=document.createElement('div');item.style.padding='12px';
 item.style.borderBottom='1px solid #294160';
 const line=document.createElement('div');
 line.textContent=c.title+' · '+c.kind+' · '+(c.published?'Publicado':'Oculto');
 item.append(line);
 const toggle=document.createElement('button');toggle.className='secondary';
 toggle.textContent=c.published?'Ocultar':'Publicar';
 toggle.onclick=async()=>{
  try{
   await request('/admin/contents/'+encodeURIComponent(c.id),{method:'PATCH',body:JSON.stringify({published:!c.published})});
   notify(c.published?'Conteúdo ocultado':'Conteúdo publicado');await load('contents');
  }catch(e){notify(e.message);}
 };
 const edit=document.createElement('button');edit.className='secondary';
 edit.style.marginLeft='8px';edit.textContent='Editar';
 edit.onclick=()=>{
  $('editContentId').value=c.id;
  $('editContentTitle').value=c.title;
  $('editContentKind').value=c.kind;
  $('editContentSynopsis').value=c.synopsis||'';
  $('editContentForm').classList.remove('hidden');
  $('editContentTitle').focus();
 };
 item.append(toggle,edit);$('contentRows').append(item);
})}}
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
   if(sessions.length){
     const stopAll=document.createElement('button');
     stopAll.className='secondary';stopAll.textContent='Desconectar todas as telas';
     stopAll.onclick=async()=>{
       if(!confirm('Encerrar todas as reproduções de '+user.username+'?'))return;
       stopAll.disabled=true;
       try{
         const result=await request('/admin/clients/'+encodeURIComponent(user.id)+'/sessions/stop-all',{method:'POST'});
         await showSessions(user);
         notify('Sessões encerradas: '+result.ended);
       }catch(error){stopAll.disabled=false;notify(error.message);}
     };
     host.append(stopAll);
   }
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

let confirmedEPG=null;
function invalidateEPG(){confirmedEPG=null;$('epgCommit').disabled=true;}
$('epgText').oninput=invalidateEPG;
$('epgFile').onchange=async e=>{
 const file=e.target.files?.[0];if(!file)return;
 invalidateEPG();
 if(file.size>1024*1024){notify('Arquivo EPG acima de 1 MB');return;}
 $('epgText').value=await file.text();
};
$('epgPreview').onclick=async()=>{
 invalidateEPG();
 const raw=$('epgText').value;
 try{
  const r=await request('/admin/epg/preview',{method:'POST',body:JSON.stringify({xml:raw})});
  const box=$('epgResult');box.replaceChildren();
  const p=document.createElement('p');
  p.textContent='Programas: '+r.total+' | Canais: '+r.channels+' | Inválidos: '+r.invalid;
  box.append(p);
  for(const entry of r.entries){
   const item=document.createElement('p');
   item.textContent=entry.channel_id+' · '+entry.title+' · '+new Date(entry.start_at).toLocaleString('pt-BR');
   box.append(item);
  }
  confirmedEPG=raw;$('epgCommit').disabled=false;
 }catch(e){notify(e.message);}
};
$('epgForm').onsubmit=async e=>{
 e.preventDefault();
 if(!confirmedEPG||confirmedEPG!==$('epgText').value){notify('Confira a prévia novamente');return;}
 $('epgCommit').disabled=true;
 try{
  const r=await request('/admin/epg/commit',{method:'POST',body:JSON.stringify({xml:confirmedEPG})});
  confirmedEPG=null;
  notify('Programas salvos ou atualizados: '+r.saved+' | Inválidos: '+r.invalid);
  await loadGuide();
 }catch(err){notify(err.message);}
};
async function loadGuide(){
 const r=await request('/epg');
 const box=$('epgGuide');box.replaceChildren();
 for(const item of r){
  const row=document.createElement('p');
  row.textContent=item.channel_name+' · Agora: '+(item.current_title||'Programação indisponível')+' · Próximo: '+(item.next_title||'Programação indisponível');
  box.append(row);
 }
 if(!r.length){const p=document.createElement('p');p.textContent='Nenhum canal de TV publicado.';box.append(p);}
}
$('epgRefresh').onclick=()=>loadGuide().catch(e=>notify(e.message));

$('cancelContentEdit').onclick=()=>{
 $('editContentForm').reset();
 $('editContentForm').classList.add('hidden');
};
$('editContentForm').onsubmit=async event=>{
 event.preventDefault();
 const id=$('editContentId').value;
 try {
  await request('/admin/contents/'+encodeURIComponent(id),{
   method:'PATCH',body:JSON.stringify({
    title:$('editContentTitle').value,
    kind:$('editContentKind').value,
    synopsis:$('editContentSynopsis').value
   })
  });
  $('editContentForm').classList.add('hidden');
  notify('Conteúdo atualizado');
  await load('contents');
 }catch(error){notify(error.message);}
};

function money(cents){
 return new Intl.NumberFormat('pt-BR',{style:'currency',currency:'BRL'})
  .format(Number(cents)/100);
}
async function loadMonthlyPayments(){
 const month=$('paymentMonthlyMonth').value;
 if(!/^\d{4}-(0[1-9]|1[0-2])$/.test(month))return;
 const [data,trend]=await Promise.all([
  request('/admin/payments/monthly?'+new URLSearchParams({month})),
  request('/admin/payments/trend?'+new URLSearchParams({month}))
 ]);
 const trendArea=$('paymentTrendRows');trendArea.replaceChildren();
 for(const entry of trend.months){
  const row=document.createElement('tr');
  const [year,number]=entry.month.split('-');
  td(row,number+'/'+year);
  td(row,money(entry.paid_cents)+' ('+entry.paid_count+')');
  td(row,money(entry.pending_cents)+' ('+entry.pending_count+')');
  td(row,money(entry.overdue_cents)+' ('+entry.overdue_count+')');
  trendArea.append(row);
 }
 const stats=$('paymentMonthlyStats');
 stats.replaceChildren();
 const labels=[
  ['Pagos registrados',money(data.paid_cents)+' · '+data.paid_count+' cobranças'],
  ['Pendentes',money(data.pending_cents)+' · '+data.pending_count+' cobranças'],
  ['Atrasados (incluídos nos pendentes)',money(data.overdue_cents)+' · '+data.overdue_count+' cobranças'],
  ['Cancelados',money(data.cancelled_cents)+' · '+data.cancelled_count+' cobranças']
 ];
 for(const [name,value] of labels){
  const node=document.createElement('div');node.className='stat';
  node.style.fontSize='18px';node.textContent=value;
  const subtitle=document.createElement('small');subtitle.textContent=name;
  node.append(subtitle);stats.append(node);
 }
}
$('paymentMonthlyMonth').value=new Date().toISOString().slice(0,7);
$('paymentMonthlyForm').onsubmit=event=>{
 event.preventDefault();
 loadMonthlyPayments().catch(e=>notify(e.message));
};
async function loadPayments(){
 await loadMonthlyPayments();
 const [summary,bills,clients,audit]=await Promise.all([
  request('/admin/payments/summary'),
  request('/admin/payments'),
  request('/admin/clients'),
  request('/admin/payments/audit')
 ]);
 const stats=$('paymentStats');stats.replaceChildren();
 const labels=[
  ['Pendentes',summary.pending_count],
  ['Em aberto',money(summary.pending_cents)],
  ['Recebidos registrados',money(summary.paid_cents)],
  ['Atrasados',summary.overdue_count]
 ];
 for(const [name,value] of labels){
  const box=document.createElement('div');box.className='stat';
  const small=document.createElement('small');small.textContent=name;
  box.textContent=value;box.append(small);stats.append(box);
 }
 const current=$('paymentClient').value,select=$('paymentClient');
 select.replaceChildren();
 const placeholder=document.createElement('option');placeholder.value='';placeholder.textContent='Selecione';select.append(placeholder);
 for(const c of clients){
  const option=document.createElement('option');option.value=c.id;option.textContent=c.username;
  select.append(option);
 }
 if(clients.some(c=>c.id===current))select.value=current;
 const area=$('paymentRows');area.replaceChildren();
 if(!bills.length){const p=document.createElement('p');p.textContent='Nenhuma cobrança registrada';area.append(p);}
 for(const bill of bills){
  const row=document.createElement('div');row.style.padding='12px';row.style.borderBottom='1px solid #294160';
  const due=String(bill.due_date).slice(0,10).split('-').reverse().join('/');
  const label=document.createElement('div');
  label.textContent=bill.client_name+' · '+money(bill.amount_cents)+' · Vence '+due+' · '+bill.status;
  row.append(label);
  if(bill.status==='pending'){
   const pay=document.createElement('button');pay.textContent='Marcar como pago';
   const cancel=document.createElement('button');cancel.textContent='Cancelar';cancel.className='secondary';cancel.style.marginLeft='8px';
   async function finish(status){
    if(!confirm(status==='paid'?'Confirmar pagamento recebido?':'Cancelar esta cobrança?'))return;
    try{
     await request('/admin/payments/'+encodeURIComponent(bill.id),{method:'PATCH',body:JSON.stringify({status})});
     await loadPayments();notify('Cobrança atualizada');
    }catch(e){notify(e.message);}
   }
   pay.onclick=()=>finish('paid');cancel.onclick=()=>finish('cancelled');
   row.append(pay,cancel);
  }
  area.append(row);
 }
 const history=$('paymentAudit');history.replaceChildren();
 if(!audit.length){const p=document.createElement('p');p.textContent='Nenhuma alteração registrada';history.append(p);}
 const actions={created:'Cobrança criada',paid:'Pagamento confirmado',cancelled:'Cobrança cancelada'};
 for(const event of audit){
  const line=document.createElement('p');
  line.textContent=new Date(event.occurred_at).toLocaleString('pt-BR')+
   ' · '+event.actor+' · '+(actions[event.action]||event.action)+
   ' · '+event.client_name+' · '+money(event.amount_cents);
  history.append(line);
 }
}
$('paymentForm').onsubmit=async e=>{
 e.preventDefault();
 const amount=Math.round(Number($('paymentAmount').value)*100);
 if(!Number.isSafeInteger(amount)||amount<=0){notify('Informe um valor válido');return;}
 try{
  await request('/admin/payments',{method:'POST',body:JSON.stringify({
   client_id:$('paymentClient').value,amount_cents:amount,
   due_date:$('paymentDue').value,note:$('paymentNote').value
  })});
  $('paymentAmount').value='';$('paymentNote').value='';
  await loadPayments();notify('Cobrança manual cadastrada');
 }catch(error){notify(error.message);}
};

$('cancelResetClientPassword').onclick=()=>{
 $('resetClientPassword').value='';
 $('resetClientPasswordForm').classList.add('hidden');
};
$('resetClientPasswordForm').onsubmit=async event=>{
 event.preventDefault();
 const id=$('resetClientId').value;
 const password=$('resetClientPassword').value;
 if(password.length<12){notify('A nova senha deve ter pelo menos 12 caracteres');return;}
 try{
  await request('/admin/clients/'+encodeURIComponent(id)+'/reset-password',{
   method:'POST',body:JSON.stringify({password})
  });
  $('resetClientPassword').value='';
  $('resetClientPasswordForm').classList.add('hidden');
  notify('Senha atualizada. As sessões anteriores desse cliente foram invalidadas.');
 }catch(error){notify(error.message);}
};

$('adminPasswordForm').onsubmit=async event=>{
 event.preventDefault();
 const current=$('adminCurrentPassword').value;
 const newer=$('adminNewPassword').value;
 const confirmation=$('adminConfirmPassword').value;
 if(newer!==confirmation){notify('As senhas novas não coincidem');return;}
 try{
  await request('/auth/change-password',{
   method:'POST',
   body:JSON.stringify({current_password:current,new_password:newer})
  });
  $('adminPasswordForm').reset();
  $('logout').click();
  alert('Senha atualizada. Entre novamente com a nova senha.');
 }catch(error){notify(error.message);}
};

async function loadSubscriptionAudit(){
 const events=await request('/admin/subscriptions/audit');
 const target=$('subscriptionAudit');target.replaceChildren();
 if(!events.length){
  const line=document.createElement('p');line.textContent='Nenhuma renovação registrada';target.append(line);
 }
 for(const e of events){
  const row=document.createElement('p');
  row.textContent=new Date(e.created_at).toLocaleString('pt-BR')+
   ' · '+e.actor+' renovou '+e.client_name+' por '+e.days+
   ' dias · Novo vencimento: '+new Date(e.expires_at).toLocaleDateString('pt-BR');
  target.append(row);
 }
}
$('refreshSubscriptionAudit').onclick=()=>loadSubscriptionAudit().catch(e=>notify(e.message));

$('clientSearchForm').onsubmit=event=>{
 event.preventDefault();
 clientPage=0;
 load('clients').catch(error=>notify(error.message));
};
$('clientSearchClear').onclick=()=>{
 $('clientSearchForm').reset();
 clientPage=0;
 load('clients').catch(error=>notify(error.message));
};
$('clientPrevious').onclick=()=>{
 if(clientPage<=0)return;
 clientPage--;
 load('clients').catch(error=>notify(error.message));
};
$('clientNext').onclick=()=>{
 if($('clientNext').disabled)return;
 clientPage++;
 load('clients').catch(error=>notify(error.message));
};

$('clientExport').onclick=async()=>{
 const button=$('clientExport');
 const params=new URLSearchParams({
  q:$('clientSearchQuery').value.trim(),
  filter:$('clientSearchFilter').value
 });
 button.disabled=true;
 try{
  const response=await fetch(API+'/admin/clients/export?'+params.toString(),{
   headers:{Authorization:'Bearer '+token}
  });
  if(!response.ok){
   const data=await response.json().catch(()=>({}));
   throw Error(data.error||'Falha ao exportar clientes');
  }
  const blob=await response.blob();
  const url=URL.createObjectURL(blob);
  const a=document.createElement('a');
  a.href=url;a.download='nexus-play-clientes.csv';
  document.body.append(a);a.click();a.remove();
  setTimeout(()=>URL.revokeObjectURL(url),1000);
  notify('Relatório CSV gerado conforme os filtros selecionados.');
 }catch(error){notify(error.message);}
 finally{button.disabled=false;}
};

$('paymentExportForm').onsubmit=async(event)=>{
 event.preventDefault();
 const form=$('paymentExportForm'),button=form.querySelector('button[type="submit"]');
 const params=new URLSearchParams({status:$('paymentExportStatus').value});
 if($('paymentExportFrom').value)params.set('from',$('paymentExportFrom').value);
 if($('paymentExportTo').value)params.set('to',$('paymentExportTo').value);
 button.disabled=true;
 try{
  const response=await fetch(API+'/admin/payments/export?'+params,{
   headers:{Authorization:'Bearer '+token}
  });
  if(!response.ok){
   const body=await response.json().catch(()=>({}));
   throw Error(body.error||'Não foi possível exportar cobranças');
  }
  const url=URL.createObjectURL(await response.blob());
  const link=document.createElement('a');
  link.href=url;link.download='nexus-play-financeiro.csv';
  document.body.append(link);link.click();link.remove();
  setTimeout(()=>URL.revokeObjectURL(url),1000);
  notify('Relatório financeiro gerado. Valores conforme registros manuais.');
 }catch(error){notify(error.message);}
 finally{button.disabled=false;}
};
