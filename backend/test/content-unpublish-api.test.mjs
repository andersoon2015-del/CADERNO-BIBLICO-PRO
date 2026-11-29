import test from 'node:test';
import assert from 'node:assert/strict';

test('ocultar conteúdo encerra as sessões e impede novas autorizações',async()=>{
 if(!process.env.NEXUS_TEST_BASE_URL)return;
 const base=process.env.NEXUS_TEST_BASE_URL;
 async function call(path,token,method='GET',body){
  const r=await fetch(base+path,{method,headers:{
   ...(token?{Authorization:'Bearer '+token}:{}),
   ...(body?{'Content-Type':'application/json'}:{})
  },body:body?JSON.stringify(body):undefined});
  return {status:r.status,data:await r.json()};
 }
 const adminLogin=await call('/auth/login',null,'POST',{
  username:process.env.ADMIN_USERNAME,password:process.env.ADMIN_PASSWORD
 });
 assert.equal(adminLogin.status,200);
 const admin=adminLogin.data.token;
 const username='hide_'+Math.random().toString(36).slice(2,12);
 const client=await call('/admin/clients',admin,'POST',{
  username,password:'hide-content-test-password',
  expires_at:new Date(Date.now()+3*86400000).toISOString()
 });
 assert.equal(client.status,201);
 const media=await call('/admin/contents',admin,'POST',{
  title:'Canal de teste para ocultar',kind:'live',
  stream_url:'https://example.org/'+username+'/licensed.m3u8',published:true
 });
 assert.equal(media.status,201);
 const logged=await call('/auth/login',null,'POST',{username,password:'hide-content-test-password'});
 assert.equal(logged.status,200);
 const token=logged.data.token;
 const first=await call('/playback/start',token,'POST',{content_id:media.data.id,device_id:'tv'});
 assert.equal(first.status,201);
 const hidden=await call('/admin/contents/'+media.data.id,admin,'PATCH',{published:false});
 assert.equal(hidden.status,200);
 const alive=await call('/admin/clients/'+client.data.id+'/sessions',admin);
 assert.equal(alive.status,200);
 assert.equal(alive.data.length,0);
 assert.equal((await call('/playback/'+first.data.session_id+'/heartbeat',token,'POST',{})).status,404);
 assert.equal((await call('/playback/start',token,'POST',{content_id:media.data.id,device_id:'tv'})).status,404);
 const restored=await call('/admin/contents/'+media.data.id,admin,'PATCH',{published:true});
 assert.equal(restored.status,200);
 const replay=await call('/playback/start',token,'POST',{content_id:media.data.id,device_id:'tv'});
 assert.equal(replay.status,201);
 assert.notEqual(replay.data.session_id,first.data.session_id);
 const changed=await call('/admin/contents/'+media.data.id,admin,'PATCH',{
  stream_url:'https://example.org/'+username+'/new-origin.m3u8'
 });
 assert.equal(changed.status,200);
 assert.equal((await call('/playback/'+replay.data.session_id+'/heartbeat',token,'POST',{})).status,404);
 const after=await call('/playback/start',token,'POST',{content_id:media.data.id,device_id:'tv'});
 assert.equal(after.status,201);
 assert.ok(after.data.stream_url.endsWith('/new-origin.m3u8'));
});
