import test from 'node:test';
import assert from 'node:assert/strict';
test('cobrança manual: cadastro, pagamento único, sem renovação automática',async()=>{
 if(!process.env.NEXUS_TEST_BASE_URL)return;
 const api=process.env.NEXUS_TEST_BASE_URL;
 const send=async(path,token,method='GET',body)=>{
  const response=await fetch(api+path,{method,headers:{
    ...(token?{Authorization:'Bearer '+token}:{}),
    ...(body?{'Content-Type':'application/json'}:{})
  },body:body?JSON.stringify(body):undefined});
  return {status:response.status,body:await response.json()};
 };
 const admin=await send('/auth/login',null,'POST',{username:process.env.ADMIN_USERNAME,password:process.env.ADMIN_PASSWORD});
 assert.equal(admin.status,200);
 const token=admin.body.token;
 const username='finance_'+Math.random().toString(36).slice(2,12);
 const client=await send('/admin/clients',token,'POST',{
   username,password:'temporary-test-strong',expires_at:new Date(Date.now()+86400000).toISOString()
 });
 assert.equal(client.status,201);
 const due=new Date(Date.now()+86400000).toISOString().slice(0,10);
 const bill=await send('/admin/payments',token,'POST',{
   client_id:client.body.id,amount_cents:2950,due_date:due,note:'Teste sem pagamento real'
 });
 assert.equal(bill.status,201);
 assert.equal(bill.body.amount_cents,2950);
 assert.equal(bill.body.status,'pending');
 const list=await send('/admin/payments',token);
 assert.equal(list.status,200);
 assert.equal(list.body.find(x=>x.id===bill.body.id).status,'pending');
 const paid=await send('/admin/payments/'+bill.body.id,token,'PATCH',{status:'paid'});
 assert.equal(paid.status,200);
 assert.equal(paid.body.status,'paid');
 const again=await send('/admin/payments/'+bill.body.id,token,'PATCH',{status:'paid'});
 assert.equal(again.status,409);
 const unauthorized=await send('/admin/payments',null);
 assert.equal(unauthorized.status,401);
 const clientLogin=await send('/auth/login',null,'POST',{username,password:'temporary-test-strong'});
 assert.equal(clientLogin.status,200);
 const forbidden=await send('/admin/payments',clientLogin.body.token);
 assert.equal(forbidden.status,403);
 const info=await send('/auth/me',clientLogin.body.token);
 assert.equal(info.status,200);
 assert.equal(info.body.expires_at,client.body.expires_at);
 const audit=await send('/admin/payments/audit',token);
 assert.equal(audit.status,200);
 const events=audit.body.filter(x=>x.payment_id===bill.body.id);
 assert.deepEqual(events.map(x=>x.action).sort(),['created','paid']);
 assert.ok(events.every(x=>x.actor===process.env.ADMIN_USERNAME));
 const unauthorizedAudit=await send('/admin/payments/audit',clientLogin.body.token);
 assert.equal(unauthorizedAudit.status,403);

});
