import test from 'node:test';
import assert from 'node:assert/strict';
import {checkAdminBootstrapConfig} from './admin-bootstrap-config.mjs';
const env={
  NEXUS_ADMIN_USERNAME:'admin_nexus',
  NEXUS_ADMIN_PASSWORD:'TesteAdminSenhaSegura!2026',
  DATABASE_URL:'postgres://nexus:placeholder@db:5432/nexus'
};
test('configuração válida de primeiro administrador',()=>{
  assert.deepEqual(checkAdminBootstrapConfig(env),[]);
});
test('rejeita nomes inválidos, senha fraca e ausência do banco',()=>{
  const errors=checkAdminBootstrapConfig({
    NEXUS_ADMIN_USERNAME:'@invalido',
    NEXUS_ADMIN_PASSWORD:'curta'
  });
  assert.equal(errors.length,3);
});
test('erros de validação não revelam senha ou URL do banco',()=>{
  const errors=checkAdminBootstrapConfig({
    NEXUS_ADMIN_USERNAME:'!',
    NEXUS_ADMIN_PASSWORD:'segredo',
    DATABASE_URL:''
  }).join('\n');
  assert.equal(errors.includes('segredo'),false);
  assert.equal(errors.includes('postgres://'),false);
});
