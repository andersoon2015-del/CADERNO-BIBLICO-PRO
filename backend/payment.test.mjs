import test from 'node:test';
import assert from 'node:assert/strict';

const base='http://127.0.0.1:4000';
async function request(path,method='GET',data=null,token=null){
  const response=await fetch(base+path,{
    method,
    headers:{...(data?{'content-type':'application/json'}:{}),
      ...(token?{authorization:'Bearer '+token}:{})},
    ...(data?{body:JSON.stringify(data)}:{})
  });
  return {status:response.status,data:await response.json()};
}

test('Histórico financeiro manual e unicidade de referência',async()=>{
  const adminLogin=await request('/auth/login','POST',{
    username:process.env.NEXUS_ADMIN_USERNAME,
    password:process.env.NEXUS_ADMIN_PASSWORD
  });
  assert.equal(adminLogin.status,200);
  const admin=adminLogin.data.token;
  const username='ci_fin_'+Date.now();
  const createdUser=await request('/admin/users','POST',{
    username,password:'SenhaForteCI_2026',expires_at:null
  },admin);
  assert.equal(createdUser.status,201);
  const users=await request('/admin/users','GET',null,admin);
  const client=users.data.find(u=>u.username===username);
  assert.ok(client?.id);

  const clientLogin=await request('/auth/login','POST',{
    username,password:'SenhaForteCI_2026'
  });
  assert.equal(clientLogin.status,200);
  const viewer=clientLogin.data.token;
  assert.equal((await request('/admin/payments','GET',null,viewer)).status,403);
  assert.equal((await request('/admin/finance/summary','GET',null,viewer)).status,403);
  assert.equal((await request('/admin/finance/monthly','GET',null,viewer)).status,403);
  const monthly=await request('/admin/finance/monthly','GET',null,admin);
  assert.equal(monthly.status,200);
  assert.equal(monthly.data.length,6);
  for(const m of monthly.data){
    assert.match(m.month,/^\d{4}-\d{2}$/);
    assert.equal(typeof m.cents,'string');
    assert.ok(Number.isSafeInteger(m.records)&&m.records>=0);
  }
  const beforeSummary=await request('/admin/finance/summary','GET',null,admin);
  assert.equal(beforeSummary.status,200);
  assert.equal(typeof beforeSummary.data.paid_cents,'string');
  assert.equal(typeof beforeSummary.data.pending_cents,'string');

  const reference='ci-ref-'+Date.now();
  const payment={user_id:client.id,amount_cents:2990,method:'pix',
    status:'pending',reference,note:'Teste automatizado'};
  assert.equal((await request('/admin/payments','POST',payment,viewer)).status,403);
  assert.equal((await request('/admin/payments','POST',
    {...payment,amount_cents:-1},admin)).status,400);
  const newPayment=await request('/admin/payments','POST',payment,admin);
  assert.equal(newPayment.status,201);
  const paymentId=newPayment.data.id;
  assert.ok(paymentId);
  assert.equal((await request('/admin/payments','POST',payment,admin)).status,409);
  const list=await request('/admin/payments','GET',null,admin);
  assert.equal(list.status,200);
  assert.ok(list.data.some(p=>p.id===paymentId&&p.status==='pending'&&!p.paid_at));
  assert.equal((await request('/admin/payments/'+paymentId+'/confirm',
    'POST',null,viewer)).status,403);
  assert.equal((await request('/admin/payments/'+paymentId+'/confirm',
    'POST',null,admin)).status,200);
  assert.equal((await request('/admin/payments/'+paymentId+'/confirm',
    'POST',null,admin)).status,409);
  const globalSummary=await request('/admin/finance/summary','GET',null,admin);
  assert.equal(globalSummary.status,200);
  assert.ok(BigInt(globalSummary.data.paid_cents)>=2990n);
  assert.ok(globalSummary.data.paid_records>=1);
  assert.ok(globalSummary.data.total_records>=globalSummary.data.paid_records);
  assert.ok(globalSummary.data.total_records>=globalSummary.data.pending_records);
  const confirmed=await request('/admin/payments','GET',null,admin);
  assert.ok(confirmed.data.some(p=>p.id===paymentId&&p.status==='paid'&&p.paid_at));
  const after=await request('/admin/users','GET',null,admin);
  assert.equal(after.data.find(u=>u.id===client.id).expires_at,null);
});
