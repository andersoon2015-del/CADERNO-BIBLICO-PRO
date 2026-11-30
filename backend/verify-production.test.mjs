import test from 'node:test';
import assert from 'node:assert/strict';
import {validateProductionOrigin,verifyProduction} from './verify-production.mjs';

const domain='https://api.nexusplay.com.br';
const headers={
  'content-security-policy':"default-src 'self'; frame-ancestors 'none'",
  'x-frame-options':'DENY',
  'x-content-type-options':'nosniff',
  'strict-transport-security':'max-age=31536000'
};
const response=(status,body={},head={})=>new Response(JSON.stringify(body),{
  status,headers:{'content-type':'application/json',...head}
});
const mock=(overrides={})=>async(url,opts)=>{
  assert.equal(opts.method,'GET');
  assert.equal(opts.redirect,'manual');
  return (overrides[new URL(url).pathname]||{
    '/health':response(200,{ok:true}),
    '/ready':response(200,{ready:true}),
    '/catalog':response(401,{error:'Autenticação necessária'}),
    '/admin/summary':response(401,{error:'Autenticação necessária'}),
    '/admin':response(200,{},headers)
  }[new URL(url).pathname]);
};

test('aceita apenas origem HTTPS pública sem caminhos ou credenciais',()=>{
  assert.equal(validateProductionOrigin(domain+'/'),domain);
  for(const value of ['http://api.nexusplay.com.br','https://localhost','https://192.168.1.20',
    'https://api.example.com','https://api.nexusplay.com.br/admin',
    'https://admin:secret@api.nexusplay.com.br',
    'https://api.nexusplay.com.br:8443','https://api.nexusplay.com.br/?token=foo']){
    assert.throws(()=>validateProductionOrigin(value));
  }
});

test('aprova API saudável e rotas protegidas com headers HTTPS',async()=>{
  const result=await verifyProduction(domain,mock());
  assert.deepEqual(result.failures,[]);
  assert.equal(result.checks.length,5);
});

test('bloqueia publicação se uma rota administrativa ficar pública',async()=>{
  const result=await verifyProduction(domain,mock({
    '/admin/summary':response(200,{users:123})
  }));
  assert.equal(result.failures.length,1);
  assert.match(result.failures[0],/HTTP 401/);
});

test('detecta headers de segurança ausentes no painel',async()=>{
  const result=await verifyProduction(domain,mock({
    '/admin':response(200,{})
  }));
  assert.equal(result.failures.length,1);
  assert.match(result.failures[0],/CSP/);
});

test('detecta banco indisponível e rejeita redirecionamentos',async()=>{
  const result=await verifyProduction(domain,mock({
    '/ready':response(503,{ready:false}),
    '/catalog':response(302,{})
  }));
  assert.equal(result.failures.length,2);
  assert.ok(result.failures.some(x=>x.includes('PostgreSQL')));
  assert.ok(result.failures.some(x=>x.includes('redirecionamento')));
});
