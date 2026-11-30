import test from 'node:test';
import assert from 'node:assert/strict';
import {checkProductionEnvironment} from './production-preflight.mjs';

const valid=()=>({
  NEXUS_DOMAIN:'nexus.meudominio.com.br',
  NEXUS_ACME_EMAIL:'contato@meudominio.com.br',
  POSTGRES_PASSWORD:'aVeryLongRandomPasswordOf2026',
  DATABASE_URL:'postgres://nexus:aVeryLongRandomPasswordOf2026@db:5432/nexus',
  NEXUS_JWT_SECRET:'0123456789abcdef0123456789abcdef0123456789abcdef'
});

test('aceita configuração de referência com valores reais bem formados',()=>{
  assert.deepEqual(checkProductionEnvironment(valid()),[]);
});
test('rejeita placeholders e domínios de exemplo',()=>{
  const e=checkProductionEnvironment({
    ...valid(),NEXUS_DOMAIN:'api.example.com',
    NEXUS_ACME_EMAIL:'administrador@example.com',
    POSTGRES_PASSWORD:'SUBSTITUA_POR_SENHA_FORTE'
  });
  assert.ok(e.length>=3);
});
test('rejeita banco de dados com senha divergente',()=>{
  const e=checkProductionEnvironment({...valid(),DATABASE_URL:'postgres://nexus:outraSenha@db:5432/nexus'});
  assert.ok(e.some(x=>x.includes('não corresponde')));
});
test('rejeita hostname externo no banco de dados Compose',()=>{
  const e=checkProductionEnvironment({...valid(),DATABASE_URL:'postgres://nexus:aVeryLongRandomPasswordOf2026@host-remoto.example.net:5432/nexus'});
  assert.ok(e.some(x=>x.includes('dentro do Compose')));
});
test('rejeita chave curta ou compartilhada com banco',()=>{
  const e=checkProductionEnvironment({...valid(),NEXUS_JWT_SECRET:'curta'});
  assert.ok(e.some(x=>x.includes('48 bytes')));
  const v=valid();v.NEXUS_JWT_SECRET=v.POSTGRES_PASSWORD;
  assert.ok(checkProductionEnvironment(v).some(x=>x.includes('não reutilize')));
});
test('não retorna valores secretos em mensagens de erro',()=>{
  const v=valid();v.DATABASE_URL='not a valid URL';v.NEXUS_JWT_SECRET='ultraSecretaMasMuitoCurta';
  const messages=checkProductionEnvironment(v).join('\n');
  assert.ok(!messages.includes(v.POSTGRES_PASSWORD));
  assert.ok(!messages.includes(v.NEXUS_JWT_SECRET));
});
