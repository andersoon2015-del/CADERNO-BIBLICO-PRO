// Offline checks only. Never prints credential values or connects to a server.
export function validateProductionConfig(env) {
 const errors=[];
 const host=env.NEXUS_DOMAIN||'';
 if(!/^(?=.{4,253}$)(?!-)[a-z0-9-]+(\.[a-z0-9-]+)+$/i.test(host)||
  /(?:^|\.)(example|exemplo|localhost|local|invalid|test)(?:\.|$)/i.test(host)||
  host.includes('..')) errors.push('Configure NEXUS_DOMAIN com seu domínio real, sem https ou caminhos');
 const email=env.TLS_CONTACT_EMAIL||'';
 if(!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email) || /exemplo|example/i.test(email))
  errors.push('Configure TLS_CONTACT_EMAIL com um email válido seu');
 const secrets=[
  ['POSTGRES_PASSWORD',16],
  ['JWT_SECRET',32],
  ['ADMIN_PASSWORD',12]
 ];
 for(const [key,min] of secrets){
  const value=env[key]||'';
  if(value.length<min||/SUBSTITUA|TROQUE|CHANGE|EXAMPLE|EXEMPLO|TEST[-_ ]ONLY/i.test(value))
   errors.push(key+' deve ter pelo menos '+min+' caracteres e não ser um exemplo');
 }
 if(env.ADMIN_USERNAME==='admin')errors.push('Troque o nome administrativo padrão por um identificador próprio');
 if(!env.ADMIN_USERNAME||env.ADMIN_USERNAME.length<3)
  errors.push('Informe ADMIN_USERNAME com pelo menos 3 caracteres');
 if(env.POSTGRES_PASSWORD && env.JWT_SECRET && env.POSTGRES_PASSWORD===env.JWT_SECRET)
  errors.push('As senhas de banco e JWT precisam ser diferentes');
 if(env.ADMIN_PASSWORD && env.POSTGRES_PASSWORD && env.ADMIN_PASSWORD===env.POSTGRES_PASSWORD)
  errors.push('A senha administrativa precisa ser diferente da senha do banco');
 return errors;
}
if(process.argv[1]?.endsWith('/preflight.mjs')) {
 const errors=validateProductionConfig(process.env);
 if(errors.length){
  for(const message of errors)console.error('Configuração: '+message);
  process.exitCode=1;
 }else console.log('Verificação local de configuração aprovada. Confirme DNS, HTTPS, firewall e backups separadamente.');
}
