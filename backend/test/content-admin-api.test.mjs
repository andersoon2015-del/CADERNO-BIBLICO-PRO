import test from 'node:test';
import assert from 'node:assert/strict';
test('administrador edita, publica e oculta sem expor a URL do stream',async()=>{
 if(!process.env.NEXUS_TEST_BASE_URL)return;
 const api=process.env.NEXUS_TEST_BASE_URL;
 const send=async(path,token,method='GET',body)=>{
  const res=await fetch(api+path,{method,headers:{
   ...(token?{Authorization:'Bearer '+token}:{}),
   ...(body?{'Content-Type':'application/json'}:{})
  },body:body?JSON.stringify(body):undefined});
  return {status:res.status,json:await res.json()};
 };
 const login=await send('/auth/login',null,'POST',{
  username:process.env.ADMIN_USERNAME,password:process.env.ADMIN_PASSWORD
 });
 assert.equal(login.status,200);
 const token=login.json.token;
 const created=await send('/admin/contents',token,'POST',{
  title:'Canal Edição Teste',kind:'live',published:false,
  synopsis:'Inicial',stream_url:'https://example.org/stream.m3u8'
 });
 assert.equal(created.status,201);
 const id=created.json.id;
 const changed=await send('/admin/contents/'+id,token,'PATCH',{
  title:'Canal Testado',synopsis:'Atualizado',published:true
 });
 assert.equal(changed.status,200);
 assert.equal(changed.json.title,'Canal Testado');
 assert.equal(changed.json.published,true);
 assert.equal('stream_url' in changed.json,false);
 const invalid=await send('/admin/contents/'+id,token,'PATCH',{nonexistent:true});
 assert.equal(invalid.status,400);
 const unauthorized=await send('/admin/contents/'+id,null,'PATCH',{published:false});
 assert.equal(unauthorized.status,401);
 const list=await send('/admin/contents',token);
 assert.equal(list.status,200);
 assert.equal(list.json.find(x=>x.id===id).title,'Canal Testado');
 const hidden=await send('/admin/contents/'+id,token,'PATCH',{published:false});
 assert.equal(hidden.status,200);
 assert.equal(hidden.json.published,false);
});
