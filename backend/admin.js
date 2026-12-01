let token = null;
let resetTarget = null;
let lastDashboardData = null;
const el=id=>document.getElementById(id);
function notice(message,error=false){el('notice').textContent=message;el('notice').className=error?'error':'ok';}
async function api(path,options={}){
  const headers={...(options.body?{'Content-Type':'application/json'}:{}),...(token?{Authorization:'Bearer '+token}:{})};
  const res=await fetch(path,{...options,headers,cache:'no-store'});
  const data=await res.json();
  if(!res.ok)throw Error(data.error||'Falha na operação');
  return data;
}
function formatCents(value){
  const cents=BigInt(value);
  const prefix=cents<0n?'-':'';
  const positive=cents<0n?-cents:cents;
  return prefix+'R$ '+(positive/100n).toLocaleString('pt-BR')+','+(positive%100n).toString().padStart(2,'0');
}
const cell=(row,value)=>{const td=document.createElement('td');td.textContent=String(value??'');row.append(td);return td;};
function btn(label,fn){
  const b=document.createElement('button');b.type='button';b.textContent=label;b.addEventListener('click',fn);return b;
}
async function refresh(){
  const [summary,contents,users,plans,payments,renewals,financeSummary,monthlyFinance]=await Promise.all([
    api('/admin/summary'),api('/admin/content'),api('/admin/users'),api('/admin/plans'),
    api('/admin/payments'),api('/admin/renewals'),api('/admin/finance/summary'),
    api('/admin/finance/monthly')]);
  el('summary').textContent=summary.users+' usuários • '+summary.contents+
    ' conteúdos • '+summary.active_sessions+' reproduções ativas';
  lastDashboardData={users,payments};
  const clients=users.filter(u=>u.role==='viewer');
  const now=Date.now(),week=now+7*86400000;
  const expiredClients=clients.filter(u=>u.active&&u.expires_at&&Date.parse(u.expires_at)<=now).length;
  const expiringClients=clients.filter(u=>u.active&&u.expires_at&&Date.parse(u.expires_at)>now&&Date.parse(u.expires_at)<=week).length;
  // Os totais vêm de consulta global ao livro financeiro. A tabela continua limitada a 500 linhas.
  const receivedTotal=formatCents(financeSummary.paid_cents);
  const pendingTotal=formatCents(financeSummary.pending_cents);
  const metrics=[
    ['Clientes',clients.length.toLocaleString('pt-BR')],
    ['Vencidos',String(expiredClients)],
    ['Vencem em 7 dias',String(expiringClients)],
    ['Recebimentos registrados',receivedTotal],
    ['Pagamentos pendentes',pendingTotal]
  ];
  const attentionClients=el('attentionClients');
  attentionClients.replaceChildren();
  const nearExpiry=clients.filter(u=>u.active&&u.expires_at&&Date.parse(u.expires_at)<=week)
    .sort((a,b)=>Date.parse(a.expires_at)-Date.parse(b.expires_at)).slice(0,6);
  for(const u of nearExpiry){
    const item=document.createElement('div');item.className='attention-item';
    const name=document.createElement('strong');name.textContent=u.username;
    const status=document.createElement('span');
    status.textContent=Date.parse(u.expires_at)<=now?'Vencido':'Vence em '+new Date(u.expires_at).toLocaleDateString('pt-BR',{timeZone:'UTC'});
    item.append(name,status);attentionClients.append(item);
  }
  if(!nearExpiry.length){
    const empty=document.createElement('p');empty.className='small';
    empty.textContent='Nenhum cliente com vencimento próximo nos registros exibidos.';
    attentionClients.append(empty);
  }
  const attentionPayments=el('attentionPayments');
  attentionPayments.replaceChildren();
  const pendingRecords=payments.filter(p=>p.status==='pending').slice(0,6);
  for(const p of pendingRecords){
    const item=document.createElement('div');item.className='attention-item';
    const name=document.createElement('strong');name.textContent=p.username;
    const amount=document.createElement('span');
    amount.textContent=(p.amount_cents/100).toLocaleString('pt-BR',{style:'currency',currency:'BRL'});
    item.append(name,amount);attentionPayments.append(item);
  }
  if(!pendingRecords.length){
    const empty=document.createElement('p');empty.className='small';
    empty.textContent='Nenhum pagamento pendente entre os últimos 500 lançamentos.';
    attentionPayments.append(empty);
  }
  const metricRoot=el('metrics');metricRoot.replaceChildren();
  for(const [label,value] of metrics){
    const box=document.createElement('div');box.className='metric';
    const strong=document.createElement('strong');strong.textContent=value;
    const caption=document.createElement('span');caption.textContent=label;
    box.append(strong,caption);metricRoot.append(box);
  }
  const monthlyRoot=el('monthlyFinance');
  monthlyRoot.replaceChildren();
  const monthsMax=monthlyFinance.reduce((max,m)=>{
    const amount=BigInt(m.cents);
    return amount>max?amount:max;
  },0n);
  for(const month of monthlyFinance){
    const container=document.createElement('div');container.className='monthly-bar';
    const amount=BigInt(month.cents);
    const amountLabel=document.createElement('span');
    amountLabel.className='monthly-bar-value';amountLabel.textContent=formatCents(month.cents);
    const track=document.createElement('div');track.className='monthly-bar-track';
    const fill=document.createElement('div');fill.className='monthly-bar-fill';
    const percent=monthsMax===0n?0:Number(amount*100n/monthsMax);
    fill.style.height=Math.min(100,Math.max(0,percent))+'%';
    track.append(fill);
    const title=document.createElement('span');title.className='monthly-bar-label';
    const [year,monthNumber]=month.month.split('-').map(Number);
    title.textContent=new Date(Date.UTC(year,monthNumber-1,1)).toLocaleDateString('pt-BR',{timeZone:'UTC',month:'short'});
    container.title=month.month+': '+formatCents(month.cents)+' em '+month.records+' pagamentos';
    container.append(amountLabel,track,title);monthlyRoot.append(container);
  }
  el('contents').replaceChildren();
  for(const c of contents){
    const tr=document.createElement('tr');
    cell(tr,c.title);cell(tr,c.kind);cell(tr,c.published?'Sim':'Não');cell(tr,c.has_stream?'Configurada':'Não');
    const td=document.createElement('td');
    td.append(btn('Editar',async()=>{
      const title=prompt('Título:',c.title);
      if(title===null)return;
      const synopsis=prompt('Sinopse:',c.synopsis||'');
      if(synopsis===null)return;
      try{
        await api('/admin/content/'+encodeURIComponent(c.id),{
          method:'PATCH',body:JSON.stringify({title,synopsis})
        });
        await refresh();notice('Conteúdo atualizado');
      }catch(e){notice(e.message,true);}
    }));
    td.append(btn(c.published?'Despublicar':'Publicar',async()=>{
      if(c.published&&!confirm('Retirar '+c.title+' do catálogo?'))return;
      try{
        await api('/admin/content/'+encodeURIComponent(c.id),{
          method:'PATCH',body:JSON.stringify({published:!c.published})
        });
        await refresh();notice('Publicação atualizada');
      }catch(e){notice(e.message,true);}
    }));
    td.append(btn('Alterar link',async()=>{
      const url=prompt('Nova URL HTTPS autorizada (vazio remove o link):');
      if(url===null)return;
      try{
        await api('/admin/content/'+encodeURIComponent(c.id),{
          method:'PATCH',body:JSON.stringify({stream_url:url})
        });
        await refresh();notice('Link de transmissão atualizado');
      }catch(e){notice(e.message,true);}
    }));
    td.append(btn('Excluir',async()=>{
      if(!confirm('Excluir definitivamente '+c.title+'?'))return;
      try{await api('/admin/content/'+encodeURIComponent(c.id),{method:'DELETE'});await refresh();notice('Conteúdo excluído');}
      catch(e){notice(e.message,true);}
    }));
    tr.append(td);el('contents').append(tr);
  }
  el('renewals').replaceChildren();
  for(const r of renewals){
    const tr=document.createElement('tr');
    cell(tr,r.username);cell(tr,r.plan_name);cell(tr,r.duration_days);
    cell(tr,r.previous_expiry?new Date(r.previous_expiry).toLocaleDateString('pt-BR',{timeZone:'UTC'}):'Sem data');
    cell(tr,new Date(r.new_expiry).toLocaleDateString('pt-BR',{timeZone:'UTC'}));
    cell(tr,r.reference);
    el('renewals').append(tr);
  }
  const paymentUser=el('paymentUser');
  const selected=paymentUser.value;
  paymentUser.replaceChildren();
  const blank=document.createElement('option');
  blank.value='';blank.textContent='Selecione';
  paymentUser.append(blank);
  for(const u of users.filter(user=>user.role==='viewer')){
    const option=document.createElement('option');
    option.value=u.id;
    option.textContent=u.username;
    paymentUser.append(option);
  }
  if(users.some(u=>u.id===selected&&u.role==='viewer'))paymentUser.value=selected;

  el('payments').replaceChildren();
  const paymentTerm=el('paymentSearch').value.trim().toLocaleLowerCase('pt-BR');
  const paymentStatus=el('paymentFilter').value;
  for(const p of payments.filter(p=>
    (paymentStatus==='all'||p.status===paymentStatus)&&
    (!paymentTerm||(p.username+' '+p.reference+' '+(p.plan_name||'')).toLocaleLowerCase('pt-BR').includes(paymentTerm))
  )){
    const tr=document.createElement('tr');
    cell(tr,p.username);cell(tr,p.plan_name||'Sem plano');
    cell(tr,(p.amount_cents/100).toLocaleString('pt-BR',{style:'currency',currency:'BRL'}));
    cell(tr,p.method);cell(tr,p.status==='paid'?'Pago':'Pendente');
    cell(tr,p.reference);
    cell(tr,new Date(p.created_at).toLocaleDateString('pt-BR'));
    const action=document.createElement('td');
    if(p.status==='pending')action.append(btn('Confirmar pagamento',async()=>{
      if(!confirm('Confirmar recebimento do pagamento '+p.reference+'?'))return;
      try{
        await api('/admin/payments/'+encodeURIComponent(p.id)+'/confirm',{method:'POST'});
        await refresh();notice('Recebimento registrado');
      }catch(e){notice(e.message,true);}
    }));
    tr.append(action);el('payments').append(tr);
  }
  el('plans').replaceChildren();
  for(const p of plans){
    const tr=document.createElement('tr');
    cell(tr,p.name);
    cell(tr,(p.price_cents/100).toLocaleString('pt-BR',{style:'currency',currency:'BRL'}));
    cell(tr,p.duration_days+' dias');
    cell(tr,p.active?'Ativo':'Inativo');
    const td=document.createElement('td');
    td.append(btn(p.active?'Desativar':'Ativar',async()=>{
      try{
        await api('/admin/plans/'+encodeURIComponent(p.id)+'/status',{
          method:'POST',body:JSON.stringify({active:!p.active})
        });
        await refresh();notice('Status do plano atualizado');
      }catch(e){notice(e.message,true);}
    }));
    tr.append(td);el('plans').append(tr);
  }
  el('users').replaceChildren();
  const clientTerm=el('clientSearch').value.trim().toLocaleLowerCase('pt-BR');
  const clientFilter=el('clientFilter').value;
  const filteredUsers=users.filter(u=>{
    if(clientTerm&&!(u.username+' '+(u.plan_name||'')).toLocaleLowerCase('pt-BR').includes(clientTerm))return false;
    const expiry=u.expires_at?Date.parse(u.expires_at):null;
    if(clientFilter==='inactive')return !u.active;
    if(clientFilter==='expired')return u.active&&expiry!==null&&expiry<=now;
    if(clientFilter==='expiring')return u.active&&expiry!==null&&expiry>now&&expiry<=week;
    if(clientFilter==='active')return u.active&&(expiry===null||expiry>now);
    return true;
  });
  for(const u of filteredUsers){
    const tr=document.createElement('tr');
    const expired=Boolean(u.expires_at&&new Date(u.expires_at).getTime()<=Date.now());
    cell(tr,u.username);cell(tr,u.role);
    cell(tr,!u.active?'Inativo':expired?'Vencido':'Ativo');
    cell(tr,u.expires_at?new Date(u.expires_at).toLocaleDateString('pt-BR',{timeZone:'UTC'}):'Sem vencimento');
    cell(tr,u.plan_name||'Não atribuído');
    const td=document.createElement('td');
    if(u.role!=='admin'){
      td.append(btn(u.active?'Desativar':'Ativar',async()=>{
        try{await api('/admin/users/'+encodeURIComponent(u.id)+'/status',
          {method:'POST',body:JSON.stringify({active:!u.active})});await refresh();notice('Status atualizado');}
        catch(e){notice(e.message,true);}
      }));
      td.append(btn('Alterar plano',async()=>{
        const choices=plans.filter(p=>p.active||p.id===u.plan_id);
        const options=choices.map(p=>p.id+' - '+p.name).join('\n');
        const choice=prompt('Cole o ID do plano desejado (vazio remove):\n'+options,u.plan_id||'');
        if(choice===null)return;
        const planId=choice.trim()||null;
        if(planId!==null&&!choices.some(p=>p.id===planId&&p.active)){
          notice('Selecione o ID de um plano ativo',true);return;
        }
        try{
          await api('/admin/users/'+encodeURIComponent(u.id)+'/plan',{
            method:'POST',body:JSON.stringify({plan_id:planId})
          });
          await refresh();notice('Plano do cliente atualizado');
        }catch(e){notice(e.message,true);}
      }));
      td.append(btn('Renovar manualmente',async()=>{
        const plan=plans.find(p=>p.id===u.plan_id);
        if(!plan||!plan.active){notice('Atribua um plano ativo antes de renovar',true);return;}
        if(!u.expires_at){notice('Defina uma validade inicial para a conta',true);return;}
        const reference='renew-'+crypto.randomUUID();
        const message='Renovar '+u.username+' por '+plan.duration_days+' dias do plano '+plan.name+'? Esta ação não gera cobrança nem confirma pagamento.';
        if(!confirm(message))return;
        try{
          const renewal=await api('/admin/users/'+encodeURIComponent(u.id)+'/renew',{
            method:'POST',body:JSON.stringify({reference})
          });
          await refresh();
          notice('Renovação manual registrada. Nova validade: '+new Date(renewal.expires_at).toLocaleDateString('pt-BR',{timeZone:'UTC'}));
        }catch(e){notice(e.message,true);}
      }));
      td.append(btn('Redefinir senha',()=>{
        resetTarget={id:u.id,username:u.username};
        el('passwordResetUsername').textContent='Cliente: '+u.username;
        el('passwordResetForm').reset();
        el('passwordDialog').showModal();
        el('resetPassword').focus();
      }));
      td.append(btn('Alterar validade',async()=>{
        const current=u.expires_at?new Date(u.expires_at).toISOString().slice(0,10):'';
        const input=prompt('Validade (AAAA-MM-DD). Deixe vazio para retirar o vencimento:',current);
        if(input===null)return;
        if(input.trim()!==''&&!/^\d{4}-\d{2}-\d{2}$/.test(input.trim())){
          notice('Informe a data no formato AAAA-MM-DD',true);return;
        }
        const date=input.trim()?new Date(input.trim()+'T23:59:59.999Z'):null;
        if(date&&(!Number.isFinite(date.getTime())||date.toISOString().slice(0,10)!==input.trim())){
          notice('Data inválida',true);return;
        }
        try{
          await api('/admin/users/'+encodeURIComponent(u.id)+'/expiry',{
            method:'POST',body:JSON.stringify({expires_at:date?date.toISOString():null})
          });
          await refresh();notice('Validade atualizada');
        }catch(e){notice(e.message,true);}
      }));
    }
    tr.append(td);el('users').append(tr);
  }
}
function openAdminSection(id){
  const section=el(id);
  if(!section||!section.classList.contains('workspace-section'))return;
  for(const panel of document.querySelectorAll('#dashboard .workspace-section')){
    panel.classList.toggle('current',panel.id===id);
  }
  for(const button of document.querySelectorAll('#adminNav [data-section]')){
    const selected=button.dataset.section===id;
    button.classList.toggle('current',selected);
    button.setAttribute('aria-current',selected?'page':'false');
  }
  if(window.location.hash!=='#'+id)history.replaceState(null,'','#'+id);
  window.scrollTo({top:0,behavior:'instant'});
}
el('adminNav').addEventListener('click',event=>{
  const button=event.target.closest('[data-section]');
  if(button)openAdminSection(button.dataset.section);
});
el('goClients').addEventListener('click',()=>openAdminSection('clients'));
document.querySelectorAll('[data-open-section]').forEach(button=>{
  button.addEventListener('click',()=>openAdminSection(button.dataset.openSection));
});

