import test from 'node:test';
import assert from 'node:assert/strict';

const base=process.env.NEXUS_TEST_BASE_URL||'http://127.0.0.1:4000';
async function request(path,method='GET',body=null,token=null){
  const result=await fetch(base+path,{method,headers:{
    ...(body?{'Content-Type':'application/json'}:{}),
    ...(token?{Authorization:'Bearer '+token}:{})
  },...(body?{body:JSON.stringify(body)}:{})});
  return {status:result.status,data:await result.json()};
}

test('Renovação exclusivamente manual, auditável e sem duplicação',async()=>{
  const adminLogin=await request('/auth/login','POST',{
    username:process.env.NEXUS_ADMIN_USERNAME,
    password:process.env.NEXUS_ADMIN_PASSWORD
  });
  assert.equal(adminLogin.status,200);
  const admin=adminLogin.data.token;
  const username='ci_renew_'+Date.now();
  assert.equal((await request('/admin/users','POST',{
    username,password:'SenhaSeguraCI!2026',expires_at:new Date(Date.now()+3*86400000).toISOString()
  },admin)).status,201);
  const users=await request('/admin/users','GET',null,admin);
  const user=users.data.find(u=>u.username===username);
  assert.ok(user?.id);
  const firstExpiry=Date.parse(user.expires_at);
  const viewerLogin=await request('/auth/login','POST',{username,password:'SenhaSeguraCI!2026'});
  assert.equal(viewerLogin.status,200);
  const viewer=viewerLogin.data.token;
  const ref='renew-test-'+Date.now();

  assert.equal((await request('/admin/users/'+user.id+'/renew','POST',{reference:ref},viewer)).status,403);
  assert.equal((await request('/admin/users/'+user.id+'/renew','POST',{reference:ref},admin)).status,400);

  const plan=await request('/admin/plans','POST',{
    name:'Renovação CI '+Date.now(),price_cents:1790,duration_days:30
  },admin);
  assert.equal(plan.status,201);
  assert.equal((await request('/admin/users/'+user.id+'/plan','POST',{plan_id:plan.data.id},admin)).status,200);

  const beforePayments=await request('/admin/payments','GET',null,admin);
  assert.equal(beforePayments.status,200);
  const renewed=await request('/admin/users/'+user.id+'/renew','POST',{reference:ref},admin);
  assert.equal(renewed.status,200);
  assert.ok(Date.parse(renewed.data.expires_at)>firstExpiry+29*86400000);
  assert.equal((await request('/admin/users/'+user.id+'/renew','POST',{reference:ref},admin)).status,409);
  const after=await request('/admin/users','GET',null,admin);
  assert.equal(Date.parse(after.data.find(u=>u.id===user.id).expires_at),
    Date.parse(renewed.data.expires_at));
  const logs=await request('/admin/renewals','GET',null,admin);
  assert.equal(logs.status,200);
  assert.ok(logs.data.some(r=>r.user_id===user.id&&r.reference===ref&&r.duration_days===30));
  assert.equal((await request('/admin/renewals','GET',null,viewer)).status,403);
  const afterPayments=await request('/admin/payments','GET',null,admin);
  assert.equal(afterPayments.status,200);
  const paymentsForClientBefore=beforePayments.data.filter(p=>p.user_id===user.id).map(p=>p.id).sort();
  const paymentsForClientAfter=afterPayments.data.filter(p=>p.user_id===user.id).map(p=>p.id).sort();
  assert.deepEqual(paymentsForClientAfter,paymentsForClientBefore,
    'Renovação manual não pode criar pagamento para este cliente');
});
