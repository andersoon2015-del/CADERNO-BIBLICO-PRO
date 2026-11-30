#!/usr/bin/env node
// Auditoria HTTP(S) de leitura: sem login, alterações, dados de clientes ou credenciais.
import {pathToFileURL} from 'node:url';
import {isIP} from 'node:net';

export function validateProductionOrigin(input) {
  let url;
  try { url=new URL(input); } catch { throw Error('Informe uma URL HTTPS válida'); }
  if(url.protocol!=='https:' || !url.hostname || url.username || url.password ||
     url.port || url.search || url.hash || (url.pathname!==''&&url.pathname!=='/')) {
    throw Error('Use apenas a origem HTTPS pública, sem porta, caminho, usuário ou parâmetros');
  }
  if(isIP(url.hostname.replace(/^\[|\]$/g,'')) || url.hostname==='localhost' ||
     url.hostname.endsWith('.local') || url.hostname.endsWith('.internal') ||
     url.hostname.endsWith('.example') || url.hostname.endsWith('.test') ||
     url.hostname.endsWith('.invalid') ||
     /(^|\.)example\.(com|org|net)$/.test(url.hostname)) {
    throw Error('O domínio deve ser público e definitivo');
  }
  return url.origin;
}

export async function verifyProduction(origin, fetcher=fetch) {
  const base=validateProductionOrigin(origin), failures=[], checks=[];
  async function get(path){
    const response=await fetcher(base+path, {
      method:'GET',redirect:'manual',signal:AbortSignal.timeout(10000),
      headers:{'Accept':'application/json'}
    });
    if(response.status>=300 && response.status<400)
      throw Error(path+': redirecionamento inesperado (HTTP '+response.status+')');
    return response;
  }
  async function audit(label,run){
    try { await run(); checks.push(label); }
    catch(error) { failures.push(label+': '+(error instanceof Error?error.message:'falha de rede')); }
  }
  await audit('HTTPS e serviço ativo',async()=>{
    const response=await get('/health');
    if(response.status!==200)throw Error('HTTP '+response.status);
    if(!(await response.json())?.ok)throw Error('Resposta de saúde inesperada');
  });
  await audit('PostgreSQL acessível pela API',async()=>{
    const response=await get('/ready');
    if(response.status!==200)throw Error('HTTP '+response.status);
    if(!(await response.json())?.ready)throw Error('Banco não está pronto');
  });
  await audit('Catálogo protegido sem login',async()=>{
    const response=await get('/catalog');
    if(response.status!==401)throw Error('Esperado HTTP 401, recebido '+response.status);
  });
  await audit('Administração protegida sem login',async()=>{
    const response=await get('/admin/summary');
    if(response.status!==401)throw Error('Esperado HTTP 401, recebido '+response.status);
  });
  await audit('Cabeçalhos de segurança do painel',async()=>{
    const response=await get('/admin');
    if(response.status!==200)throw Error('HTTP '+response.status);
    if(!response.headers.get('content-security-policy')?.includes("frame-ancestors 'none'"))
      throw Error('CSP/frame-ancestors ausente');
    if(response.headers.get('x-frame-options')?.toUpperCase()!=='DENY')
      throw Error('X-Frame-Options ausente');
    if(response.headers.get('x-content-type-options')?.toLowerCase()!=='nosniff')
      throw Error('X-Content-Type-Options ausente');
    if(!response.headers.get('strict-transport-security')?.includes('max-age='))
      throw Error('HSTS ausente');
  });
  return {checks,failures};
}

if(process.argv[1]&&import.meta.url===pathToFileURL(process.argv[1]).href){
  try {
    const result=await verifyProduction(process.argv[2]||'');
    for(const label of result.checks)console.log('OK:',label);
    for(const issue of result.failures)console.error('ERRO:',issue);
    if(result.failures.length){
      console.error('O ambiente NÃO foi aprovado nesta verificação.');
      process.exitCode=1;
    }else {
      console.log('Verificações externas básicas aprovadas. Ainda confirme firewall, backups e login real.');
    }
  }catch(error){
    console.error('Pré-verificação interrompida:',error instanceof Error?error.message:'erro');
    process.exitCode=1;
  }
}
