import test from 'node:test';
import assert from 'node:assert/strict';

// Requires a running test API with migrated PostgreSQL, and CI-only seeded admin.
test('favoritos são privados, persistem e obedecem ao bloqueio', async()=>{
 if(!process.env.NEXUS_TEST_BASE_URL)return;
 const api=process.env.NEXUS_TEST_BASE_URL;
 const username='client_'+Math.random().toString(36).slice(2,12);
 async function req(path,token,method='GET',body=null){
  const response=await fetch(api+path,{method,headers:{
   ...(token?{Authorization:'Bearer '+token}:{}),
   ...(body?{'Content-Type':'application/json'}:{})
  },body:body?JSON.stringify(body):undefined});
  return {status:response.status,body:await response.json()};
 }
 const admin=await req('/auth/login',null,'POST',{username:process.env.ADMIN_USERNAME,password:process.env.ADMIN_PASSWORD});
 assert.equal(admin.status,200);
 const adminToken=admin.body.token;
 const expiresAt=new Date(Date.now()+2*86400000).toISOString();
 const client=await req('/admin/clients',adminToken,'POST',{username,password:'testing-password-1234',expires_at:expiresAt});
 assert.equal(client.status,201);
 const newMedia=await req('/admin/contents',adminToken,'POST',{
  title:'Canal CI',kind:'live',synopsis:'Canal de teste',stream_url:'https://example.org/'+username+'/test.m3u8',published:true
 });
 assert.equal(newMedia.status,201);
 const contentId=newMedia.body.id;
 const login=await req('/auth/login',null,'POST',{username,password:'testing-password-1234'});
 assert.equal(login.status,200);
 const token=login.body.token;
 const fav=await req('/favorites/'+contentId,token,'POST');
 assert.equal(fav.status,200);
 const list=await req('/favorites',token);
 assert.ok(list.body.includes(contentId));
 const forbidden=await req('/favorites',null);
 assert.equal(forbidden.status,401);
 const removed=await req('/favorites/'+contentId,token,'DELETE');
 assert.equal(removed.status,200);
 const listAfter=await req('/favorites',token);
 assert.equal(listAfter.body.includes(contentId),false);
 const blocked=await req('/admin/clients/'+client.body.id,adminToken,'PATCH',{status:'blocked'});
 assert.equal(blocked.status,200);
 const noAccess=await req('/favorites',token);
 assert.equal(noAccess.status,401);
});
