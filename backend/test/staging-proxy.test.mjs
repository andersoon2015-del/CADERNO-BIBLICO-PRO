import test from 'node:test';
import assert from 'node:assert/strict';

test('painel e Nginx fazem login via /api e consultam dashboard',async()=>{
 if(!process.env.NEXUS_STAGING_BASE_URL)return;
 if(!process.env.ADMIN_USERNAME||!process.env.ADMIN_PASSWORD)throw Error('Faltam credenciais de teste');
 const url=process.env.NEXUS_STAGING_BASE_URL;
 const page=await fetch(url+'/');
 assert.equal(page.status,200);
 assert.match(await page.text(),/Nexus Play/);

 const login=await fetch(url+'/api/auth/login',{
   method:'POST',
   headers:{'Content-Type':'application/json'},
   body:JSON.stringify({username:process.env.ADMIN_USERNAME,password:process.env.ADMIN_PASSWORD})
 });
 assert.equal(login.status,200,'Login precisa atravessar o proxy Nginx');
 const response=await login.json();
 assert.equal(response.role,'admin');
 assert.ok(response.token);

 const dashboard=await fetch(url+'/api/admin/dashboard',{
   headers:{Authorization:'Bearer '+response.token}
 });
 assert.equal(dashboard.status,200);
 const stats=await dashboard.json();
 assert.equal(typeof stats.clients.active,'number');

 const withoutToken=await fetch(url+'/api/admin/clients');
 assert.equal(withoutToken.status,401);
});