el('loginForm').addEventListener('submit',async event=>{
  event.preventDefault();
  try{
    const data=await api('/auth/login',{method:'POST',body:JSON.stringify({
      username:el('username').value,password:el('password').value
    })});
    if(data.role!=='admin')throw Error('Esta conta não é administradora');
    token=data.token;el('password').value='';
    await refresh();el('login').classList.add('hidden');el('publicHeader').classList.add('hidden');el('dashboard').classList.remove('hidden');
    const requested=window.location.hash.slice(1);
    openAdminSection(el(requested)?.classList.contains('workspace-section')?requested:'overview');
    notice('Acesso autorizado');
  }catch(e){token=null;notice(e.message,true);}
});
el('logout').addEventListener('click',()=>{
  token=null;lastDashboardData=null;el('dashboard').classList.add('hidden');el('publicHeader').classList.remove('hidden');el('login').classList.remove('hidden');notice('Sessão encerrada');
});
el('contentForm').addEventListener('submit',async event=>{
  event.preventDefault();
  const form=event.currentTarget,f=new FormData(form);
  try{
    await api('/admin/content',{method:'POST',body:JSON.stringify({
      title:f.get('title'),kind:f.get('kind'),synopsis:f.get('synopsis'),
      stream_url:f.get('stream_url'),published:f.get('published')==='on'
    })});
    form.reset();await refresh();notice('Conteúdo adicionado');
  }catch(e){notice(e.message,true);}
});
el('userForm').addEventListener('submit',async event=>{
  event.preventDefault();
  const form=event.currentTarget,f=new FormData(form);
  try{
    await api('/admin/users',{method:'POST',body:JSON.stringify({
      username:f.get('username'),password:f.get('password'),
      expires_at:f.get('expires_at')?f.get('expires_at')+'T23:59:59Z':null
    })});
    form.reset();await refresh();notice('Usuário criado');
  }catch(e){notice(e.message,true);}
});

