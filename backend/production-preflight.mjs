#!/usr/bin/env node
// Verificação local de configuração — NUNCA imprime as senhas ou tokens.
import {pathToFileURL} from 'node:url';

export function checkProductionEnvironment(env) {
  const errors=[];
  const required=['NEXUS_DOMAIN','NEXUS_ACME_EMAIL','POSTGRES_PASSWORD','DATABASE_URL','NEXUS_JWT_SECRET'];
  const values=Object.fromEntries(required.map(key=>[key,(env[key]||'').trim()]));
  for(const key of required)if(!values[key])errors.push(key+': valor ausente');
  const placeholders=/SUBSTITUA|SUBSTITUIR|EXAMPLE|exemplo|your[-_ ]|changeme|localhost|127\.0\.0\.1/i;
  for(const key of required)if(values[key]&&placeholders.test(values[key]))errors.push(key+': ainda parece um exemplo ou valor local');
  if(values.POSTGRES_PASSWORD&&values.POSTGRES_PASSWORD.length<20)
    errors.push('POSTGRES_PASSWORD: use pelo menos 20 caracteres aleatórios');
  if(values.NEXUS_JWT_SECRET&&Buffer.byteLength(values.NEXUS_JWT_SECRET,'utf8')<48)
    errors.push('NEXUS_JWT_SECRET: use pelo menos 48 bytes aleatórios');
  if(values.NEXUS_JWT_SECRET===values.POSTGRES_PASSWORD&&values.NEXUS_JWT_SECRET)
    errors.push('NEXUS_JWT_SECRET: não reutilize a senha do banco');

  const domain=values.NEXUS_DOMAIN.toLowerCase();
  if(domain&&(!/^(?=.{4,253}$)(?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\.)+[a-z]{2,63}$/.test(domain)||
     /\.(?:local|internal|test|invalid|example)$/.test(domain)))
    errors.push('NEXUS_DOMAIN: informe um domínio público válido, sem http:// nem caminho');
  if(values.NEXUS_ACME_EMAIL&&!/^[^\s@]+@[^\s@]+\.[a-z]{2,}$/i.test(values.NEXUS_ACME_EMAIL))
    errors.push('NEXUS_ACME_EMAIL: informe um e-mail válido para certificados HTTPS');

  if(values.DATABASE_URL){
    let databaseUrl;
    try{ databaseUrl=new URL(values.DATABASE_URL); }
    catch{errors.push('DATABASE_URL: URL inválida');}
    if(databaseUrl){
      let user='';
      try{user=decodeURIComponent(databaseUrl.username);}
      catch{errors.push('DATABASE_URL: usuário codificado incorretamente');}
      if(!['postgres:','postgresql:'].includes(databaseUrl.protocol)||
         databaseUrl.hostname!=='db'||user!=='nexus'||
         (databaseUrl.port!==''&&databaseUrl.port!=='5432')||
         databaseUrl.pathname!=='/nexus')
        errors.push('DATABASE_URL: use postgres://nexus:SENHA@db:5432/nexus dentro do Compose');
      if(databaseUrl.search||databaseUrl.hash)
        errors.push('DATABASE_URL: remova parâmetros e fragmentos inesperados');
      if(values.POSTGRES_PASSWORD){
        let urlPassword='';
        try{urlPassword=decodeURIComponent(databaseUrl.password);}
        catch{errors.push('DATABASE_URL: senha codificada incorretamente');}
        if(urlPassword!==values.POSTGRES_PASSWORD)
          errors.push('DATABASE_URL: a senha não corresponde a POSTGRES_PASSWORD');
      }
    }
  }
  return errors;
}

if(process.argv[1]&&import.meta.url===pathToFileURL(process.argv[1]).href){
  const errors=checkProductionEnvironment(process.env);
  if(errors.length){
    for(const message of errors)console.error('ERRO:',message);
    console.error('Pré-verificação interrompida. Nenhuma alteração foi realizada.');
    process.exitCode=1;
  }else{
    console.log('Configuração de produção validada (formato e consistência).');
    console.log('Ainda é obrigatório confirmar DNS, firewall, backups e HTTPS após implantação.');
  }
}
