import test from 'node:test';
import assert from 'node:assert/strict';

test('painel identifica assinaturas vencidas e prestes a vencer',async()=>{
 if(!process.env.NEXUS_TEST_BASE_URL)return;
 const base=process.env.NEXUS_TEST_BASE_URL;
 const call=async(path,token,method='GET',body)=>{
  const response=await fetch(base+path,{method,headers:{
   ...(token?{Authorization:'Bearer '+token}:{}),
   ...(body?{'Content-Type':'application/json'}:{})
  },body:body?JSON.stringify(body):undefined});
  return {status:response.status,data:await response.json()};
 };
 const adminLogin=await call('/auth/login',null,'POST',{username:process.env.ADMIN_USERNAME,password:process.env.ADMIN_PASSWORD});
 assert.equal(adminLogin.status,200);
 const admin=adminLogin.data.token;
 const random=Math.random().toString(36).slice(2,10);
 const create=async(suffix,offset)=>{
  const r=await call('/admin/clients',admin,'POST',{
   username:'alert_'+suffix+'_'+random,
   password:'temporary-alert-password-77',
   expires_at:new Date(Date.now()+offset*86400000).toISOString()
  });
  assert.equal(r.status,201);
  return r.data;
 };
 const expired=await create('expired',-2);
 const soon=await create('soon',2);
 const later=await create('later',20);
 const attention=await call('/admin/subscriptions/attention',admin);
 assert.equal(attention.status,200);
 assert.equal(attention.data.window_days,7);
 assert.ok(attention.data.summary.expired_count>=1);
 assert.ok(attention.data.summary.expiring_soon_count>=1);
 const expiredItem=attention.data.clients.find(x=>x.id===expired.id);
 const soonItem=attention.data.clients.find(x=>x.id===soon.id);
 assert.equal(expiredItem?.urgency,'expired');
 assert.equal(soonItem?.urgency,'soon');
 assert.equal(attention.data.clients.some(x=>x.id===later.id),false);
 assert.equal((await call('/admin/subscriptions/attention',null)).status,401);
 const clientToken=(await call('/auth/login',null,'POST',{username:soon.username,password:'temporary-alert-password-77'})).data.token;
 assert.equal((await call('/admin/subscriptions/attention',clientToken)).status,403);
});