// Senhas nunca são passadas para prompt nem exibidas como texto normal.
el('cancelPasswordReset').addEventListener('click',()=>el('passwordDialog').close());
el('passwordDialog').addEventListener('close',()=>{
  resetTarget=null;
  el('passwordResetForm').reset();
});
el('passwordResetForm').addEventListener('submit',async event=>{
  event.preventDefault();
  if(!resetTarget)return;
  const pass=el('resetPassword').value;
  const confirmPass=el('resetPasswordConfirm').value;
  if(pass.length<12||pass.length>256){notice('Senha deve ter de 12 a 256 caracteres',true);return;}
  if(pass!==confirmPass){notice('As senhas informadas são diferentes',true);return;}
  const id=resetTarget.id;
  try{
    await api('/admin/users/'+encodeURIComponent(id)+'/password',{
      method:'POST',body:JSON.stringify({password:pass})
    });
    el('passwordDialog').close();
    notice('Senha redefinida; o cliente deverá entrar novamente');
  }catch(e){notice(e.message,true);}
});

el('planForm').addEventListener('submit',async event=>{
  event.preventDefault();
  const form=event.currentTarget,f=new FormData(form);
  const rawPrice=String(f.get('price')||'');
  const [reais,centavos='']=rawPrice.split('.');
  const cents=Number(reais)*100+Number((centavos+'00').slice(0,2));
  const days=Number(f.get('duration_days'));
  if(!/^\d+(?:\.\d{1,2})?$/.test(rawPrice)||!Number.isSafeInteger(cents)||cents<0||
     !Number.isSafeInteger(days)||days<1||days>3650){
    notice('Preço ou duração inválidos',true);return;
  }
  try{
    await api('/admin/plans',{method:'POST',body:JSON.stringify({
      name:f.get('name'),price_cents:cents,duration_days:days
    })});
    form.reset();await refresh();notice('Plano criado');
  }catch(e){notice(e.message,true);}
});

