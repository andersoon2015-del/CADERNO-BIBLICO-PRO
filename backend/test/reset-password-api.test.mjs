import test from 'node:test';
import assert from 'node:assert/strict';

test('administrador redefine senha e revoga tokens antigos',async()=>{
 if(!process.env.NEXUS_TEST_BASE_URL)return;
 const api=process.env.NEXUS_TEST_BASE_URL;
 const call=async(path,token,method='GET',body)=>{
  const r=await fetch(api+path,{method,headers:{
   ...(token?{Authorization:'Bearer '+token}:{}),
   ...(body?{'Content-Type':'application/json'}:{})
  },body:body?JSON.stringify(body):undefined});
  return {status:r.status,data:await r.json()};
 };
 const login=await call('/auth/login',null,'POST',{
  username:process.env.ADMIN_USERNAME,password:process.env.ADMIN_PASSWORD
 });
 assert.equal(login.status,200);
 const admin=login.data.token;
 const username='reset_'+Math.random().toString(36).slice(2,13);
 const first='initial-client-password-987';
 const second='updated-client-password-654';
 const created=await call('/admin/clients',admin,'POST',{
  username,password:first,expires_at:new Date(Date.now()+86400000).toISOString()
 });
 assert.equal(created.status,201);
 const clientId=created.data.id;
 const before=await call('/auth/login',null,'POST',{username,password:first});
 assert.equal(before.status,200);
 const oldToken=before.data.token;
 assert.equal((await call('/auth/me',oldToken)).status,200);
 const noPrivilege=await call('/admin/clients/'+clientId+'/reset-password',oldToken,'POST',{password:second});
 assert.equal(noPrivilege.status,403);
 const bad=await call('/admin/clients/'+clientId+'/reset-password',admin,'POST',{password:'123'});
 assert.equal(bad.status,400);
 const reset=await call('/admin/clients/'+clientId+'/reset-password',admin,'POST',{password:second});
 assert.equal(reset.status,200);
 assert.equal((await call('/auth/me',oldToken)).status,401);
 assert.equal((await call('/auth/login',null,'POST',{username,password:first})).status,401);
 const after=await call('/auth/login',null,'POST',{username,password:second});
 assert.equal(after.status,200);
 assert.equal((await call('/auth/me',after.data.token)).status,200);
 const missing=await call('/admin/clients/00000000-0000-4000-8000-000000000001/reset-password',admin,'POST',{password:second});
 assert.equal(missing.status,404);
});
