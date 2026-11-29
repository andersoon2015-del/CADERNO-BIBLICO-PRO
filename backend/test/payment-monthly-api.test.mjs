import test from 'node:test';
import assert from 'node:assert/strict';

test('resumo mensal separa cobranças pelo mês de vencimento',async()=>{
 if(!process.env.NEXUS_TEST_BASE_URL)return;
 const base=process.env.NEXUS_TEST_BASE_URL;
 async function call(path,token,method='GET',body){
  const res=await fetch(base+path,{
   method,headers:{...(token?{Authorization:'Bearer '+token}:{}),
    ...(body?{'Content-Type':'application/json'}:{})},
   body:body?JSON.stringify(body):undefined
  });
  return {status:res.status,data:await res.json()};
 }
 const adminLogin=await call('/auth/login',null,'POST',{
  username:process.env.ADMIN_USERNAME,password:process.env.ADMIN_PASSWORD
 });
 assert.equal(adminLogin.status,200);
 const admin=adminLogin.data.token;
 const username='monthly_'+Math.random().toString(36).slice(2,12);
 const client=await call('/admin/clients',admin,'POST',{
  username,password:'monthly-test-secure-password',
  expires_at:new Date(Date.now()+30*86400000).toISOString()
 });
 assert.equal(client.status,201);
 const newPayment=async(amount_cents,due_date)=>call('/admin/payments',admin,'POST',{
  client_id:client.data.id,amount_cents,due_date,note:'CI resumo mensal'
 });
 const before=await call('/admin/payments/monthly?month=2034-06',admin);
 assert.equal(before.status,200);
 const paid=await newPayment(12500,'2034-06-05');
 const pending=await newPayment(7500,'2034-06-08');
 const cancelled=await newPayment(2500,'2034-06-12');
 const other=await newPayment(9900,'2034-07-01');
 for(const record of [paid,pending,cancelled,other])assert.equal(record.status,201);
 assert.equal((await call('/admin/payments/'+paid.data.id,admin,'PATCH',{status:'paid'})).status,200);
 assert.equal((await call('/admin/payments/'+cancelled.data.id,admin,'PATCH',{status:'cancelled'})).status,200);
 const current=await call('/admin/payments/monthly?month=2034-06',admin);
 assert.equal(current.status,200);
 assert.equal(current.data.month,'2034-06');
 assert.equal(current.data.paid_count,before.data.paid_count+1);
 assert.equal(current.data.pending_count,before.data.pending_count+1);
 assert.equal(current.data.cancelled_count,before.data.cancelled_count+1);
 assert.equal(BigInt(current.data.paid_cents)-BigInt(before.data.paid_cents),12500n);
 assert.equal(BigInt(current.data.pending_cents)-BigInt(before.data.pending_cents),7500n);
 assert.equal(BigInt(current.data.cancelled_cents)-BigInt(before.data.cancelled_cents),2500n);
 assert.equal(current.data.overdue_count,before.data.overdue_count);
 assert.equal((await call('/admin/payments/monthly?month=2034-13',admin)).status,400);
 assert.equal((await call('/admin/payments/monthly',admin)).status,400);
 assert.equal((await call('/admin/payments/monthly?month=2034-06',null)).status,401);
 const clientLogin=await call('/auth/login',null,'POST',{username,password:'monthly-test-secure-password'});
 assert.equal(clientLogin.status,200);
 assert.equal((await call('/admin/payments/monthly?month=2034-06',clientLogin.data.token)).status,403);
});
