import {Pool} from 'pg';
import {randomUUID} from 'node:crypto';
import {readSync} from 'node:fs';
import {hashPassword} from './auth.mjs';
import {checkAdminBootstrapConfig} from './admin-bootstrap-config.mjs';

// A senha do primeiro administrador pode entrar pelo stdin (pipe privado),
// sem ficar no histórico do shell ou nos argumentos do processo Docker.
function passwordFromStdin() {
  const chunks=[];
  let size=0;
  const buffer=Buffer.alloc(256);
  while(true){
    const count=readSync(0,buffer,0,buffer.length,null);
    if(count===0)break;
    size+=count;
    if(size>4096)throw Error('Senha recebida excede o limite permitido');
    chunks.push(Buffer.from(buffer.subarray(0,count)));
  }
  return Buffer.concat(chunks).toString('utf8');
}
let pass;
try{
  pass=process.env.NEXUS_ADMIN_PASSWORD_STDIN==='1'
    ? (process.env.NEXUS_ADMIN_PASSWORD_STDIN_TRIM_NEWLINE==='1'
        ? passwordFromStdin().replace(/\r?\n$/, '') : passwordFromStdin())
    : process.env.NEXUS_ADMIN_PASSWORD;
}catch{
  console.error('Não foi possível receber a senha administrativa pelo stdin.');
  process.exit(1);
}
const errors=checkAdminBootstrapConfig({...process.env,NEXUS_ADMIN_PASSWORD:pass});
if(errors.length){
  for(const error of errors)console.error('Configuração inválida:',error);
  process.exit(1);
}
const name=process.env.NEXUS_ADMIN_USERNAME;
const allowReset=process.env.CONFIRM_ADMIN_PASSWORD_RESET==='SIM';
const pool=new Pool({connectionString:process.env.DATABASE_URL,
  ssl:process.env.DATABASE_SSL==='true'?{rejectUnauthorized:true}:undefined});
try{
  const client=await pool.connect();
  try{
    await client.query('BEGIN');
    const existing=await client.query(
      'SELECT id,role FROM users WHERE username=$1 FOR UPDATE',[name]
    );
    if(existing.rows.length){
      if(existing.rows[0].role!=='admin'){
        throw Error('Este nome já pertence a uma conta comum. Não é permitido promover usuários automaticamente.');
      }
      if(!allowReset){
        throw Error('Administrador existente. Para trocar a senha e revogar sessões, confirme CONFIRM_ADMIN_PASSWORD_RESET=SIM.');
      }
      const hash=hashPassword(pass);
      await client.query(
        'UPDATE users SET password_hash=$1,active=true,token_version=token_version+1 WHERE id=$2',
        [hash,existing.rows[0].id]
      );
      await client.query('COMMIT');
      console.log('Senha administrativa atualizada. Todas as sessões anteriores foram revogadas.');
    }else{
      const hash=hashPassword(pass);
      await client.query(
        "INSERT INTO users(id,username,password_hash,role) VALUES($1,$2,$3,'admin')",
        [randomUUID(),name,hash]
      );
      await client.query('COMMIT');
      console.log('Administrador inicial criado.');
    }
  }catch(error){
    await client.query('ROLLBACK');
    throw error;
  }finally{
    client.release();
  }
}catch(error){
  // Nunca mostrar credenciais ou URLs de conexão.
  const expected=error.message.startsWith('Este nome já pertence') ||
    error.message.startsWith('Administrador existente.');
  console.error('Não foi possível configurar administrador:',
    expected?error.message:'Falha interna. Verifique o banco de dados e suas permissões.');
  process.exitCode=1;
}finally{
  await pool.end();
}
