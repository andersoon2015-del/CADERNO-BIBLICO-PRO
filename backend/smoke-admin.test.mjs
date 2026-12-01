import test from 'node:test';
import assert from 'node:assert/strict';
import {smokeTest,validateSmokeOrigin} from './smoke-admin.mjs';

const base='http://127.0.0.1:4000';
const username='admin_ci',password='TesteAdminSenhaSegura!2026';
function response(status,value){return new Response(JSON.stringify(value),{status,headers:{'Content-Type':'application/json'}});}
const data={
  '/admin/summary':{users:2,contents:1},
  '/admin/users':[], '/admin/plans':[], '/admin/content':[],
  '/admin/payments':[], '/admin/renewals':[],
  '/admin/finance/summary':{paid_cents:'0',pending_cents:'0'}
};
function fetcher(overrides={}){
  return async(url,options)=>{
    assert.equal(options.redirect,'manual');
    const path=new URL(url).pathname;
    if(path==='/auth/login'){
      assert.equal(options.method,'POST');
      assert.deepEqual(JSON.parse(options.body),{username,password});
      return overrides[path]||response(200,{role:'admin',token:'t'.repeat(48)});
    }
    assert.equal(options.method,'GET');
    assert.equal(options.headers.Authorization,'Bearer '+'t'.repeat(48));
    return overrides[path]||response(200,data[path]);
  };
}
test('somente localhost HTTP explícito para o teste local',()=>{
  assert.equal(validateSmokeOrigin(base,true),base);
  assert.throws(()=>validateSmokeOrigin(base,false));
  assert.throws(()=>validateSmokeOrigin('http://192.168.1.100:4000',true));
  assert.throws(()=>validateSmokeOrigin('https://example.com'));
});
test('verificação somente leitura cobre painel e financeiro',async()=>{
  const result=await smokeTest(base,{username,password,allowLocal:true,fetcher:fetcher()});
  assert.deepEqual(result.failures,[]);
  assert.equal(result.checks.length,8);
});
test('recusa login viewer e não consulta endpoints administrativos',async()=>{
  const calls=[];
  const fake=async(url,options)=>{
    calls.push(new URL(url).pathname);
    return response(200,{role:'viewer',token:'t'.repeat(48)});
  };
  const result=await smokeTest(base,{username,password,allowLocal:true,fetcher:fake});
  assert.equal(result.failures.length,1);
  assert.deepEqual(calls,['/auth/login']);
});
test('detecta falha no financeiro sem alterar dados',async()=>{
  const result=await smokeTest(base,{
    username,password,allowLocal:true,
    fetcher:fetcher({'/admin/finance/summary':response(503,{error:'indisponível'})})
  });
  assert.equal(result.failures.length,1);
  assert.match(result.failures[0],/Resumo financeiro/);
});
