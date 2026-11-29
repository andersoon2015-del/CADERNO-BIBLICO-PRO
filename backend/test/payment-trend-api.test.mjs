import test from 'node:test';
import assert from 'node:assert/strict';

test('evolução financeira devolve seis meses contínuos e somente a administradores',async()=>{
 if(!process.env.NEXUS_TEST_BASE_URL)return;
 const base=process.env.NEXUS_TEST_BASE_URL;
 const send=(path,token,method='GET',body)=>fetch(base+path,{
  method,headers:{...(token?{Authorization:'Bearer '+token}:{}),
    ...(body?{'Content-Type':'application/json'}:{})},
  body:body?JSON.stringify(body):undefined
 });
 const login=await send('/auth/login',null,'POST',{
  username:process.env.ADMIN_USERNAME,password:process.env.ADMIN_PASSWORD
 });
 assert.equal(login.status,200);
 const admin=(await login.json()).token;
 const endpoint='/admin/payments/trend?month=2042-09';
 const initial=await send(endpoint,admin);
 assert.equal(initial.status,200);
 const before=(await initial.json()).months;
 assert.deepEqual(before.map(x=>x.month),['2042-04','2042-05','2042-06','2042-07','2042-08','2042-09']);
 const name='trend_'+Math.random().toString(36).slice(2,12);
 const client=await send('/admin/clients',admin,'POST',{
  username:name,password:'trend-test-password-1234',
  expires_at:new Date(Date.now()+86400000*25).toISOString()
 });
 assert.equal(client.status,201);
 const client_id=(await client.json()).id;
 const add=async(date,amount)=>send('/admin/payments',admin,'POST',{
  client_id,amount_cents:amount,due_date:date,note:'teste de tendência'
 });
 const a=await add('2042-08-12',4800),b=await add('2042-09-13',3500);
 assert.equal(a.status,201);assert.equal(b.status,201);
 assert.equal((await send('/admin/payments/'+(await a.json()).id,admin,'PATCH',{status:'paid'})).status,200);
 const latest=await send(endpoint,admin);
 assert.equal(latest.status,200);
 const after=(await latest.json()).months;
 assert.equal(after.length,6);
 assert.equal(BigInt(after[4].paid_cents)-BigInt(before[4].paid_cents),4800n);
 assert.equal(BigInt(after[5].pending_cents)-BigInt(before[5].pending_cents),3500n);
 assert.equal(BigInt(after[3].pending_cents)-BigInt(before[3].pending_cents),0n);
 assert.equal((await send('/admin/payments/trend?month=2042-13',admin)).status,400);
 assert.equal((await send('/admin/payments/trend',admin)).status,400);
 assert.equal((await send(endpoint,null)).status,401);
 const clientLogin=await send('/auth/login',null,'POST',{username:name,password:'trend-test-password-1234'});
 assert.equal(clientLogin.status,200);
 assert.equal((await send(endpoint,(await clientLogin.json()).token)).status,403);
});
