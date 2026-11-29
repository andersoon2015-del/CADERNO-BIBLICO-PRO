let token = null;
let resetTarget = null;
const el=id=>document.getElementById(id);
function notice(message,error=false){el('notice').textContent=message;el('notice').className=error?'error':'ok';}
async function api(path,options={}){
  const headers={...(options.body?{'Content-Type':'application/json'}:{}),...(token?{Authorization:'Bearer '+token}:{})};
  const res=await fetch(path,{...options,headers,cache:'no-store'});
  const data=await res.json();
  if(!res.ok)throw Error(data.error||'Falha na operação');
  return data;
}
const cell=(row,value)=>{const td=document.createElement('td');td.textContent=String(value??'');row.append(td);return td;};
function btn(label,fn){
  const b=document.createElement('button');b.type='button';b.textContent=label;b.addEventListener('click',fn);return b;
}
async function refresh(){
  const [summary,contents,users]=await Promise.all([
    api('/admin/summary'),api('/admin/content'),api('/admin/users')]);
  el('summary').textContent=summary.users+' usuários • '+summary.contents+
    ' conteúdos • '+summary.active_sessions+' reproduções ativas';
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
  el('users').replaceChildren();
  for(const u of users){
    const tr=document.createElement('tr');
    const expired=Boolean(u.expires_at&&new Date(u.expires_at).getTime()<=Date.now());
    cell(tr,u.username);cell(tr,u.role);
    cell(tr,!u.active?'Inativo':expired?'Vencido':'Ativo');
    cell(tr,u.expires_at?new Date(u.expires_at).toLocaleDateString('pt-BR',{timeZone:'UTC'}):'Sem vencimento');
    const td=document.createElement('td');
    if(u.role!=='admin'){
      td.append(btn(u.active?'Desativar':'Ativar',async()=>{
        try{await api('/admin/users/'+encodeURIComponent(u.id)+'/status',
          {method:'POST',body:JSON.stringify({active:!u.active})});await refresh();notice('Status atualizado');}
        catch(e){notice(e.message,true);}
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
el('loginForm').addEventListener('submit',async event=>{
  event.preventDefault();
  try{
    const data=await api('/auth/login',{method:'POST',body:JSON.stringify({
      username:el('username').value,password:el('password').value
    })});
    if(data.role!=='admin')throw Error('Esta conta não é administradora');
    token=data.token;el('password').value='';
    await refresh();el('login').classList.add('hidden');el('dashboard').classList.remove('hidden');
    notice('Acesso autorizado');
  }catch(e){token=null;notice(e.message,true);}
});
el('logout').addEventListener('click',()=>{
  token=null;el('dashboard').classList.add('hidden');el('login').classList.remove('hidden');notice('Sessão encerrada');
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
