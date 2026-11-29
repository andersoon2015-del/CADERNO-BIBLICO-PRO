import test from 'node:test';
import assert from 'node:assert/strict';

test('admin desconecta todas as telas e cliente pode iniciar depois',async()=>{
 if(!process.env.NEXUS_TEST_BASE_URL)return;
 const root=process.env.NEXUS_TEST_BASE_URL;
 const call=async(path,token,method='GET',data)=>{
  const response=await fetch(root+path,{
   method,headers:{...(token?{Authorization:'Bearer '+token}:{}),...(data?{'Content-Type':'application/json'}:{})},
   body:data?JSON.stringify(data):undefined
  });
  return {status:response.status,body:await response.json()};
 };
 const adminLogin=await call('/auth/login',null,'POST',{
  username:process.env.ADMIN_USERNAME,password:process.env.ADMIN_PASSWORD
 });
 assert.equal(adminLogin.status,200);
 const admin=adminLogin.body.token;
 const name='stopall_'+Math.random().toString(36).slice(2,13);
 const created=await call('/admin/clients',admin,'POST',{
  username:name,password:'stop-all-secure-test-password',
  expires_at:new Date(Date.now()+3*86400000).toISOString()
 });
 assert.equal(created.status,201);
 const media=await call('/admin/contents',admin,'POST',{
  title:'Sessões no teste',kind:'live',published:true,
  stream_url:'https://example.org/'+name+'/authorized.m3u8'
 });
 assert.equal(media.status,201);
 const login=await call('/auth/login',null,'POST',{username:name,password:'stop-all-secure-test-password'});
 assert.equal(login.status,200);
 const token=login.body.token;
 const first=await call('/playback/start',token,'POST',{content_id:media.body.id,device_id:'tv'});
 const second=await call('/playback/start',token,'POST',{content_id:media.body.id,device_id:'phone'});
 assert.equal(first.status,201);
 assert.equal(second.status,201);
 const denied=await call('/admin/clients/'+created.body.id+'/sessions/stop-all',token,'POST');
 assert.equal(denied.status,403);
 const ended=await call('/admin/clients/'+created.body.id+'/sessions/stop-all',admin,'POST');
 assert.equal(ended.status,200);
 assert.equal(ended.body.ended,2);
 const list=await call('/admin/clients/'+created.body.id+'/sessions',admin);
 assert.deepEqual(list.body,[]);
 const heartbeat=await call('/playback/'+first.body.session_id+'/heartbeat',token,'POST',{});
 assert.equal(heartbeat.status,404);
 const again=await call('/playback/start',token,'POST',{content_id:media.body.id,device_id:'tv'});
 assert.equal(again.status,201);
 const repeat=await call('/admin/clients/'+created.body.id+'/sessions/stop-all',admin,'POST');
 assert.equal(repeat.status,200);
 assert.equal(repeat.body.ended,1);
 const missing=await call('/admin/clients/00000000-0000-4000-8000-000000000001/sessions/stop-all',admin,'POST');
 assert.equal(missing.status,404);
});
