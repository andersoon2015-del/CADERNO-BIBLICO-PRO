import test from 'node:test';
import assert from 'node:assert/strict';

test('renovação controlada acumula prazos e registra auditoria',async()=>{
 if(!process.env.NEXUS_TEST_BASE_URL)return;
 const base=process.env.NEXUS_TEST_BASE_URL;
 const req=async(path,token,method='GET',body)=>{
  const r=await fetch(base+path,{method,headers:{
   ...(token?{Authorization:'Bearer '+token}:{}),
   ...(body?{'Content-Type':'application/json'}:{})
  },body:body?JSON.stringify(body):undefined});
  return {status:r.status,body:await r.json()};
 };
 const login=await req('/auth/login',null,'POST',{
  username:process.env.ADMIN_USERNAME,password:process.env.ADMIN_PASSWORD
 });
 assert.equal(login.status,200);
 const admin=login.body.token;
 const username='sub_'+Math.random().toString(36).slice(2,13);
 const created=await req('/admin/clients',admin,'POST',{
  username,password:'subscription-test-password-999',
  expires_at:new Date(Date.now()-3*86400000).toISOString()
 });
 assert.equal(created.status,201);
 const id=created.body.id;
 const oldLogin=await req('/auth/login',null,'POST',{username,password:'subscription-test-password-999'});
 assert.equal(oldLogin.status,403);
 const invalid=await req('/admin/clients/'+id+'/renew',admin,'POST',{days:366});
 assert.equal(invalid.status,400);
 const renewal=await req('/admin/clients/'+id+'/renew',admin,'POST',{days:30});
 assert.equal(renewal.status,200);
 assert.equal(renewal.body.status,'active');
 const first=new Date(renewal.body.expires_at).getTime();
 assert.ok(first>Date.now()+29*86400000);
 assert.ok(first<Date.now()+31*86400000);
 const next=await req('/admin/clients/'+id+'/renew',admin,'POST',{days:30});
 assert.equal(next.status,200);
 const second=new Date(next.body.expires_at).getTime();
 assert.equal(second-first,30*86400000);
 const audit=await req('/admin/subscriptions/audit',admin);
 assert.equal(audit.status,200);
 assert.equal(audit.body.filter(e=>e.client_id===id).length,2);
 assert.ok(audit.body.filter(e=>e.client_id===id).every(e=>e.actor===process.env.ADMIN_USERNAME&&e.days===30));
 const newLogin=await req('/auth/login',null,'POST',{username,password:'subscription-test-password-999'});
 assert.equal(newLogin.status,200);
 assert.equal((await req('/admin/subscriptions/audit',newLogin.body.token)).status,403);
 assert.equal((await req('/admin/clients/'+id+'/renew',newLogin.body.token,'POST',{days:30})).status,403);
 assert.equal((await req('/admin/clients/00000000-0000-4000-8000-000000000001/renew',admin,'POST',{days:30})).status,404);
});
