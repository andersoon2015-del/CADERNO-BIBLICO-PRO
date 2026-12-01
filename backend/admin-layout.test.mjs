import test from 'node:test';
import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';

const html=readFileSync(new URL('./admin.html',import.meta.url),'utf8');
const js=readFileSync(new URL('./admin.js',import.meta.url),'utf8');
const requiredSections=['overview','clients','plans-section','finance','content','renewals-section'];
const requiredElements=['loginForm','dashboard','publicHeader','logout','refreshDashboard','adminNav','goClients',
  'metrics','summary','monthlyFinance','attentionClients','attentionPayments','contents','plans','renewals','payments','users','paymentForm',
  'paymentUser','planForm','userForm','paymentFilter','paymentSearch','clientFilter',
  'clientSearch','exportClients','exportPayments','passwordDialog','passwordResetForm','notice'];

test('Todos os menus do painel real têm um destino único e válido',()=>{
  const ids=[...html.matchAll(/\bid="([^"]+)"/g)].map(x=>x[1]);
  assert.equal(ids.length,new Set(ids).size,'IDs HTML duplicados');
  for(const id of [...requiredElements,...requiredSections]){
    assert.ok(ids.includes(id),'Falta elemento '+id);
  }
  const links=[...html.matchAll(/data-section="([^"]+)"/g)].map(x=>x[1]);
  assert.deepEqual(links,requiredSections);
  assert.match(js,/api\('\/admin\/finance\/summary'\)/);
  assert.match(js,/api\('\/admin\/finance\/monthly'\)/);
  assert.match(js,/function openAdminSection\(id\)/);
  assert.match(js,/openAdminSection\('clients'\)/);
  assert.match(js,/publicHeader'\)\.classList\.add\('hidden'\)/);
  assert.match(js,/publicHeader'\)\.classList\.remove\('hidden'\)/);
});

test('A estrutura do painel real contém tags balanceadas',()=>{
  const stack=[];
  const voids=new Set(['meta','input','img','link','br','hr','source','area','base','embed','wbr']);
  for(const match of html.matchAll(/<\/?([a-z][\w-]*)\b[^>]*>/gi)){
    const tag=match[1].toLowerCase(),token=match[0];
    if(voids.has(tag)||token.endsWith('/>'))continue;
    if(token.startsWith('</')){
      assert.equal(stack.pop(),tag,'Fechamento inválido em '+tag);
    }else stack.push(tag);
  }
  assert.deepEqual(stack,[]);
});

test('Visual escolhido, SVGs internos e recebimentos exclusivamente manuais',()=>{
  assert.match(html,/NEXUS \/ PLAY/);
  for(const symbol of ['nx-dashboard','nx-users','nx-plans','nx-wallet','nx-content','nx-refresh']){
    assert.ok(html.includes('id="'+symbol+'"'));
    assert.ok(html.includes('href="#'+symbol+'"'));
  }
  assert.match(html,/Gerenciar clientes<\/button>/);
  assert.doesNotMatch(html,/Gerenciar clientes →/);
  assert.match(html,/exclusivamente manuais/);
  assert.doesNotMatch(html,/<script[^>]+src="https?:/);
});


test('Atualização manual e filtros com debounce permanecem disponíveis',()=>{
  assert.match(html,/id="refreshDashboard"/);
  assert.match(js,/el\('refreshDashboard'\)\.addEventListener\('click'/);
  assert.match(js,/filterDebounce=setTimeout\(update,300\)/);
  assert.match(js,/button\.disabled=true/);
});
