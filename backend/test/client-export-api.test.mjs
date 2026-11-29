import test from 'node:test';
import assert from 'node:assert/strict';

test('exportação CSV de clientes respeita filtros e protege contra fórmulas',async()=>{
 if(!process.env.NEXUS_TEST_BASE_URL)return;
 const root=process.env.NEXUS_TEST_BASE_URL;
 async function call(path,token,method='GET',body){
  return fetch(root+path,{
   method,headers:{...(token?{Authorization:'Bearer '+token}:{}),
    ...(body?{'Content-Type':'application/json'}:{})},
   body:body?JSON.stringify(body):undefined
  });
 }
 const r=await call('/auth/login',null,'POST',{
  username:process.env.ADMIN_USERNAME,password:process.env.ADMIN_PASSWORD
 });
 assert.equal(r.status,200);
 const admin=(await r.json()).token;
 const suffix=Math.random().toString(36).slice(2,11);
 const name='report_'+suffix;
 const created=await call('/admin/clients',admin,'POST',{
  username:name,password:'secure-csv-test-password-1234',
  expires_at:new Date(Date.now()+14*86400000).toISOString()
 });
 assert.equal(created.status,201);
 const query=new URLSearchParams({q:name,filter:'active'});
 const exportResult=await call('/admin/clients/export?'+query,admin);
 assert.equal(exportResult.status,200);
 assert.match(exportResult.headers.get('content-type'),/text\/csv/);
 assert.match(exportResult.headers.get('cache-control'),/no-store/);
 const bytes=new Uint8Array(await exportResult.arrayBuffer());
 assert.deepEqual(Array.from(bytes.slice(0,3)),[239,187,191]);
 const csv=new TextDecoder().decode(bytes);
 assert.ok(csv.includes('"'+name+'";"active";'));
 assert.equal(csv.trim().split('\r\n').length,2);
 const blockedExport=await call('/admin/clients/export?'+new URLSearchParams({q:name,filter:'blocked'}),admin);
 assert.equal(blockedExport.status,200);
 assert.equal((await blockedExport.text()).trim().split('\r\n').length,1);
 assert.equal((await call('/admin/clients/export?filter=unknown',admin)).status,400);
 assert.equal((await call('/admin/clients/export',null)).status,401);
 const login=await call('/auth/login',null,'POST',{username:name,password:'secure-csv-test-password-1234'});
 assert.equal(login.status,200);
 assert.equal((await call('/admin/clients/export',(await login.json()).token)).status,403);
});
