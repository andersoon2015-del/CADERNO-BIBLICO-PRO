import test from 'node:test';
import assert from 'node:assert/strict';
test('administrador altera senha e revoga JWT anterior',async()=>{
 if(!process.env.NEXUS_TEST_BASE_URL)return;
 const api=process.env.NEXUS_TEST_BASE_URL;
 const call=async(path,token,method='GET',body)=>{
  const r=await fetch(api+path,{method,headers:{
   ...(token?{Authorization:'Bearer '+token}:{}),
   ...(body?{'Content-Type':'application/json'}:{})
  },body:body?JSON.stringify(body):undefined});
  return {status:r.status,data:await r.json()};
 };
 const user=process.env.ADMIN_USERNAME,old=process.env.ADMIN_PASSWORD;
 const login=await call('/auth/login',null,'POST',{username:user,password:old});
 assert.equal(login.status,200);
 const token=login.data.token,newPassword='ci-updated-admin-password-0003';
 assert.equal((await call('/auth/change-password',token,'POST',{current_password:'wrong',new_password:newPassword})).status,403);
 assert.equal((await call('/auth/me',token)).status,200);
 const changed=await call('/auth/change-password',token,'POST',{current_password:old,new_password:newPassword});
 assert.equal(changed.status,200);
 assert.equal((await call('/auth/me',token)).status,401);
 assert.equal((await call('/auth/login',null,'POST',{username:user,password:old})).status,401);
 const again=await call('/auth/login',null,'POST',{username:user,password:newPassword});
 assert.equal(again.status,200);
 assert.equal((await call('/auth/me',again.data.token)).status,200);
});
