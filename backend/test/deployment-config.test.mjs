import test from 'node:test';
import assert from 'node:assert/strict';
import {validateProductionConfig} from '../../deploy/preflight.mjs';
function env(){
 return {
  NEXUS_DOMAIN:'play.my-company.com',
  TLS_CONTACT_EMAIL:'contact@my-company.com',
  POSTGRES_PASSWORD:'sample-db-strong-password-19',
  JWT_SECRET:'sample-unique-jwt-random-secret-1234567890123456',
  ADMIN_USERNAME:'site_operator',
  ADMIN_PASSWORD:'sample-admin-strong-secret'
 };
}
test('configuração local completa e válida',()=>{
 assert.deepEqual(validateProductionConfig(env()),[]);
});
test('nega domínio exemplo, senha fraca e credenciais repetidas',()=>{
 const bad=env();
 bad.NEXUS_DOMAIN='play.exemplo.com';
 bad.ADMIN_PASSWORD='admin';
 bad.JWT_SECRET=bad.POSTGRES_PASSWORD;
 bad.ADMIN_USERNAME='admin';
 const errors=validateProductionConfig(bad);
 assert.ok(errors.length>=3);
 assert.equal(errors.some(x=>x.includes(bad.JWT_SECRET)),false);
});
test('rejeita domínios que incluem protocolo, porta ou caminhos',()=>{
 for(const value of ['https://example.org','my-company.com:443','my-company.com/secret','localhost']){
  assert.ok(validateProductionConfig({...env(),NEXUS_DOMAIN:value}).some(x=>x.includes('NEXUS_DOMAIN')));
 }
});
