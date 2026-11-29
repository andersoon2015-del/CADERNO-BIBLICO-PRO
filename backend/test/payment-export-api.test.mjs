import test from 'node:test';
import assert from 'node:assert/strict';

test('relatório financeiro CSV respeita status, período e permissões',async()=>{
 if(!process.env.NEXUS_TEST_BASE_URL)return;
 const base=process.env.NEXUS_TEST_BASE_URL;
 const send=(path,token,method='GET',body)=>fetch(base+path,{
  method,headers:{...(token?{Authorization:'Bearer '+token}:{}),
   ...(body?{'Content-Type':'application/json'}:{})},
  body:body?JSON.stringify(body):undefined
 });
 const auth=await send('/auth/login',null,'POST',{
  username:process.env.ADMIN_USERNAME,password:process.env.ADMIN_PASSWORD
 });
 assert.equal(auth.status,200);
 const admin=(await auth.json()).token;
 const username='finance_csv_'+Math.random().toString(36).slice(2,12);
 const client=await send('/admin/clients',admin,'POST',{
  username,password:'financial-export-password-987',
  expires_at:new Date(Date.now()+30*86400000).toISOString()
 });
 assert.equal(client.status,201);
 const id=(await client.json()).id;
 const dueDate='2027-01-20';
 const created=await send('/admin/payments',admin,'POST',{
  client_id:id,amount_cents:12345,due_date:dueDate,note:'Exportacao CSV'
 });
 assert.equal(created.status,201);
 const paymentId=(await created.json()).id;
 const paid=await send('/admin/payments/'+paymentId,admin,'PATCH',{status:'paid'});
 assert.equal(paid.status,200);
 const download=await send('/admin/payments/export?'+new URLSearchParams({
  status:'paid',from:'2027-01-20',to:'2027-01-20'
 }),admin);
 assert.equal(download.status,200);
 assert.match(download.headers.get('content-type'),/text\/csv/);
 const bytes=new Uint8Array(await download.arrayBuffer());
 assert.deepEqual(Array.from(bytes.slice(0,3)),[239,187,191]);
 const csv=new TextDecoder().decode(bytes);
 assert.ok(csv.includes('"'+username+'";"123,45";"paid";"2027-01-20";'));
 assert.ok(!csv.includes('financial-export-password-987'));
 const outside=await send('/admin/payments/export?'+new URLSearchParams({
  status:'paid',from:'2035-01-01',to:'2035-12-31'
 }),admin);
 assert.equal(outside.status,200);
 assert.ok(!(await outside.text()).includes(username));
 assert.equal((await send('/admin/payments/export?status=invalid',admin)).status,400);
 assert.equal((await send('/admin/payments/export?from=2027-02-01&to=2027-01-01',admin)).status,400);
 assert.equal((await send('/admin/payments/export',null)).status,401);
 const login=await send('/auth/login',null,'POST',{username,password:'financial-export-password-987'});
 assert.equal(login.status,200);
 assert.equal((await send('/admin/payments/export',(await login.json()).token)).status,403);
});
