import test from 'node:test';
import assert from 'node:assert/strict';

test('mesmo aparelho substitui sessão; quarta tela diferente é recusada',async()=>{
 if(!process.env.NEXUS_TEST_BASE_URL)return;
 const base=process.env.NEXUS_TEST_BASE_URL;
 async function call(path,token,method='GET',body){
  const response=await fetch(base+path,{method,headers:{
   ...(token?{Authorization:'Bearer '+token}:{}),
   ...(body?{'Content-Type':'application/json'}:{})
  },body:body?JSON.stringify(body):undefined});
  return {status:response.status,body:await response.json()};
 }
 const adminLogin=await call('/auth/login',null,'POST',{username:process.env.ADMIN_USERNAME,password:process.env.ADMIN_PASSWORD});
 assert.equal(adminLogin.status,200);
 const admin=adminLogin.body.token;
 const username='device_'+Math.random().toString(36).slice(2,12);
 const created=await call('/admin/clients',admin,'POST',{
  username,password:'device-test-password-1234',
  expires_at:new Date(Date.now()+3*86400000).toISOString()
 });
 assert.equal(created.status,201);
 const media=await call('/admin/contents',admin,'POST',{
  title:'Mídia de teste por aparelho',kind:'live',
  stream_url:'https://example.org/'+username+'/sample.m3u8',
  published:true
 });
 assert.equal(media.status,201);
 const login=await call('/auth/login',null,'POST',{username,password:'device-test-password-1234'});
 assert.equal(login.status,200);
 const token=login.body.token;
 const play=async(device_id)=>call('/playback/start',token,'POST',{content_id:media.body.id,device_id});
 const first=await play('sala');
 assert.equal(first.status,201);
 const replaced=await play('sala');
 assert.equal(replaced.status,201);
 assert.notEqual(first.body.session_id,replaced.body.session_id);
 assert.equal((await call('/playback/'+first.body.session_id+'/heartbeat',token,'POST',{})).status,404);
 const sessions=await call('/admin/clients/'+created.body.id+'/sessions',admin);
 assert.equal(sessions.status,200);
 assert.equal(sessions.body.length,1);
 assert.equal(sessions.body[0].id,replaced.body.session_id);
 assert.equal((await play('quarto')).status,201);
 assert.equal((await play('celular')).status,201);
 const fourth=await play('tv-adicional');
 assert.equal(fourth.status,409);
 const sameAgain=await play('sala');
 assert.equal(sameAgain.status,201);
 const after=await call('/admin/clients/'+created.body.id+'/sessions',admin);
 assert.equal(after.status,200);
 assert.equal(after.body.length,3);
 assert.ok(!after.body.some(s=>s.id===replaced.body.session_id));
 assert.ok(after.body.some(s=>s.id===sameAgain.body.session_id));
});
