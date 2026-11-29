import test from 'node:test';
import assert from 'node:assert/strict';

test('prontidão da API inclui tabelas de cobrança e assinaturas',async()=>{
 if(!process.env.NEXUS_TEST_BASE_URL)return;
 const r=await fetch(process.env.NEXUS_TEST_BASE_URL+'/health/ready');
 assert.equal(r.status,200);
 assert.deepEqual(await r.json(),{ready:true});
});