el('paymentForm').addEventListener('submit',async event=>{
  event.preventDefault();
  const form=event.currentTarget,f=new FormData(form);
  const amount=String(f.get('amount')||'');
  if(!/^\d+(?:\.\d{1,2})?$/.test(amount)){
    notice('Informe o valor em reais com até duas casas decimais',true);return;
  }
  const [integer,decimal='']=amount.split('.');
  const cents=Number(integer)*100+Number((decimal+'00').slice(0,2));
  if(!Number.isSafeInteger(cents)||cents<1||cents>100000000){
    notice('Valor fora do intervalo permitido',true);return;
  }
  try{
    await api('/admin/payments',{method:'POST',body:JSON.stringify({
      user_id:f.get('user_id'),amount_cents:cents,method:f.get('method'),
      status:f.get('status'),reference:f.get('reference'),note:f.get('note')
    })});
    form.reset();await refresh();notice('Pagamento registrado');
  }catch(e){notice(e.message,true);}
});

// Evita disparar oito chamadas de API a cada tecla digitada.
let filterDebounce;
for(const id of ['clientSearch','clientFilter','paymentSearch','paymentFilter']){
  const isFilter=id.endsWith('Filter');
  el(id).addEventListener(isFilter?'change':'input',()=>{
    clearTimeout(filterDebounce);
    if(!token)return;
    const update=()=>refresh().catch(e=>notice(e.message,true));
    if(isFilter)update();
    else filterDebounce=setTimeout(update,300);
  });
}
el('refreshDashboard').addEventListener('click',async()=>{
  if(!token)return;
  const button=el('refreshDashboard');
  button.disabled=true;
  button.textContent='Atualizando…';
  try{
    await refresh();
    notice('Dados do painel atualizados');
  }catch(e){notice(e.message,true);}
  finally{
    button.disabled=false;
    button.textContent='Atualizar dados';
  }
});

