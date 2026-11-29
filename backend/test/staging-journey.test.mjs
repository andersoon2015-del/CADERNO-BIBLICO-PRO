import test from 'node:test';
import assert from 'node:assert/strict';

// Teste isolado de homologação: exige backend real atrás do Nginx /api.
test('cliente real atravessa o proxy, reproduz e perde autorização ao bloquear',async()=>{
 if(!process.env.NEXUS_TEST_BASE_URL)return;
 if(!process.env.ADMIN_USERNAME||!process.env.ADMIN_PASSWORD)throw Error('Credenciais de homologação ausentes');
 const base=process.env.NEXUS_TEST_BASE_URL.replace(/\/$/,'');
 async function call(path,token,method='GET',data){
  const response=await fetch(base+path,{
   method,headers:{
    ...(token?{Authorization:'Bearer '+token}:{}),
    ...(data?{'Content-Type':'application/json'}:{})
   },
   body:data?JSON.stringify(data):undefined
  });
  const json=await response.json();
  return {status:response.status,json};
 }
 const adminLogin=await call('/auth/login',null,'POST',{
  username:process.env.ADMIN_USERNAME,password:process.env.ADMIN_PASSWORD
 });
 assert.equal(adminLogin.status,200);
 const admin=adminLogin.json.token;
 const suffix=Math.random().toString(36).slice(2,12);
 const username='staging_'+suffix;
 const password='staging-client-password-123';
 const registered=await call('/admin/clients',admin,'POST',{
  username,password,expires_at:new Date(Date.now()+86400000*3).toISOString()
 });
 assert.equal(registered.status,201);
 const clientId=registered.json.id;
 const content=await call('/admin/contents',admin,'POST',{
  title:'Canal homologação',kind:'live',published:true,
  stream_url:'https://example.org/staging-'+suffix+'/licensed.m3u8'
 });
 assert.equal(content.status,201);
 const contentId=content.json.id;
 const login=await call('/auth/login',null,'POST',{username,password});
 assert.equal(login.status,200);
 const token=login.json.token;
 const catalog=await call('/catalog',token);
 assert.equal(catalog.status,200);
 assert.ok(catalog.json.some(item=>item.id===contentId));
 const started=await call('/playback/start',token,'POST',{
  content_id:contentId,device_id:'staging-tv'
 });
 assert.equal(started.status,201);
 assert.ok(started.json.session_id);
 assert.equal((await call('/playback/'+started.json.session_id+'/heartbeat',token,'POST',{})).status,200);
 const sessions=await call('/admin/clients/'+clientId+'/sessions',admin);
 assert.equal(sessions.status,200);
 assert.ok(sessions.json.some(x=>x.id===started.json.session_id));
 const allStop=await call('/admin/clients/'+clientId+'/sessions/stop-all',admin,'POST');
 assert.equal(allStop.status,200);
 assert.equal(allStop.json.ended,1);
 assert.equal((await call('/playback/'+started.json.session_id+'/heartbeat',token,'POST',{})).status,404);
 const restarted=await call('/playback/start',token,'POST',{
  content_id:contentId,device_id:'staging-tv'
 });
 assert.equal(restarted.status,201);
 const blocked=await call('/admin/clients/'+clientId,admin,'PATCH',{status:'blocked'});
 assert.equal(blocked.status,200);
 assert.equal((await call('/auth/me',token)).status,401);
 assert.equal((await call('/auth/login',null,'POST',{username,password})).status,403);
 const remaining=await call('/admin/clients/'+clientId+'/sessions',admin);
 assert.equal(remaining.status,200);
 assert.deepEqual(remaining.json,[]);
});
