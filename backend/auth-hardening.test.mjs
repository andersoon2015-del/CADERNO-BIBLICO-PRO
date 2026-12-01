import test from 'node:test';
import assert from 'node:assert/strict';
import {createHmac} from 'node:crypto';
import {issueToken,readToken} from './auth.mjs';

const secret='integration-only-secret-at-least-32-characters';
const account={id:'00000000-0000-4000-8000-000000000111',role:'viewer',token_version:0};
function sign(fields) {
  const payload=Buffer.from(JSON.stringify(fields)).toString('base64url');
  const mac=createHmac('sha256',secret).update(payload).digest('base64url');
  return payload+'.'+mac;
}
test('token emitido pelo sistema é válido e contém campos necessários',()=>{
  const token=issueToken(account,secret);
  const decoded=readToken(token,secret);
  assert.equal(decoded.sub,account.id);
  assert.equal(decoded.ver,0);
  assert.equal(decoded.role,'viewer');
});
test('rejeita tokens muito grandes, inválidos e assinatura adulterada',()=>{
  const token=issueToken(account,secret);
  for(const invalid of ['',null,'x'.repeat(3000),token+'.x',
    token.slice(0,-1)+(token.endsWith('x')?'y':'x'),
    token.split('.')[0]+'.'+('*'.repeat(43))]){
    assert.equal(readToken(invalid,secret),null);
  }
});
test('rejeita payload assinado com versão, expiração ou papel inválido',()=>{
  const exp=Math.floor(Date.now()/1000)+60;
  const base={sub:account.id,ver:0,role:'viewer',exp};
  for(const changes of [
    {ver:-1},{ver:'0'},{role:'superadmin'},{exp:exp+86400},
    {exp:Math.floor(Date.now()/1000)-60},{sub:3}
  ]){
    assert.equal(readToken(sign({...base,...changes}),secret),null);
  }
});