function csvCell(value){
  const text=String(value??'');
  // Prevent spreadsheet applications interpreting values as formulas.
  const safe=/^[\s]*[=+@-]/.test(text)?"'"+text:text;
  return '"'+safe.replaceAll('"','""')+'"';
}
function downloadCsv(filename,headers,rows){
  const content='\uFEFF'+[headers,...rows].map(row=>row.map(csvCell).join(';')).join('\r\n');
  const blob=new Blob([content],{type:'text/csv;charset=utf-8'});
  const link=document.createElement('a');
  const url=URL.createObjectURL(blob);
  link.href=url;link.download=filename;
  document.body.append(link);link.click();link.remove();
  setTimeout(()=>URL.revokeObjectURL(url),1000);
}
el('exportClients').addEventListener('click',()=>{
  if(!token||!lastDashboardData)return;
  const rows=lastDashboardData.users.filter(u=>u.role==='viewer').map(u=>[
    u.username,u.plan_name||'',u.active?'Sim':'Não',u.expires_at||'',u.created_at||''
  ]);
  downloadCsv('nexus-clientes.csv',['Cliente','Plano','Ativo','Vencimento UTC','Cadastro UTC'],rows);
  notice('Exportação de clientes criada neste navegador');
});
el('exportPayments').addEventListener('click',()=>{
  if(!token||!lastDashboardData)return;
  const rows=lastDashboardData.payments.map(p=>[
    p.username,p.plan_name||'',String(p.amount_cents),p.method,p.status,
    p.reference,p.created_at,p.paid_at||'',p.note||''
  ]);
  downloadCsv('nexus-pagamentos.csv',
    ['Cliente','Plano','Valor em centavos','Forma','Status','Referência','Cadastro UTC','Pagamento UTC','Observação'],rows);
  notice('Exportação dos últimos 500 pagamentos criada neste navegador');
});
