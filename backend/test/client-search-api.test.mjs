import test from 'node:test';
import assert from 'node:assert/strict';

test('busca paginada e filtros de clientes são exclusivos para administradores',async()=>{
 if(!process.env.NEXUS_TEST_BASE_URL)return;
 const base=process.env.NEXUS_TEST_BASE_URL;
 async function call(path,token,method='GET',body){
  const r=await fetch(base+path,{method,headers:{
   ...(token?{Authorization:'Bearer '+token}:{}),
   ...(body?{'Content-Type':'application/json'}:{})
  },body:body?JSON.stringify(body):undefined});
  return {status:r.status,json:await r.json()};
 }
 const adminLogin=await call('/auth/login',null,'POST',{
  username:process.env.ADMIN_USERNAME,password:process.env.ADMIN_PASSWORD
 });
 assert.equal(adminLogin.status,200);
 const admin=adminLogin.json.token;
 const prefix='filter_'+Math.random().toString(36).slice(2,10);
 const create=async(suffix,days)=>{
  const r=await call('/admin/clients',admin,'POST',{
   username:prefix+'_'+suffix,password:'filter-test-strong-password-123',
   expires_at:new Date(Date.now()+days*86400000).toISOString()
  });
  assert.equal(r.status,201);
  return r.json;
 };
 const active=await create('active',20);
 const expired=await create('expired',-2);
 const soon=await create('soon',2);
 const blocked=await create('blocked',20);
 assert.equal((await call('/admin/clients/'+blocked.id,admin,'PATCH',{status:'blocked'})).status,200);
 const filter=async(status,offset=0,limit=30)=>{
  const p=new URLSearchParams({q:prefix,filter:status,offset:String(offset),limit:String(limit)});
  return call('/admin/clients/search?'+p,admin);
 };
 const all=await filter('all',0,2);
 assert.equal(all.status,200);
 assert.equal(all.json.total,4);
 assert.equal(all.json.items.length,2);
 const page2=await filter('all',2,2);
 assert.equal(page2.json.items.length,2);
 assert.equal(new Set([...all.json.items,...page2.json.items].map(x=>x.id)).size,4);
 assert.deepEqual(new Set((await filter('active')).json.items.map(x=>x.id)),new Set([active.id,soon.id]));
 assert.deepEqual((await filter('expired')).json.items.map(x=>x.id),[expired.id]);
 assert.deepEqual((await filter('blocked')).json.items.map(x=>x.id),[blocked.id]);
 assert.deepEqual((await filter('soon')).json.items.map(x=>x.id),[soon.id]);
 const literal=await call('/admin/clients/search?'+new URLSearchParams({q:prefix+'_act',filter:'all'}),admin);
 assert.equal(literal.json.total,1);
 assert.equal((await call('/admin/clients/search?limit=101',admin)).status,400);
 assert.equal((await call('/admin/clients/search?filter=other',admin)).status,400);
 assert.equal((await call('/admin/clients/search',null)).status,401);
 const clientLogin=await call('/auth/login',null,'POST',{username:active.username,password:'filter-test-strong-password-123'});
 assert.equal(clientLogin.status,200);
 assert.equal((await call('/admin/clients/search',clientLogin.json.token)).status,403);
});
