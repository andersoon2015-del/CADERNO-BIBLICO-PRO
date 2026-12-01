#!/usr/bin/env node
// Verificação autenticada SOMENTE LEITURA para a beta do Nexus Play.
// Credenciais são recebidas por variáveis de ambiente; não são impressas.
import {pathToFileURL} from 'node:url';
import {validateProductionOrigin} from './verify-production.mjs';

export function validateSmokeOrigin(input,allowLocal=false) {
  if(allowLocal && /^http:\/\/(?:127\.0\.0\.1|localhost)(?::\d{2,5})?\/?$/.test(input)){
    return new URL(input).origin;
  }
  return validateProductionOrigin(input);
}

export async function smokeTest(origin,{username,password,allowLocal=false,fetcher=fetch}={}) {
  const base=validateSmokeOrigin(origin,allowLocal);
  if(typeof username!=='string' || !username.trim() ||
     typeof password!=='string' || password.length<12) {
    throw Error('Configure NEXUS_SMOKE_ADMIN_USERNAME e NEXUS_SMOKE_ADMIN_PASSWORD de forma privada');
  }
  const checks=[],failures=[];
  async function check(name,action) {
    try{await action();checks.push(name);}
    catch(e){failures.push(name+': '+(e instanceof Error?e.message:'erro de rede'));}
  }
  async function request(path,token,body) {
    const r=await fetcher(base+path,{
      method:body?'POST':'GET',
      redirect:'manual',
      headers:{
        Accept:'application/json',
        ...(body?{'Content-Type':'application/json'}:{}),
        ...(token?{Authorization:'Bearer '+token}:{})
      },
      ...(body?{body:JSON.stringify(body)}:{}),
      signal:AbortSignal.timeout(10000)
    });
    if(r.status>=300&&r.status<400) throw Error('Redirecionamento inesperado');
    return r;
  }
  let token;
  await check('Login administrador',async()=>{
    const response=await request('/auth/login',null,{username,password});
    if(response.status!==200)throw Error('Login falhou (HTTP '+response.status+')');
    const data=await response.json();
    if(data.role!=='admin'||typeof data.token!=='string'||data.token.length<30){
      throw Error('Permissão ou token inválido');
    }
    token=data.token;
  });
  if(!token)return {checks,failures};
  const targets=[
    ['Resumo administrativo','/admin/summary',x=>Number.isInteger(x.users)&&Number.isInteger(x.contents)],
    ['Clientes','/admin/users',Array.isArray],
    ['Planos','/admin/plans',Array.isArray],
    ['Catálogo administrativo','/admin/content',Array.isArray],
    ['Pagamentos manuais','/admin/payments',Array.isArray],
    ['Renovações manuais','/admin/renewals',Array.isArray],
    ['Resumo financeiro','/admin/finance/summary',x=>x&&typeof x==='object'&&'paid_cents' in x]
  ];
  for(const [label,path,valid] of targets) {
    await check(label,async()=>{
      const response=await request(path,token);
      if(response.status!==200)throw Error('HTTP '+response.status);
      const data=await response.json();
      if(!valid(data))throw Error('Resposta inesperada');
    });
  }
  return {checks,failures};
}

if(process.argv[1]&&import.meta.url===pathToFileURL(process.argv[1]).href) {
  try{
    const result=await smokeTest(process.env.NEXUS_SMOKE_BASE_URL||'',{
      username:process.env.NEXUS_SMOKE_ADMIN_USERNAME,
      password:process.env.NEXUS_SMOKE_ADMIN_PASSWORD,
      allowLocal:process.env.NEXUS_SMOKE_ALLOW_LOCAL==='SIM'
    });
    for(const label of result.checks)console.log('OK:',label);
    for(const issue of result.failures)console.error('ERRO:',issue);
    if(result.failures.length)process.exitCode=1;
    else console.log('Verificação autenticada somente leitura aprovada.');
  }catch(e){
    // Não mostrar corpo da resposta, headers, tokens, URL com credenciais ou senhas.
    console.error('ERRO: configuração inválida ou conexão interrompida.');
    process.exitCode=1;
  }
}
