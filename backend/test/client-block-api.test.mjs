import test from 'node:test';
import assert from 'node:assert/strict';

test('bloquear cliente revoga JWT e encerra reprodução; desbloquear não restaura token antigo',async()=>{
 if(!process.env.NEXUS_TEST_BASE_URL)return;
 const api=process.env.NEXUS_TEST_BASE_URL;
 const call=async(path,token,method='GET',body)=>{
  const response=await fetch(api+path,{method,headers:{
   ...(token?{Authorization:'Bearer '+token}:{}),
   ...(body?{'Content-Type':'application/json'}:{})
  },body:body?JSON.stringify(body):undefined});
  return {status:response.status,data:await response.json()};
 };
 const login=await call('/auth/login',null,'POST',{
  username:process.env.ADMIN_USERNAME,password:process.env.ADMIN_PASSWORD
 });
 assert.equal(login.status,200);
 const admin=login.data.token;
 const username='block_'+Math.random().toString(36).slice(2,12),password='test-block-client-password-123';
 const client=await call('/admin/clients',admin,'POST',{
  username,password,expires_at:new Date(Date.now()+2*86400000).toISOString()
 });
 assert.equal(client.status,201);
 const media=await call('/admin/contents',admin,'POST',{
  title:'Mídia licenciada em teste',kind:'live',synopsis:'Teste de bloqueio',
  stream_url:'https://example.org/test.m3u8',published:true
 });
 assert.equal(media.status,201);
 const first=await call('/auth/login',null,'POST',{username,password});
 assert.equal(first.status,200);
 const token=first.data.token;
 const play=await call('/playback/start',token,'POST',{content_id:media.data.id,device_id:'integration-device-1'});
 assert.equal(play.status,201);
 const sessions=await call('/admin/clients/'+client.data.id+'/sessions',admin);
 assert.equal(sessions.status,200);
 assert.ok(sessions.data.some(s=>s.id===play.data.session_id));
 const blocked=await call('/admin/clients/'+client.data.id,admin,'PATCH',{status:'blocked'});
 assert.equal(blocked.status,200);
 assert.equal((await call('/auth/me',token)).status,401);
 assert.equal((await call('/auth/login',null,'POST',{username,password})).status,403);
 const after=await call('/admin/clients/'+client.data.id+'/sessions',admin);
 assert.equal(after.status,200);
 assert.equal(after.data.some(s=>s.id===play.data.session_id),false);
 const stoppedHeartbeat=await call('/playback/'+play.data.session_id+'/heartbeat',token,'POST',{});
 assert.equal(stoppedHeartbeat.status,401);
 const enabled=await call('/admin/clients/'+client.data.id,admin,'PATCH',{status:'active'});
 assert.equal(enabled.status,200);
 assert.equal((await call('/auth/me',token)).status,401);
 const fresh=await call('/auth/login',null,'POST',{username,password});
 assert.equal(fresh.status,200);
 assert.equal((await call('/auth/me',fresh.data.token)).status,200);
});
