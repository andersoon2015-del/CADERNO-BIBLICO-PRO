import test from 'node:test';
import assert from 'node:assert/strict';

const base=process.env.NEXUS_TEST_BASE_URL||'http://127.0.0.1:4000';
const adminName=process.env.NEXUS_ADMIN_USERNAME;
const adminPassword=process.env.NEXUS_ADMIN_PASSWORD;
if(!adminName||!adminPassword)throw Error('Credenciais de administrador de teste não configuradas');

async function api(path,{method='GET',token,body}={}){
  const response=await fetch(base+path,{
    method,
    headers:{...(body?{'Content-Type':'application/json'}:{}),...(token?{Authorization:'Bearer '+token}:{})},
    ...(body?{body:JSON.stringify(body)}:{})
  });
  let result;try{result=await response.json()}catch{result=null}
  return {status:response.status,data:result};
}
const expectStatus=(result,status)=>assert.equal(result.status,status,JSON.stringify(result.data));

test('Fluxo real com PostgreSQL: login, conteúdo, favoritos e reprodução',async()=>{
  const health=await api('/health');
  expectStatus(health,200);
  const readiness=await api('/ready');
  expectStatus(readiness,200);
  assert.deepEqual(readiness.data,{ready:true});

  const unauthorized=await api('/catalog');
  expectStatus(unauthorized,401);
  const wrongLogin=await api('/auth/login',{method:'POST',body:{username:adminName,password:'senha-errada'}});
  expectStatus(wrongLogin,401);
  // Entradas malformadas são rejeitadas sem exceção 500 nem alteração de contas.
  for(const badJson of ['null','[]','"texto"','{invalido']){
    const response=await fetch(base+'/auth/login',{
      method:'POST',headers:{'Content-Type':'application/json'},body:badJson
    });
    assert.equal(response.status,400,'JSON inválido deve responder 400');
  }
  const invalidType=await fetch(base+'/auth/login',{
    method:'POST',headers:{'Content-Type':'text/plain'},
    body:'{"username":"admin","password":"teste"}'
  });
  assert.equal(invalidType.status,415,'Content-Type inválido deve responder 415');
  const largeUtf8=await fetch(base+'/auth/login',{
    method:'POST',headers:{'Content-Type':'application/json'},
    body:JSON.stringify({username:'admin',password:'á'.repeat(40000)})
  });
  assert.equal(largeUtf8.status,413,'Limite do corpo deve contar bytes UTF-8');

  const admin=await api('/auth/login',{method:'POST',body:{username:adminName,password:adminPassword}});
  expectStatus(admin,200);
  assert.equal(admin.data.role,'admin');
  const adminToken=admin.data.token;

  const invalidPassword=await api('/admin/users',{method:'POST',token:adminToken,
    body:{username:'invalid-short-password',password:'1234'}});
  expectStatus(invalidPassword,400);
  const insecureStream=await api('/admin/content',{method:'POST',token:adminToken,
    body:{title:'Inseguro',kind:'movie',stream_url:'http://example.com/video.m3u8',published:false}});
  expectStatus(insecureStream,400);

  const username='testviewer_'+Date.now();
  const password='SenhaDeTeste!2026';
  const user=await api('/admin/users',{method:'POST',token:adminToken,
    body:{username,password,expires_at:null}});
  expectStatus(user,201);

  const listUsers=await api('/admin/users',{token:adminToken});
  expectStatus(listUsers,200);
  const userRecord=listUsers.data.find(u=>u.username===username);
  assert.ok(userRecord?.id);

  const login=await api('/auth/login',{method:'POST',body:{username,password}});
  expectStatus(login,200);
  const viewerToken=login.data.token;

  const plansDenied=await api('/admin/plans',{token:viewerToken});
  expectStatus(plansDenied,403);
  const invalidPlan=await api('/admin/plans',{method:'POST',token:adminToken,
    body:{name:'Invalido',price_cents:-5,duration_days:0}});
  expectStatus(invalidPlan,400);
  const createdPlan=await api('/admin/plans',{method:'POST',token:adminToken,
    body:{name:'Plano CI '+Date.now(),price_cents:2990,duration_days:30}});
  expectStatus(createdPlan,201);
  const planId=createdPlan.data.id;
  const plans=await api('/admin/plans',{token:adminToken});
  expectStatus(plans,200);
  assert.ok(plans.data.some(p=>p.id===planId&&p.price_cents===2990&&p.duration_days===30));

  expectStatus(await api('/admin/users/'+userRecord.id+'/plan',{
    method:'POST',token:viewerToken,body:{plan_id:planId}
  }),403);
  expectStatus(await api('/admin/users/'+userRecord.id+'/plan',{
    method:'POST',token:adminToken,body:{plan_id:planId}
  }),200);
  const usersWithPlan=await api('/admin/users',{token:adminToken});
  expectStatus(usersWithPlan,200);
  assert.equal(usersWithPlan.data.find(u=>u.id===userRecord.id).plan_id,planId);

  expectStatus(await api('/admin/plans/'+planId+'/status',{
    method:'POST',token:adminToken,body:{active:false}
  }),200);
  expectStatus(await api('/admin/users/'+userRecord.id+'/plan',{
    method:'POST',token:adminToken,body:{plan_id:planId}
  }),400);
  expectStatus(await api('/admin/users/'+userRecord.id+'/plan',{
    method:'POST',token:adminToken,body:{plan_id:null}
  }),200);

  const viewerDenied=await api('/admin/summary',{token:viewerToken});
  expectStatus(viewerDenied,403);

  const deniedExpiry=await api('/admin/users/'+userRecord.id+'/expiry',{
    method:'POST',token:viewerToken,body:{expires_at:null}
  });
  expectStatus(deniedExpiry,403);

  const futureExpiry=new Date(Date.now()+7*24*3600*1000).toISOString();
  const updateExpiry=await api('/admin/users/'+userRecord.id+'/expiry',{
    method:'POST',token:adminToken,body:{expires_at:futureExpiry}
  });
  expectStatus(updateExpiry,200);
  const renewed=await api('/admin/users',{token:adminToken});
  expectStatus(renewed,200);
  assert.equal(new Date(renewed.data.find(u=>u.id===userRecord.id).expires_at).toISOString(),futureExpiry);

  const badExpiry=await api('/admin/users/'+userRecord.id+'/expiry',{
    method:'POST',token:adminToken,body:{expires_at:'dia-qualquer'}
  });
  expectStatus(badExpiry,400);

  const clearExpiry=await api('/admin/users/'+userRecord.id+'/expiry',{
    method:'POST',token:adminToken,body:{expires_at:null}
  });
  expectStatus(clearExpiry,200);

  const draft=await api('/admin/content',{method:'POST',token:adminToken,body:{
    title:'Canal de teste autorizado',kind:'live',synopsis:'Somente validação automatizada',
    stream_url:'https://example.com/test-stream.m3u8',published:false
  }});
  expectStatus(draft,201);
  const id=draft.data.id;

  try{
    const before=await api('/catalog',{token:viewerToken});
    expectStatus(before,200);
    assert.ok(!before.data.some(c=>c.id===id));

    const rejected=await api('/admin/content/'+id,{
      method:'PATCH',token:viewerToken,body:{published:true}
    });
    expectStatus(rejected,403);
    expectStatus(await api('/admin/content/'+id,{
      method:'PATCH',token:adminToken,body:{stream_url:'http://insecure.example/live'}
    }),400);
    expectStatus(await api('/admin/content/'+id,{
      method:'PATCH',token:adminToken,body:{title:'Canal editado',synopsis:'Atualização administrativa'}
    }),200);
    const edited=await api('/admin/content',{token:adminToken});
    expectStatus(edited,200);
    assert.ok(edited.data.some(c=>c.id===id&&c.title==='Canal editado'));

    const noDraft=await api('/playback/start',{method:'POST',token:viewerToken,
      body:{content_id:id,device_id:'ci-device'}});
    expectStatus(noDraft,404);

    // O painel inicial oferece criação e exclusão; publicação é definida no cadastro.
    const published=await api('/admin/content',{method:'POST',token:adminToken,body:{
      title:'Filme de teste',kind:'movie',synopsis:'Teste de reprodução',
      stream_url:'https://example.com/test-stream.m3u8',published:true
    }});
    expectStatus(published,201);
    const publishedId=published.data.id;
    try{
      expectStatus(await api('/admin/content/'+publishedId,{
        method:'PATCH',token:adminToken,body:{published:false}
      }),200);
      const hidden=await api('/catalog',{token:viewerToken});
      expectStatus(hidden,200);
      assert.ok(!hidden.data.some(c=>c.id===publishedId));
      expectStatus(await api('/admin/content/'+publishedId,{
        method:'PATCH',token:adminToken,body:{published:true}
      }),200);

      const catalog=await api('/catalog',{token:viewerToken});
      expectStatus(catalog,200);
      assert.ok(catalog.data.some(c=>c.id===publishedId&&c.has_stream));
      assert.ok(catalog.data.every(c=>!('stream_url' in c)),'Catálogo não deve revelar URLs');

      expectStatus(await api('/favorites/'+publishedId,{method:'POST',token:viewerToken}),200);
      const favorites=await api('/favorites',{token:viewerToken});
      expectStatus(favorites,200);
      assert.ok(favorites.data.includes(publishedId));

      const first=await api('/playback/start',{method:'POST',token:viewerToken,
        body:{content_id:publishedId,device_id:'ci-device-A'}});
      const second=await api('/playback/start',{method:'POST',token:viewerToken,
        body:{content_id:publishedId,device_id:'ci-device-B'}});
      expectStatus(first,200);expectStatus(second,200);
      assert.ok(first.data.session_id);
      assert.equal(first.data.stream_url,'https://example.com/test-stream.m3u8');

      const third=await api('/playback/start',{method:'POST',token:viewerToken,
        body:{content_id:publishedId,device_id:'ci-device-C'}});
      expectStatus(third,429);

      const retryA=await api('/playback/start',{method:'POST',token:viewerToken,
        body:{content_id:publishedId,device_id:'ci-device-A'}});
      expectStatus(retryA,200);
      assert.notEqual(retryA.data.session_id,first.data.session_id);
      expectStatus(await api('/playback/'+first.data.session_id+'/heartbeat',
        {method:'POST',token:viewerToken}),403);
      expectStatus(await api('/playback/'+retryA.data.session_id+'/heartbeat',
        {method:'POST',token:viewerToken}),200);
      expectStatus(await api('/playback/start',{method:'POST',token:viewerToken,
        body:{content_id:publishedId,device_id:'ci-device-C'}}),429);
      expectStatus(await api('/playback/'+first.data.session_id+'/stop',
        {method:'POST',token:viewerToken}),200);
      // Um encerramento atrasado do player antigo não encerra a sessão nova.
      expectStatus(await api('/playback/'+retryA.data.session_id+'/heartbeat',
        {method:'POST',token:viewerToken}),200);
      expectStatus(await api('/playback/'+retryA.data.session_id+'/stop',
        {method:'POST',token:viewerToken}),200);
      expectStatus(await api('/playback/'+second.data.session_id+'/stop',
        {method:'POST',token:viewerToken}),200);

      expectStatus(await api('/favorites/'+publishedId,{method:'DELETE',token:viewerToken}),200);
      const emptyFavorites=await api('/favorites',{token:viewerToken});
      expectStatus(emptyFavorites,200);
      assert.ok(!emptyFavorites.data.includes(publishedId));

      const expired=new Date(Date.now()-86400000).toISOString();
      expectStatus(await api('/admin/users/'+userRecord.id+'/expiry',{
        method:'POST',token:adminToken,body:{expires_at:expired}
      }),200);
      expectStatus(await api('/catalog',{token:viewerToken}),403);
      expectStatus(await api('/auth/login',{method:'POST',body:{username,password}}),403);
      expectStatus(await api('/admin/users/'+userRecord.id+'/expiry',{
        method:'POST',token:adminToken,body:{expires_at:null}
      }),200);
      expectStatus(await api('/catalog',{token:viewerToken}),200);

      const deniedReset=await api('/admin/users/'+userRecord.id+'/password',{
        method:'POST',token:viewerToken,body:{password:'SenhaNovaCliente!2026'}
      });
      expectStatus(deniedReset,403);
      expectStatus(await api('/admin/users/'+userRecord.id+'/password',{
        method:'POST',token:adminToken,body:{password:'curta'}
      }),400);
      expectStatus(await api('/admin/users/'+userRecord.id+'/password',{
        method:'POST',token:adminToken,body:{password:'SenhaNovaCliente!2026'}
      }),200);
      expectStatus(await api('/catalog',{token:viewerToken}),401);
      expectStatus(await api('/auth/login',{method:'POST',body:{username,password}}),401);
      const newLogin=await api('/auth/login',{method:'POST',
        body:{username,password:'SenhaNovaCliente!2026'}});
      expectStatus(newLogin,200);
      const newToken=newLogin.data.token;
      expectStatus(await api('/catalog',{token:newToken}),200);
      expectStatus(await api('/admin/users/'+userRecord.id+'/status',{
        method:'POST',token:adminToken,body:{active:false}}),200);
      expectStatus(await api('/catalog',{token:newToken}),403);
      expectStatus(await api('/auth/login',{method:'POST',
        body:{username,password:'SenhaNovaCliente!2026'}}),403);
    }finally{
      expectStatus(await api('/admin/content/'+publishedId,{method:'DELETE',token:adminToken}),200);
    }
  }finally{
    expectStatus(await api('/admin/content/'+id,{method:'DELETE',token:adminToken}),200);
  }
});
