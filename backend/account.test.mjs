import test from 'node:test';
import assert from 'node:assert/strict';

const base=process.env.NEXUS_TEST_BASE_URL||'http://127.0.0.1:4000';
async function api(path,method='GET',body=null,token=null){
  const response=await fetch(base+path,{method,
    headers:{...(body?{'Content-Type':'application/json'}:{}),...(token?{Authorization:'Bearer '+token}:{})},
    ...(body?{body:JSON.stringify(body)}:{})});
  return {status:response.status,data:await response.json()};
}

test('Consulta da própria conta na TV, sem expor segredos ou dados de outro usuário',async()=>{
  assert.equal((await api('/account')).status,401);
  const admin=await api('/auth/login','POST',{username:process.env.NEXUS_ADMIN_USERNAME,
    password:process.env.NEXUS_ADMIN_PASSWORD});
  assert.equal(admin.status,200);
  const token=admin.data.token;
  const username='tv_account_'+Date.now();
  const password='SenhaTesteTV_2026!';
  const created=await api('/admin/users','POST',{username,password,expires_at:null},token);
  assert.equal(created.status,201);
  const login=await api('/auth/login','POST',{username,password});
  assert.equal(login.status,200);
  const viewer=login.data.token;
  const before=await api('/account','GET',null,viewer);
  assert.equal(before.status,200);
  assert.equal(before.data.username,username);
  assert.equal(before.data.plan_name,null);
  assert.equal(before.data.expires_at,null);
  assert.equal(before.data.active,true);
  for(const secret of ['password_hash','token_version','id','stream_url','password']){
    assert.equal(Object.hasOwn(before.data,secret),false,'Campo sensível: '+secret);
  }
  const users=await api('/admin/users','GET',null,token);
  const user=users.data.find(u=>u.username===username);
  assert.ok(user?.id);
  const plan=await api('/admin/plans','POST',{
    name:'Plano TV CI '+Date.now(),price_cents:3990,duration_days:30
  },token);
  assert.equal(plan.status,201);
  assert.equal((await api('/admin/users/'+user.id+'/plan','POST',
    {plan_id:plan.data.id},token)).status,200);
  const date=new Date(Date.now()+15*86400000).toISOString();
  assert.equal((await api('/admin/users/'+user.id+'/expiry','POST',
    {expires_at:date},token)).status,200);
  const after=await api('/account','GET',null,viewer);
  assert.equal(after.status,200);
  assert.equal(after.data.plan_name,plan.data.name||'Plano TV CI '+Date.now(), 'Plano retornado');
  assert.equal(Date.parse(after.data.expires_at),Date.parse(date));
});
